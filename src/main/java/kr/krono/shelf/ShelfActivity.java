package kr.krono.shelf;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.net.*;
import android.provider.Settings;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.BatteryManager;
import android.text.TextUtils;
import android.util.Base64;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.io.ByteArrayOutputStream;
import java.util.*;

public class ShelfActivity extends Activity {
    static final int HOME=0, EDIT=1, ALL=2, READER=3, FAVORITE=4;
    static final String AIRPLANE=android.provider.Settings.ACTION_AIRPLANE_MODE_SETTINGS;
    int screen, page, slot, appIndex, pageSize;
    final List<View> pageTargets = new ArrayList<>();
    View dialTarget;
    View pressedTarget;
    String title="", reader="", cover="";
    LinearLayout frame, body;
    SharedPreferences prefs;
    ShelfUpdate updater;
    BluetoothBattery btBattery;
    EditText input;
    final Map<String,String> labels=new LinkedHashMap<>();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs=getSharedPreferences("shelf", MODE_PRIVATE);
        migrateLinkedBookEdits();
        updater=new ShelfUpdate(this);
        btBattery=new BluetoothBattery(this, this::refreshBluetoothBattery);
        if (state!=null) {
            appIndex=state.getInt("appIndex"); screen=state.getInt("screen"); page=state.getInt("page"); slot=state.getInt("slot");
            editingKey=state.getString("editKey","manual-book"); authorDraft=state.getString("editAuthor",""); initialAuthor=state.getString("initialAuthor",""); initialTitle=state.getString("initialTitle","");
            title=state.getString("title",""); reader=state.getString("reader",""); cover=state.getString("cover","");
        }
        frame=new LinearLayout(this);
        frame.setBackgroundColor(-1);
        if (android.os.Build.VERSION.SDK_INT >= 30) frame.setOnApplyWindowInsetsListener((v,insets)->{
            android.graphics.Insets pad=insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            frame.setPadding(pad.left,pad.top,pad.right,pad.bottom);
            return insets;
        });
        frame.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if (screen==ALL && b-t!=ob-ot) frame.post(()->{if (screen==ALL) draw();});
        });
        setContentView(frame);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }
    private String batteryLabel="—";
    private final Set<Network> wifiNetworks = new HashSet<>();
    private final ConnectivityManager.NetworkCallback wifiCallback = new ConnectivityManager.NetworkCallback() {
        @Override public void onAvailable(Network network) {
            wifiNetworks.add(network);
            refreshStatusIcons();
        }
        @Override public void onLost(Network network) {
            wifiNetworks.remove(network);
            refreshStatusIcons();
        }
    };
    private final BroadcastReceiver airplaneReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) { refreshStatusIcons(); }
    };
    private void refreshStatusIcons() {
        ImageView wifi = findViewById(R.id.wifi_status);
        if (wifi == null) return;
        boolean connected = !wifiNetworks.isEmpty();
        wifi.setImageResource(connected ? R.drawable.ic_wifi : R.drawable.ic_wifi_off);
        wifi.setContentDescription(connected ? "Wi-Fi 연결됨" : "Wi-Fi 연결 안 됨");
        boolean airplane = Settings.Global.getInt(getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0) != 0;
        findViewById(R.id.airplane_status).setVisibility(airplane ? View.VISIBLE : View.GONE);
    }
    private void refreshBluetoothBattery() {
        View group = findViewById(R.id.bt_battery_group);
        TextView view = findViewById(R.id.bt_battery_status);
        if (group == null || view == null || btBattery == null) return;
        String text = btBattery.label();
        boolean show = !text.isEmpty();
        group.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) {
            if (!TextUtils.equals(view.getText(), text)) view.setText(text);
            group.setContentDescription(btBattery.description());
        }
    }
    private final BroadcastReceiver batteryReceiver=new BroadcastReceiver() {
        @Override public void onReceive(Context context,Intent intent) {
            int level=intent.getIntExtra(BatteryManager.EXTRA_LEVEL,-1);
            int scale=intent.getIntExtra(BatteryManager.EXTRA_SCALE,-1);
            int status=intent.getIntExtra(BatteryManager.EXTRA_STATUS,BatteryManager.BATTERY_STATUS_UNKNOWN);
            boolean plugged=intent.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)!=0;
            boolean valid=level>=0 && scale>0 && level<=scale;
            batteryLabel=valid ? Math.round(100f*level/scale)+"%" : "—";
            // Krono may report NOT_CHARGING even when external power is connected.
            if(plugged && valid && level<scale && status!=BatteryManager.BATTERY_STATUS_FULL)
                batteryLabel+=" 충전중";
            TextView view=findViewById(R.id.battery_status);
            if(view!=null && !TextUtils.equals(view.getText(),batteryLabel)) view.setText(batteryLabel);
        }
    };

    private final Runnable redrawBook=()->{ if (screen==HOME) draw(); };
    private final SharedPreferences.OnSharedPreferenceChangeListener bookChanges=(settings,key)->{
        if ("observedTitle".equals(key) || "observedPackage".equals(key) || "observedAuthor".equals(key)) {
            frame.removeCallbacks(redrawBook);
            frame.post(redrawBook);
        }
    };

    private void migrateLinkedBookEdits() {
        String legacy=stored("observedCover"), title=stored("observedTitle");
        if (legacy.isEmpty() || title.isEmpty() || !MillieMetadataService.MOBILE.equals(stored("observedPackage"))) return;
        String local="observed-"+MillieMetadataService.MOBILE+"-"+title;
        SharedPreferences.Editor edit=prefs.edit();
        for (String prefix:new String[]{"","author-","cover-","reader-"}) {
            if (prefs.contains(prefix+legacy) && !prefs.contains(prefix+local))
                edit.putString(prefix+local,stored(prefix+legacy));
        }
        edit.remove("observedCover").apply();
    }

    @Override protected void onStart() {
        super.onStart();
        prefs.registerOnSharedPreferenceChangeListener(bookChanges);
        NetworkRequest wifi = new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build();
        getSystemService(ConnectivityManager.class).registerNetworkCallback(wifi, wifiCallback, new android.os.Handler(getMainLooper()));
        registerReceiver(airplaneReceiver, new IntentFilter(Intent.ACTION_AIRPLANE_MODE_CHANGED));
        registerReceiver(batteryReceiver,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        btBattery.start();
    }
    @Override protected void onStop() {
        btBattery.stop();
        unregisterReceiver(batteryReceiver);
        unregisterReceiver(airplaneReceiver);
        getSystemService(ConnectivityManager.class).unregisterNetworkCallback(wifiCallback);
        wifiNetworks.clear();
        prefs.unregisterOnSharedPreferenceChangeListener(bookChanges);
        super.onStop();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            screen=HOME;
            hideKeyboard();
            draw();
        }
    }
    @Override protected void onResume() {
        super.onResume();
        Intent query=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> apps=getPackageManager().queryIntentActivities(query,0);
        apps.sort(new ResolveInfo.DisplayNameComparator(getPackageManager()));
        labels.clear();
        for (ResolveInfo app:apps) {
            ActivityInfo a=app.activityInfo;
            if (!a.exported || a.packageName.equals(getPackageName())) continue;
            ComponentName component=new ComponentName(a.packageName,a.name);
            String name=app.loadLabel(getPackageManager()).toString();
            switch(component.flattenToShortString()) {
                case "com.android.settings/.Settings": name="Android 시스템 설정"; break;
                case "com.durobo.settings/.PhoneSettingsActivity": name="DuRoBo 기기 설정"; break;
            }
            labels.put(component.flattenToString(),name);
        }
        draw();
    }
    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b); draft();
        b.putInt("appIndex",appIndex); b.putInt("screen",screen); b.putInt("page",page); b.putInt("slot",slot);
        b.putString("editKey",editingKey); b.putString("editAuthor",authorDraft); b.putString("initialAuthor",initialAuthor); b.putString("initialTitle",initialTitle);
        b.putString("title",title); b.putString("reader",reader); b.putString("cover",cover);
    }
    int dp(int n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    LinearLayout column() {
        LinearLayout v=new LinearLayout(this); v.setOrientation(LinearLayout.VERTICAL); return v;
    }
    TextView text(String s,int size,boolean bold) {
        TextView v=new TextView(this); v.setText(s); v.setTextSize(size); v.setTextColor(0xff000000);
        if (bold) v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        v.setGravity(Gravity.CENTER_VERTICAL); return v;
    }
    void gap(int n) { body.addView(new Space(this),1,dp(n)); }
    void border(View v) {
        GradientDrawable shape=new GradientDrawable(); shape.setColor(-1); shape.setStroke(dp(1),0xff000000);
        v.setBackground(shape);
    }
    Button button(String s,Runnable action) {
        Button b=new Button(this); border(b); b.setTextColor(0xff000000); b.setTextSize(16);
        b.setAllCaps(false); b.setText(s); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setPadding(dp(6),dp(6),dp(6),dp(6)); b.setMinHeight(dp(52)); b.setMaxLines(2);
        b.setEllipsize(TextUtils.TruncateAt.END); b.setStateListAnimator(null);
        b.setOnFocusChangeListener((v,f)->{ if (f && !v.isInTouchMode()) {v.setBackgroundColor(0xff000000); b.setTextColor(-1);} else {border(v); b.setTextColor(0xff000000);} });
        b.setOnClickListener(v->action.run()); return b;
    }
    void row(View left,View right) {
        LinearLayout line=new LinearLayout(this);
        line.addView(left,new LinearLayout.LayoutParams(0,-2,1)); line.addView(new Space(this),dp(8),1);
        line.addView(right,new LinearLayout.LayoutParams(0,-2,1)); body.addView(line);
    }
    void draw() {
        draft(); input=null; authorInput=null; pressedTarget=null; dialTarget=null; pageTargets.clear(); frame.removeAllViews();
        androidx.core.view.WindowInsetsControllerCompat bars=androidx.core.view.WindowCompat.getInsetsController(getWindow(),frame);
        if (screen==HOME) bars.hide(androidx.core.view.WindowInsetsCompat.Type.statusBars());
        else bars.show(androidx.core.view.WindowInsetsCompat.Type.statusBars());
        if (screen==HOME) { home(); return; }
        ScrollView scroll=new ScrollView(this); scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setVerticalScrollBarEnabled(false); scroll.setSmoothScrollingEnabled(false);
        frame.addView(scroll,-1,-1); body=column(); body.setFocusableInTouchMode(true);
        body.setPadding(dp(18),dp(12),dp(18),dp(16)); scroll.addView(body);
        if(screen==EDIT) edit(); else list();
    }
    void draft() { if(input!=null) title=input.getText().toString(); if(authorInput!=null) authorDraft=authorInput.getText().toString(); }
    String stored(String k) { return prefs.getString(k,""); }
    String label(String key) { return AIRPLANE.equals(key) ? "비행기 모드 설정" : labels.getOrDefault(key,"사용할 수 없는 앱"); }
    String editingKey="",authorDraft="",initialTitle="",initialAuthor="";
    EditText authorInput;
    void beginEdit() {
        TextView titleView=findViewById(R.id.tv_book_title), authorView=findViewById(R.id.book_author);
        Object key=authorView.getTag();
        editingKey=key instanceof String ? (String)key : "manual-book";
        title=titleView.getText().toString();
        if (title.equals("책 제목 입력")) title="";
        authorDraft=authorView.getText().toString();
        if (authorDraft.equals("저자 입력")) authorDraft="";
        initialTitle=title; initialAuthor=authorDraft;
        cover=stored("cover-"+editingKey); reader=stored("reader-"+editingKey);
        screen=EDIT; draw();
    }
    private void showAccessNoticeAfterUpdate() {
        try {
            PackageInfo installed=getPackageManager().getPackageInfo(getPackageName(),0);
            long version=installed.getLongVersionCode();
            if (installed.lastUpdateTime<=installed.firstInstallTime ||
                    prefs.getLong("bookAccessCheckedVersion",-1)==version || ReaderLinks.enabled(prefs).isEmpty()) return;
            ComponentName service=new ComponentName(this,MillieMetadataService.class);
            String enabled=Settings.Secure.getString(getContentResolver(),Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            for (String component:TextUtils.split(enabled==null?"":enabled,":")) {
                if (service.equals(ComponentName.unflattenFromString(component))) {
                    prefs.edit().putLong("bookAccessCheckedVersion",version).apply();
                    return;
                }
            }
            View notice=findViewById(R.id.book_access_notice);
            notice.setVisibility(View.VISIBLE);
            notice.setOnClickListener(v->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        } catch (PackageManager.NameNotFoundException impossible) { }
    }
    void home() {
        getLayoutInflater().inflate(R.layout.shelf_home, frame, true);
        showAccessNoticeAfterUpdate();
        refreshStatusIcons();
        refreshBluetoothBattery();
        ((TextView)findViewById(R.id.battery_status)).setText(batteryLabel);
        ReadingTime.show(this, findViewById(R.id.reading_time));
        BookCard card=findViewById(R.id.layout_continue_card);
        card.edit=this::beginEdit;
        String observed=stored("observedTitle"), pkg=stored("observedPackage");
        if (!observed.isEmpty() || !stored("manual-book").isEmpty()) {
            String key=observed.isEmpty()?"manual-book":"observed-"+pkg+"-"+observed;
            findViewById(R.id.layout_book_empty).setVisibility(View.GONE);
            findViewById(R.id.layout_book_filled).setVisibility(View.VISIBLE);
            String shown=prefs.getString(key,observed);
            ((TextView)findViewById(R.id.tv_book_title)).setText(shown);
            TextView author=findViewById(R.id.book_author);
            author.setTag(key);
            String credit=prefs.getString("author-"+key,observed.isEmpty()?"":stored("observedAuthor"));
            author.setText(credit);
            String art=stored("cover-"+key);
            ImageView coverImage=findViewById(R.id.iv_book_cover);
            boolean catalogCover=(MillieMetadataService.MOBILE.equals(pkg) || MillieMetadataService.EINK.equals(pkg)) && art.isEmpty();
            if (catalogCover) BookAuthorLookup.displayCover(this,shown,credit,coverImage);
            if (credit.isEmpty() && !observed.isEmpty()) author.getViewTreeObserver().addOnPreDrawListener(()->{
                String found=BookAuthorLookup.resolve(this,shown,author);
                if (!TextUtils.equals(author.getText(),found)) author.setText(found);
                if (catalogCover) BookAuthorLookup.displayCover(this,shown,found,coverImage);
                return true;
            });
            String app=stored("reader-"+key);
            ((TextView)findViewById(R.id.tv_book_app)).setText((app.isEmpty()?ReaderLinks.names.getOrDefault(pkg,"밀리의서재"):label(app))+"  ›");
            if (!art.isEmpty()) {
                byte[] bytes=Base64.decode(art,Base64.DEFAULT);
                ((ImageView)findViewById(R.id.iv_book_cover)).setImageBitmap(BitmapFactory.decodeByteArray(bytes,0,bytes.length));
                findViewById(R.id.cover_slot).setVisibility(View.VISIBLE);
            }
            bindHome(R.id.layout_continue_card,()->{
                if (!app.isEmpty()) launch(app);
                else { Intent i=getPackageManager().getLaunchIntentForPackage(pkg); if(i!=null) startActivity(i); }
            });
        } else {
            bindHome(R.id.layout_continue_card,()->ReaderLinks.choose(this));
        }
        int[] slots = {R.id.fav_slot_0, R.id.fav_slot_1, R.id.fav_slot_2, R.id.fav_slot_3};
        int[] icons = {R.id.fav_icon_0, R.id.fav_icon_1, R.id.fav_icon_2, R.id.fav_icon_3};
        int[] names = {R.id.fav_label_0, R.id.fav_label_1, R.id.fav_label_2, R.id.fav_label_3};
        ColorMatrix mono = new ColorMatrix();
        mono.setSaturation(0);
        for (int i=0; i<slots.length; i++) {
            final int index = i;
            String key = stored("fav"+i);
            TextView name = findViewById(names[i]);
            ImageView icon = findViewById(icons[i]);
            icon.setVisibility(View.GONE);
            if (!key.isEmpty()) name.setText(label(key));
            if (AIRPLANE.equals(key)) {
                icon.setImageResource(R.drawable.ic_airplane);
                icon.setVisibility(View.VISIBLE);
            } else if (labels.containsKey(key)) {
                try {
                    icon.setImageDrawable(getPackageManager().getActivityIcon(ComponentName.unflattenFromString(key)));
                    icon.setColorFilter(new ColorMatrixColorFilter(mono));
                    icon.setVisibility(View.VISIBLE);
                } catch (PackageManager.NameNotFoundException ignored) {}
            }
            View tile = bindHome(slots[i], ()->{if (AIRPLANE.equals(key)) {
                try {startActivity(new Intent(AIRPLANE));} catch(ActivityNotFoundException | SecurityException e){notice("이 기기에서 비행기 모드 설정을 열 수 없습니다");}
            } else if (labels.containsKey(key)) launch(key); else chooseFavorite(index);});
            tile.setOnLongClickListener(v->{chooseFavorite(index); return true;});
        }
        bindHome(R.id.clock_menu, ()->new AlertDialog.Builder(this).setTitle(getString(R.string.app_name)+" "+updater.versionName())
            .setItems(new String[]{"전체 앱", "기본 홈 선택", "업데이트 확인", "도서 정보 연결", "블루투스 배터리 표시"}, (dialog, item)->{
                if (item == 0) pick(ALL);
                else if (item == 3) ReaderLinks.choose(this);
                else if (item == 4) btBattery.requestPermission();
                else if (item == 2) updater.check();
                else try { startActivity(new Intent(Settings.ACTION_HOME_SETTINGS)); }
                catch (ActivityNotFoundException e) { notice("기기 설정에서 기본 홈 앱을 선택하세요"); }
            }).setNegativeButton("닫기", null).show());
    }

    View bindHome(int id, Runnable action) {
        View view = findViewById(id);
        view.setOnClickListener(v->action.run());
        return view;
    }

    void chooseFavorite(int index) {
        slot=index;
        pick(FAVORITE);
    }
    void edit() {
        body.addView(text("책 편집",28,true)); gap(12);
        body.addView(text("책 제목",17,true));
        input=new EditText(this); input.setSingleLine(true); input.setTextSize(22); input.setMinHeight(dp(54));
        input.setTextColor(0xff000000); input.setText(title); input.setHint("제목 입력"); body.addView(input); gap(12);
        body.addView(text("저자",17,true));
        authorInput=new EditText(this); authorInput.setSingleLine(true); authorInput.setText(authorDraft);
        authorInput.setHint("저자 이름"); body.addView(authorInput); gap(12);
        body.addView(text("독서 앱",17,true)); body.addView(button(reader.isEmpty()?(editingKey.equals("manual-book")?"앱 선택":"밀리의서재 · 자동"):label(reader),()->pick(READER))); gap(12);
        body.addView(text("표지 · 선택 사항",17,true));
        body.addView(button(cover.isEmpty()?"표지 선택":"표지 교체",()->{
            try {startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*").putExtra(Intent.EXTRA_LOCAL_ONLY,true),7);}
            catch(ActivityNotFoundException e){notice("사진 선택기를 열 수 없습니다");}
        }));
        if(!cover.isEmpty()){gap(6); body.addView(button("표지 삭제",()->{cover=""; draw();}));}
        gap(20); row(button("취소",this::back),button("저장",()->{
            draft();
            if(title.trim().isEmpty()){input.setError("책 제목을 입력하세요"); return;}
            if((!reader.isEmpty() || editingKey.equals("manual-book")) && !labels.containsKey(reader)){notice("독서 앱을 선택하세요"); return;}
            SharedPreferences.Editor save=prefs.edit();
            if (editingKey.equals("manual-book") || !title.trim().equals(initialTitle)) save.putString(editingKey,title.trim());
            if (!authorDraft.trim().equals(initialAuthor)) {
                if (authorDraft.trim().isEmpty()) save.remove("author-"+editingKey);
                else save.putString("author-"+editingKey,authorDraft.trim());
            }
            save.putString("reader-"+editingKey,reader).putString("cover-"+editingKey,cover).apply(); back();
        }));
    }
    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (btBattery != null) btBattery.onPermissionResult(requestCode, grantResults);
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request==ShelfUpdate.PERMISSION) {updater.afterPermission();return;}
        if(request!=7 || result!=RESULT_OK || data==null || data.getData()==null) return;
        try {
            Bitmap b=ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),data.getData()),(d,info,src)->{
                int w=info.getSize().getWidth(),h=info.getSize().getHeight();
                float scale=Math.min(1f,640f/Math.max(w,h));
                d.setTargetSize(Math.max(1,Math.round(w*scale)),Math.max(1,Math.round(h*scale)));
                d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            });
            Bitmap mono=Bitmap.createBitmap(b.getWidth(),b.getHeight(),Bitmap.Config.ARGB_8888);
            Canvas canvas=new Canvas(mono); canvas.drawColor(-1); Paint paint=new Paint(); ColorMatrix matrix=new ColorMatrix();
            matrix.setSaturation(0); paint.setColorFilter(new ColorMatrixColorFilter(matrix)); canvas.drawBitmap(b,0,0,paint);
            ByteArrayOutputStream bytes=new ByteArrayOutputStream(); mono.compress(Bitmap.CompressFormat.JPEG,85,bytes);
            cover=Base64.encodeToString(bytes.toByteArray(),Base64.NO_WRAP);
        } catch(Exception e){notice("표지를 읽을 수 없습니다");}
    }
    void pick(int mode) { hideKeyboard(); screen=mode; page=0; appIndex=0; draw(); }
    void describeFileApp(Button button,String key) {
        String name=label(key);
        if (!name.trim().equals("파일") && !name.trim().equalsIgnoreCase("Files")) return;
        ComponentName app=ComponentName.unflattenFromString(key);
        String pkg=app.getPackageName();
        String detail;
        switch(pkg) {
            case "com.android.documentsui":
            case "com.google.android.documentsui": detail="Android 시스템 파일 관리자"; break;
            case "com.google.android.apps.nbu.files": detail="Files by Google"; break;
            default: detail=pkg.startsWith("com.durobo.") ? "DuRoBo · "+pkg : pkg;
        }
        for (Map.Entry<String,String> entry:labels.entrySet()) {
            if (entry.getKey().equals(key) || !name.equals(entry.getValue())) continue;
            ComponentName other=ComponentName.unflattenFromString(entry.getKey());
            if (other.getPackageName().equals(pkg)) {
                detail=app.getShortClassName();
                break;
            }
            if ((pkg.equals("com.android.documentsui") || pkg.equals("com.google.android.documentsui"))
                    && (other.getPackageName().equals("com.android.documentsui") || other.getPackageName().equals("com.google.android.documentsui"))) detail=pkg;
        }
        android.text.SpannableString caption=new android.text.SpannableString(name+"\n"+detail);
        caption.setSpan(new android.text.style.RelativeSizeSpan(.8f),name.length()+1,caption.length(),0);
        button.setText(caption);
    }

    void list() {
        body.addView(text(screen==ALL?"전체 앱":screen==READER?"독서 앱 선택":"즐겨찾기 앱 선택",26,true)); gap(12);
        int available=frame.getHeight()-frame.getPaddingTop()-frame.getPaddingBottom();
        pageSize=Math.max(1,Math.min(8,(Math.round(available/getResources().getDisplayMetrics().density)-230)/64));
        List<String> keys=new ArrayList<>(labels.keySet());
        if (screen==READER && !editingKey.equals("manual-book")) keys.add(0,"");
        if (screen==FAVORITE) keys.add(0,AIRPLANE);
        int pageCount=Math.max(1,(keys.size()+pageSize-1)/pageSize);
        if (screen==ALL) {
            appIndex=Math.max(0,Math.min(appIndex,keys.size()-1));
            page=appIndex/pageSize;
        }
        page=Math.min(page,pageCount-1);
        for(int i=page*pageSize;i<Math.min(keys.size(),(page+1)*pageSize);i++){
            String k=keys.get(i); Button app=button(k.isEmpty()?"밀리의서재 · 자동":label(k),()->{
                if(screen==ALL) launch(k);
                else if(screen==READER){reader=k; screen=EDIT; draw();}
                else {prefs.edit().putString("fav"+slot,k).apply(); back();}
            });
            if (screen==ALL) describeFileApp(app,k);
            body.addView(app);
            if (screen==ALL) {
                pageTargets.add(app);
                if (i==appIndex) selectDialTarget(app);
            }
            gap(6);
        }
        TextView pos=text((page+1)+" / "+pageCount,16,true); pos.setGravity(Gravity.CENTER); body.addView(pos); gap(6);
        Button prev=button("이전",()->turnPage(-1)), next=button("다음",()->turnPage(1));
        prev.setEnabled(page>0); next.setEnabled(page+1<pageCount);
        if(!prev.isEnabled()) prev.setTextColor(0xff666666); if(!next.isEnabled()) next.setTextColor(0xff666666);
        row(prev,next); gap(8); body.addView(button("돌아가기",this::back));
    }
    void turnPage(int step) {
        page += step;
        if (screen == ALL) appIndex = page * pageSize;
        draw();
    }

    void selectDialTarget(View item) {
        if (dialTarget != null) {
            dialTarget.setSelected(false);
            dialTarget.setForeground(null);
        }
        dialTarget = item;
        item.setSelected(true);
        GradientDrawable outline = new GradientDrawable();
        outline.setColor(0x00000000);
        outline.setStroke(dp(4), 0xff000000);
        item.setForeground(outline);
    }

    @Override public boolean dispatchGenericMotionEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_SCROLL && (screen == HOME || screen == ALL)) {
            if (screen == HOME) return true;
            float ticks = event.getAxisValue(MotionEvent.AXIS_VSCROLL);
            if (ticks == 0) ticks = event.getAxisValue(MotionEvent.AXIS_SCROLL);
            if (ticks != 0 && dialTarget != null) {
                int step = ticks < 0 ? 1 : -1;
                int next = Math.max(0, Math.min(labels.size()-1, appIndex + step));
                if (next != appIndex) {
                    appIndex = next;
                    if (appIndex / pageSize != page) draw();
                    else selectDialTarget(pageTargets.get(appIndex % pageSize));
                }
                android.util.Log.i("KronoDial", "scroll screen=" + screen + " index=" + appIndex + " page=" + page);
                return true;
            }
        }
        return super.dispatchGenericMotionEvent(event);
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        InputDevice device = event.getDevice();
        if (event.getScanCode() == 250 && device != null && "gpio-keys".equals(device.getName())) {
            if (screen == HOME) return true;
            android.util.Log.i("KronoDial", "dial key action=" + event.getAction());
            if (dialTarget != null && screen == ALL) {
                if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0)
                    pressedTarget = dialTarget;
                if (event.getAction() == KeyEvent.ACTION_UP) {
                    boolean activate = pressedTarget == dialTarget && !event.isCanceled()
                        && event.getEventTime() - event.getDownTime() < ViewConfiguration.getLongPressTimeout();
                    pressedTarget = null;
                    if (activate) dialTarget.performClick();
                }
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }
    void notice(String message){Toast.makeText(this,message,Toast.LENGTH_SHORT).show();}
    void launch(String key) {
        ComponentName c=ComponentName.unflattenFromString(key);
        if(c==null || !labels.containsKey(key)){notice("앱을 다시 선택하세요");return;}
        try {startActivity(Intent.makeMainActivity(c).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),ActivityOptions.makeCustomAnimation(this,0,0).toBundle());}
        catch(ActivityNotFoundException | SecurityException e){notice("앱을 열 수 없습니다");}
    }
    void hideKeyboard() { if(input!=null) getSystemService(InputMethodManager.class).hideSoftInputFromWindow(input.getWindowToken(),0); }
    private boolean isDefaultHome() {
        Intent home=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        ComponentName component=home.resolveActivity(getPackageManager());
        return component!=null && getPackageName().equals(component.getPackageName());
    }
    void back(){hideKeyboard(); if(screen==HOME){if (!getIntent().hasCategory(Intent.CATEGORY_HOME) && !isDefaultHome()) finish();return;} screen=screen==READER?EDIT:HOME; draw();}
    @Override public void onBackPressed(){back();}
}


