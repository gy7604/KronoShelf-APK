package kr.krono.shelf;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothAssignedNumbers;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothHeadset;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import androidx.core.content.ContextCompat;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

class BluetoothBattery {
    static final int PERMISSION = 19;
    static final String ACTION_BATTERY_LEVEL_CHANGED = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED";
    static final String EXTRA_BATTERY_LEVEL = "android.bluetooth.device.extra.BATTERY_LEVEL";
    private static final UUID BATTERY_SERVICE = UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb");
    private static final UUID BATTERY_LEVEL = UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb");

    private final Activity activity;
    private final Runnable onChange;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<String, Integer> levels = new LinkedHashMap<>();
    private final Map<String, String> names = new LinkedHashMap<>();
    private final Set<String> connected = new LinkedHashSet<>();
    private final Set<String> probed = new HashSet<>();
    private BluetoothGatt activeGatt;
    private final Runnable gattTimeout = this::closeGatt;
    private boolean started;
    private String label = "";

    BluetoothBattery(Activity activity, Runnable onChange) {
        this.activity = activity;
        this.onChange = onChange;
    }

    String label() {
        return label;
    }

    boolean hasPermission() {
        return Build.VERSION.SDK_INT < 31
            || activity.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
    }

    void requestPermission() {
        if (hasPermission()) {
            refresh();
            String msg = label.isEmpty() ? "블루투스 배터리 표시가 켜져 있습니다" : "연결 기기: " + label;
            Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show();
            return;
        }
        if (Build.VERSION.SDK_INT >= 31) {
            activity.requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, PERMISSION);
        }
    }

    void onPermissionResult(int requestCode, int[] grantResults) {
        if (requestCode != PERMISSION) return;
        if (grantResults != null && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            refresh();
            Toast.makeText(activity, "블루투스 배터리 표시를 켰습니다", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(activity, "근처 기기 권한이 없으면 블루투스 배터리를 표시할 수 없습니다", Toast.LENGTH_SHORT).show();
        }
    }

    void start() {
        if (started) return;
        started = true;
        IntentFilter filter = new IntentFilter();
        filter.addAction(ACTION_BATTERY_LEVEL_CHANGED);
        filter.addAction(BluetoothDevice.ACTION_ACL_CONNECTED);
        filter.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);
        filter.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
        ContextCompat.registerReceiver(activity, receiver, filter, ContextCompat.RECEIVER_EXPORTED);
        IntentFilter vendor = new IntentFilter(BluetoothHeadset.ACTION_VENDOR_SPECIFIC_HEADSET_EVENT);
        vendor.addCategory(BluetoothHeadset.VENDOR_SPECIFIC_HEADSET_EVENT_COMPANY_ID_CATEGORY + "." + BluetoothAssignedNumbers.APPLE);
        ContextCompat.registerReceiver(activity, receiver, vendor, ContextCompat.RECEIVER_EXPORTED);
        refresh();
    }

    void stop() {
        if (!started) return;
        started = false;
        try { activity.unregisterReceiver(receiver); } catch (IllegalArgumentException ignored) {}
        closeGatt();
    }

    @SuppressLint("MissingPermission")
    void refresh() {
        BluetoothManager bm = activity.getSystemService(BluetoothManager.class);
        BluetoothAdapter adapter = bm != null ? bm.getAdapter() : null;
        if (!hasPermission() || adapter == null || !adapter.isEnabled()) {
            clearAll();
            return;
        }
        try {
            for (BluetoothDevice d : bm.getConnectedDevices(BluetoothProfile.GATT)) {
                recordDevice(d);
                probeIfNeeded(d);
            }
            for (BluetoothDevice d : bm.getConnectedDevices(BluetoothProfile.GATT_SERVER)) {
                recordDevice(d);
                probeIfNeeded(d);
            }
        } catch (SecurityException e) {
            clearAll();
            return;
        }
        updateLabel();
    }

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (action == null) return;
            if (BluetoothAdapter.ACTION_STATE_CHANGED.equals(action)) {
                int state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR);
                if (state == BluetoothAdapter.STATE_OFF || state == BluetoothAdapter.STATE_TURNING_OFF) clearAll();
                else if (state == BluetoothAdapter.STATE_ON) refresh();
                return;
            }
            if (!hasPermission()) return;
            BluetoothDevice device = readDevice(intent);
            if (device == null) return;
            String addr = device.getAddress();
            if (addr == null) return;
            if (BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(action)) {
                connected.remove(addr);
                levels.remove(addr);
                probed.remove(addr);
                updateLabel();
            } else if (BluetoothDevice.ACTION_ACL_CONNECTED.equals(action)) {
                recordDevice(device);
                probeIfNeeded(device);
                updateLabel();
            } else if (ACTION_BATTERY_LEVEL_CHANGED.equals(action)) {
                int level = intent.getIntExtra(EXTRA_BATTERY_LEVEL, -1);
                if (level >= 0 && level <= 100) {
                    recordDevice(device);
                    levels.put(addr, level);
                } else {
                    levels.remove(addr);
                }
                updateLabel();
            } else if (BluetoothHeadset.ACTION_VENDOR_SPECIFIC_HEADSET_EVENT.equals(action)) {
                String cmd = intent.getStringExtra(BluetoothHeadset.EXTRA_VENDOR_SPECIFIC_HEADSET_EVENT_CMD);
                Object[] args = (Object[]) intent.getSerializableExtra(BluetoothHeadset.EXTRA_VENDOR_SPECIFIC_HEADSET_EVENT_ARGS);
                int level = parseVendorBattery(cmd, args);
                if (level >= 0) {
                    recordDevice(device);
                    levels.put(addr, level);
                    updateLabel();
                }
            }
        }
    };

    @SuppressWarnings("deprecation")
    private static BluetoothDevice readDevice(Intent intent) {
        if (Build.VERSION.SDK_INT >= 33) {
            return intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice.class);
        }
        return intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
    }

    @SuppressLint("MissingPermission")
    private void recordDevice(BluetoothDevice device) {
        String addr = device.getAddress();
        if (addr == null) return;
        connected.add(addr);
        try {
            String name = device.getName();
            if (name != null && !name.trim().isEmpty()) names.put(addr, name.trim());
        } catch (SecurityException ignored) {}
    }

    @SuppressLint("MissingPermission")
    private void probeIfNeeded(BluetoothDevice device) {
        String addr = device.getAddress();
        if (addr == null || levels.containsKey(addr) || probed.contains(addr) || activeGatt != null) return;
        try {
            // Avoid opening a GATT link to classic-only audio devices.
            if (device.getType() == BluetoothDevice.DEVICE_TYPE_CLASSIC) return;
            probed.add(addr);
            activeGatt = device.connectGatt(activity, false, gattCallback, BluetoothDevice.TRANSPORT_LE);
            if (activeGatt != null) main.postDelayed(gattTimeout, 6000);
        } catch (SecurityException ignored) {
            closeGatt();
        }
    }

    private final BluetoothGattCallback gattCallback = new BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        @Override public void onConnectionStateChange(BluetoothGatt gatt, int status, int newState) {
            if (status == BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_CONNECTED) {
                try {
                    if (!gatt.discoverServices()) main.post(BluetoothBattery.this::closeGatt);
                } catch (SecurityException e) {
                    main.post(BluetoothBattery.this::closeGatt);
                }
            } else {
                main.post(BluetoothBattery.this::closeGatt);
            }
        }

        @SuppressLint("MissingPermission")
        @Override public void onServicesDiscovered(BluetoothGatt gatt, int status) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                main.post(BluetoothBattery.this::closeGatt);
                return;
            }
            BluetoothGattService svc = gatt.getService(BATTERY_SERVICE);
            BluetoothGattCharacteristic ch = svc != null ? svc.getCharacteristic(BATTERY_LEVEL) : null;
            if (ch == null) {
                main.post(BluetoothBattery.this::closeGatt);
                return;
            }
            try {
                if (!gatt.readCharacteristic(ch)) main.post(BluetoothBattery.this::closeGatt);
            } catch (SecurityException e) {
                main.post(BluetoothBattery.this::closeGatt);
            }
        }

        @Override public void onCharacteristicRead(BluetoothGatt gatt, BluetoothGattCharacteristic ch, byte[] value, int status) {
            handleGattBattery(gatt, status, value);
        }

        @SuppressWarnings("deprecation")
        @Override public void onCharacteristicRead(BluetoothGatt gatt, BluetoothGattCharacteristic ch, int status) {
            if (Build.VERSION.SDK_INT < 33) handleGattBattery(gatt, status, ch.getValue());
        }
    };

    private void handleGattBattery(BluetoothGatt gatt, int status, byte[] value) {
        String addr = gatt.getDevice() != null ? gatt.getDevice().getAddress() : null;
        int pct = (status == BluetoothGatt.GATT_SUCCESS && value != null && value.length > 0) ? (value[0] & 0xFF) : -1;
        main.post(() -> {
            if (addr != null && connected.contains(addr) && pct >= 0 && pct <= 100) {
                levels.put(addr, pct);
                updateLabel();
            }
            closeGatt();
        });
    }

    @SuppressLint("MissingPermission")
    private void closeGatt() {
        main.removeCallbacks(gattTimeout);
        if (activeGatt != null) {
            try { activeGatt.close(); } catch (Exception ignored) {}
            activeGatt = null;
        }
    }

    private void clearAll() {
        connected.clear();
        levels.clear();
        probed.clear();
        closeGatt();
        updateLabel();
    }

    private void updateLabel() {
        String next = "";
        for (String addr : connected) {
            Integer level = levels.get(addr);
            if (level != null && level >= 0 && level <= 100) {
                next = formatLabel(names.get(addr), level);
                break;
            }
        }
        if (!next.equals(label)) {
            label = next;
            main.post(onChange);
        }
    }

    static int parseVendorBattery(String cmd, Object[] args) {
        if (!"+IPHONEACCEV".equals(cmd) || args == null || args.length < 3) return -1;
        for (int i = 1; i + 1 < args.length; i += 2) {
            if (args[i] instanceof Integer && args[i + 1] instanceof Integer) {
                int key = (Integer) args[i];
                int val = (Integer) args[i + 1];
                if (key == 1 && val >= 0 && val <= 9) return (val + 1) * 10;
            }
        }
        return -1;
    }

    static String formatLabel(String rawName, int level) {
        if (level < 0 || level > 100) return "";
        return shortName(rawName) + " " + level + "%";
    }

    static String shortName(String rawName) {
        if (rawName == null) return "BT";
        StringBuilder cleaned = new StringBuilder();
        for (int i = 0; i < rawName.length(); i++) {
            char c = rawName.charAt(i);
            if (Character.isLetterOrDigit(c)) cleaned.append(c);
            else if (cleaned.length() > 0) break;
        }
        if (cleaned.length() == 0) return "BT";
        char first = cleaned.charAt(0);
        int max = (first >= 0xAC00 && first <= 0xD7A3) ? 2 : 3;
        return cleaned.length() <= max ? cleaned.toString() : cleaned.substring(0, max);
    }
}
