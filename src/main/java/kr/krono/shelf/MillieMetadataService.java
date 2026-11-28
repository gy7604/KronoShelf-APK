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

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        String pkg=String.valueOf(event.getPackageName());
        if (!MOBILE.equals(pkg) && !EINK.equals(pkg)) return;
        int type=event.getEventType();
        if (type==AccessibilityEvent.TYPE_VIEW_CLICKED) {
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
            if (cls.startsWith(pkg+".")) {
                boolean reading=cls.endsWith(".MillieViewerActivity") || cls.endsWith(".StoryViewerActivity")
                    || cls.endsWith(".WebtoonViewerActivity") || cls.endsWith(".PdfViewerActivity")
                    || cls.endsWith(".EPubViewActivity") || cls.endsWith(".PDFViewActivity") || cls.endsWith(".StoryViewActivity");
                viewer=reading ? pkg : "";
                if (reading && pkg.equals(pendingPackage) && SystemClock.elapsedRealtime()-selectedAt<15000)
                    record(pkg,pendingTitle,pendingAuthor);
                pendingPackage="";
            }
        }
        if (!viewer.equals(pkg)) return;
        AccessibilityNodeInfo root=getRootInActiveWindow();
        if (root==null || !pkg.contentEquals(String.valueOf(root.getPackageName()))) return;
        String barId=pkg+":id/"+(MOBILE.equals(pkg)?"viewer_top_bar":"epub_navibar");
        for (AccessibilityNodeInfo bar:root.findAccessibilityNodeInfosByViewId(barId)) {
            if (!bar.isVisibleToUser()) continue;
            String title;
            if (MOBILE.equals(pkg)) title=oneTitle(bar,pkg+":id/tv_title");
            else {
                Set<String> labels=new LinkedHashSet<>();
                barLabels(bar,labels,0);
                title=labels.size()==1 ? labels.iterator().next() : "";
            }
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
        java.util.List<AccessibilityNodeInfo> nodes=parent.findAccessibilityNodeInfosByViewId(id);
        return nodes.size()==1 && nodes.get(0).isVisibleToUser() ? titleText(nodes.get(0)) : "";
    }
    private void record(String pkg,String title,String author) {
        if (title.isEmpty()) return;
        SharedPreferences p=getSharedPreferences("shelf",MODE_PRIVATE);
        boolean same=title.equals(p.getString("observedTitle","")) && pkg.equals(p.getString("observedPackage",""));
        if (same && (author.isEmpty() || author.equals(p.getString("observedAuthor","")))) return;
        p.edit().remove("observedCover").putString("observedPackage",pkg).putString("observedTitle",title).putString("observedAuthor",author).apply();
    }
    @Override public void onInterrupt() { pendingPackage=""; viewer=""; }
}
