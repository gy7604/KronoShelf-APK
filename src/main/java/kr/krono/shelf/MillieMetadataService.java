package kr.krono.shelf;

import android.accessibilityservice.AccessibilityService;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads book metadata from the shelf selection or the viewer's title bar. */
public final class MillieMetadataService extends AccessibilityService {
    static final String MOBILE="kr.co.millie.millieshelf", EINK="kr.co.millie.eink";
    private static final Pattern THUMB=Pattern.compile("^(.{1,180}?)/(.{1,100}?)\\s+지음(?:\\s*/.{1,120})?\\s+썸네일$");
    private String pendingTitle="", pendingAuthor="", pendingPackage="", viewer="";
    private long selectedAt;

    private final SharedPreferences.OnSharedPreferenceChangeListener links=(prefs,key)->{
        if ("readerLinks".equals(key)) refreshLinks();
    };
    @Override protected void onServiceConnected() {
        getSharedPreferences("shelf",MODE_PRIVATE).registerOnSharedPreferenceChangeListener(links);
        refreshLinks();
    }
    private void refreshLinks() {
        viewer=""; pendingPackage="";
        android.accessibilityservice.AccessibilityServiceInfo info=getServiceInfo();
        if(info==null) return;
        Set<String> selected=ReaderLinks.enabled(getSharedPreferences("shelf",MODE_PRIVATE));
        info.packageNames=selected.isEmpty()?new String[]{getPackageName()}:selected.toArray(new String[0]);
        setServiceInfo(info);
    }
    @Override public void onDestroy() {
        getSharedPreferences("shelf",MODE_PRIVATE).unregisterOnSharedPreferenceChangeListener(links);
        super.onDestroy();
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        String pkg=String.valueOf(event.getPackageName());
        if (!ReaderLinks.enabled(getSharedPreferences("shelf",MODE_PRIVATE)).contains(pkg)) return;
        int type=event.getEventType();
        if (type==AccessibilityEvent.TYPE_VIEW_CLICKED) {
            if (!MOBILE.equals(pkg) && !EINK.equals(pkg)) return;
            pendingPackage="";
            AccessibilityNodeInfo node=event.getSource();
            for (int depth=0; node!=null && depth<3; depth++,node=node.getParent()) {
                if (!pkg.contentEquals(String.valueOf(node.getPackageName()))) return;
                String title="", author="";
                if (MOBILE.equals(pkg)) {
                    for (CharSequence label:new CharSequence[]{node.getContentDescription(),node.getText()}) {
                        if (label==null || label.length()>420) continue;
                        Matcher m=THUMB.matcher(label.toString().trim());
                        if (m.matches()) { title=m.group(1).trim(); author=m.group(2).trim(); break; }
                    }
                } else {
                    title=oneTitle(node,pkg+":id/tv_book_title");
                }
                if (!title.isEmpty()) {
                    pendingTitle=title; pendingAuthor=author; pendingPackage=pkg;
                    selectedAt=SystemClock.elapsedRealtime();
                    return;
                }
            }
            return;
        }
        if (type==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            String cls=String.valueOf(event.getClassName());
            boolean reading=ReaderLinks.isViewer(pkg,cls);
            if (reading || (!cls.startsWith("android.") && cls.contains("."))) {
                viewer=reading ? pkg : "";
                if (reading && pkg.equals(pendingPackage) && SystemClock.elapsedRealtime()-selectedAt<15000)
                    record(pkg,pendingTitle,pendingAuthor);
                if (reading) pendingPackage="";
            }
        }
        if (!viewer.equals(pkg) && !MOBILE.equals(pkg) && !EINK.equals(pkg)) return;
        AccessibilityNodeInfo root=getRootInActiveWindow();
        if (root==null || !pkg.contentEquals(String.valueOf(root.getPackageName()))) return;
        if (MOBILE.equals(pkg)) {
            // Both Millie viewer layouts nest the title inside layer_title_content.
            for (String container:new String[]{"layer_title_content","viewer_top_bar"}) {
                for (AccessibilityNodeInfo bar:root.findAccessibilityNodeInfosByViewId(pkg+":id/"+container)) {
                    String title=oneTitle(bar,pkg+":id/tv_title");
                    if (!title.isEmpty()) { record(pkg,title,""); return; }
                }
            }
            return;
        }
        String titleId=ReaderLinks.titleId(pkg);
        if (!titleId.isEmpty()) {
            String title=oneTitle(root,pkg+":id/"+titleId);
            if (!title.isEmpty()) record(pkg,title,"");
            return;
        }
        String barId=pkg+":id/"+"epub_navibar";
        for (AccessibilityNodeInfo bar:root.findAccessibilityNodeInfosByViewId(barId)) {
            if (!bar.isVisibleToUser()) continue;
            Set<String> labels=new LinkedHashSet<>();
            barLabels(bar,labels,0);
            String title=labels.size()==1 ? labels.iterator().next() : "";
            if (!title.isEmpty()) record(pkg,title,"");
        }
    }
    private static void barLabels(AccessibilityNodeInfo node, Set<String> labels,int depth) {
        if (node==null || depth>4 || !node.isVisibleToUser()) return;
        if ("android.widget.TextView".contentEquals(String.valueOf(node.getClassName()))) {
            String text=titleText(node);
            if (!text.isEmpty()) labels.add(text);
        }
        for (int i=0;i<node.getChildCount();i++) barLabels(node.getChild(i),labels,depth+1);
    }
    private static String titleText(AccessibilityNodeInfo node) {
        CharSequence text=node.getText();
        return text!=null && text.length()<=180 ? text.toString().trim() : "";
    }
    private static String oneTitle(AccessibilityNodeInfo parent,String id) {
        String title="";
        for (AccessibilityNodeInfo node:parent.findAccessibilityNodeInfosByViewId(id)) {
            if (!node.isVisibleToUser()) continue;
            String candidate=titleText(node);
            if (candidate.isEmpty()) continue;
            if (!title.isEmpty() && !title.equals(candidate)) return "";
            title=candidate;
        }
        return title;
    }
    private void record(String pkg,String title,String author) {
        if (title.isEmpty()) return;
        SharedPreferences p=getSharedPreferences("shelf",MODE_PRIVATE);
        SharedPreferences history=getSharedPreferences("reading_calendar",MODE_PRIVATE);
        String dayKey="books-"+java.time.LocalDate.now();
        Set<String> books=history.getStringSet(dayKey,java.util.Collections.emptySet());
        if (!books.contains(title)) {
            Set<String> updated=new java.util.HashSet<>(books); updated.add(title);
            history.edit().putStringSet(dayKey,updated).apply();
        }
        boolean same=title.equals(p.getString("observedTitle","")) && pkg.equals(p.getString("observedPackage",""));
        if (same && (author.isEmpty() || author.equals(p.getString("observedAuthor","")))) return;
        p.edit().remove("observedCover").putString("observedPackage",pkg).putString("observedTitle",title).putString("observedAuthor",author).apply();
    }
    @Override public void onInterrupt() { pendingPackage=""; viewer=""; }
}
