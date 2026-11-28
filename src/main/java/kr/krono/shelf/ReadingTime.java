package kr.krono.shelf;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageEvents.Event;
import android.app.usage.UsageStatsManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Process;
import android.provider.Settings;
import android.widget.TextView;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import android.content.SharedPreferences;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.concurrent.Executors;
import java.util.concurrent.Executor;

final class ReadingTime {
    private static final Executor worker = Executors.newSingleThreadExecutor();

    static void show(ShelfActivity activity, TextView label) {
        SharedPreferences history = activity.getSharedPreferences("reading_calendar", 0);
        ReadingCalendar calendar = new ReadingCalendar(activity, LocalDate.now(), history.getStringSet("days", java.util.Collections.emptySet()));
        String pkg = activity.getPackageName();
        AppOpsManager ops = activity.getSystemService(AppOpsManager.class);
        if (ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), pkg) != AppOpsManager.MODE_ALLOWED) {
            label.setText("오늘 독서 시간 · 사용 접근 허용");
            label.setOnClickListener(v -> {
                try {
                    activity.startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:" + pkg)));
                } catch (ActivityNotFoundException e) {
                    activity.notice("설정에서 "+activity.getString(R.string.app_name)+"의 사용 정보 접근을 허용하세요");
                }
            });
            return;
        }
        label.setText("오늘 독서 시간 계산 중");
        worker.execute(() -> {
            ZoneId zone = ZoneId.systemDefault();
            LocalDate today = LocalDate.now(zone);
            long now = System.currentTimeMillis();
            long from = today.minusDays(8).atStartOfDay(zone).toInstant().toEpochMilli();
            UsageEvents events = activity.getSystemService(UsageStatsManager.class).queryEvents(from, now);
            Map<LocalDate,Long> totals = new HashMap<>();
            if (events != null) collect(events, from, now, zone, totals);
            Set<String> days = new HashSet<>(history.getStringSet("days", java.util.Collections.emptySet()));
            boolean changed = false;
            for (LocalDate day : totals.keySet()) changed |= days.add(day.toString());
            if (changed) history.edit().putStringSet("days", days).apply();
            String text = events == null ? "오늘 독서 시간 확인 불가" : "오늘 독서 " + totals.getOrDefault(today,0L)/60000 + "분";
            activity.runOnUiThread(() -> {
                if (label.isAttachedToWindow()) {
                    label.setText(text);
                    calendar.mark(days);
                }
            });
        });
    }

    private static void addInterval(long start, long end, ZoneId zone, Map<LocalDate,Long> totals) {
        while (start < end) {
            LocalDate date = Instant.ofEpochMilli(start).atZone(zone).toLocalDate();
            long stop = Math.min(end, date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli());
            totals.merge(date, stop-start, Long::sum);
            start = stop;
        }
    }

    private static void collect(UsageEvents events, long from, long now, ZoneId zone, Map<LocalDate,Long> totals) {
        Event event = new Event();
        boolean interactive = true, unlocked = true;
        String viewer = null;
        long previous = from;
        while (events.hasNextEvent()) {
            events.getNextEvent(event);
            long t = Math.max(previous, Math.min(event.getTimeStamp(), now));
            if (viewer != null && interactive && unlocked) addInterval(previous,t,zone,totals);
            previous = t;
            String cls = event.getClassName();
            switch (event.getEventType()) {
                case Event.ACTIVITY_RESUMED:
                    viewer = ("kr.co.millie.millieshelf".equals(event.getPackageName()) &&
                            "kr.co.millie.millieshelf.kotlin.ui.viewer.millieviewer.MillieViewerActivity".equals(cls)) ||
                            ("kr.co.millie.eink".equals(event.getPackageName()) &&
                            "kr.co.millie.eink.epub.EPubViewActivity".equals(cls)) ? cls : null;
                    break;
                case Event.ACTIVITY_PAUSED:
                case Event.ACTIVITY_STOPPED:
                    if (viewer != null && viewer.equals(cls)) viewer = null;
                    break;
                case Event.SCREEN_INTERACTIVE: interactive = true; break;
                case Event.SCREEN_NON_INTERACTIVE: interactive = false; break;
                case Event.KEYGUARD_SHOWN: unlocked = false; break;
                case Event.KEYGUARD_HIDDEN: unlocked = true; break;
                case Event.DEVICE_STARTUP:
                case Event.DEVICE_SHUTDOWN: viewer = null; break;
            }
        }
        if (viewer != null && interactive && unlocked) addInterval(previous,now,zone,totals);
    }
}
