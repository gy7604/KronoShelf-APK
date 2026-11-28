package kr.krono.shelf;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.provider.Settings;
import java.util.*;

final class ReaderLinks {
    static final Map<String,String> names=new LinkedHashMap<>();
    static {
        names.put(MillieMetadataService.MOBILE,"밀리의서재"); names.put(MillieMetadataService.EINK,"밀리의서재 E ink");
        names.put("com.initialcoms.ridi","리디"); names.put("com.ridi.books.onestore","리디 완전판");
        names.put("kr.co.kyobobook.KEL","교보 전자도서관"); names.put("com.kyobo.ebook.common.b2c","교보eBook");
        names.put("com.kyobo.ebook.eink","교보eBook E ink"); names.put("kr.co.aladin.ebook","알라딘 eBook");
        names.put("com.yes24.ebook.fourth","YES24 eBook");
    }
    static Set<String> enabled(SharedPreferences prefs) {
        return prefs.getStringSet("readerLinks",new HashSet<>(Arrays.asList(MillieMetadataService.MOBILE,MillieMetadataService.EINK)));
    }
    static void choose(ShelfActivity activity) {
        String[] pkgs=names.keySet().toArray(new String[0]);
        boolean[] flags=new boolean[pkgs.length];
        Set<String> selected=new HashSet<>(enabled(activity.prefs));
        for(int i=0;i<pkgs.length;i++) flags[i]=selected.contains(pkgs[i]);
        new AlertDialog.Builder(activity).setTitle("도서 정보 연결")
            .setMultiChoiceItems(names.values().toArray(new String[0]),flags,(d,i,on)->{
                if(on) selected.add(pkgs[i]); else selected.remove(pkgs[i]);
            }).setNegativeButton("취소",null)
            .setPositiveButton("저장",(d,w)->activity.prefs.edit().putStringSet("readerLinks",selected).apply())
            .setNeutralButton("접근성 설정",(d,w)->{
                activity.prefs.edit().putStringSet("readerLinks",selected).apply();
                activity.startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            }).show();
    }
    static String titleId(String pkg) {
        switch(pkg) {
            case "com.initialcoms.ridi": case "com.ridi.books.onestore": return "reader_title_bar";
            case "kr.co.kyobobook.KEL": case "com.kyobo.ebook.common.b2c": case "com.kyobo.ebook.eink": return "viewer_top_booktitle";
            case "kr.co.aladin.ebook": return "viewer_header_title";
            case "com.yes24.ebook.fourth": return "tv_title";
            default: return "";
        }
    }
    static boolean isViewer(String pkg,String cls) {
        if(cls==null || pkg==null) return false;
        String suffix=cls.substring(cls.lastIndexOf('.')+1);
        switch(pkg) {
            case MillieMetadataService.MOBILE: return cls.startsWith(pkg+".") && Arrays.asList("MillieViewerActivity","StoryViewerActivity","WebtoonViewerActivity","PdfViewerActivity").contains(suffix);
            case MillieMetadataService.EINK: return cls.startsWith(pkg+".") && Arrays.asList("EPubViewActivity","PDFViewActivity","StoryViewActivity").contains(suffix);
            case "com.initialcoms.ridi": case "com.ridi.books.onestore": return cls.startsWith("com.ridi.books.viewer.reader.") && Arrays.asList("EPubReaderActivity","PDFReaderActivity","ComicBookReaderActivity").contains(suffix);
            case "kr.co.kyobobook.KEL": return cls.startsWith("com.kyobo.ebook.kel.viewer.") && Arrays.asList("B2BViewerEpubMainActivity","B2BViewerPdfMainActivity").contains(suffix);
            case "com.kyobo.ebook.eink": case "com.kyobo.ebook.common.b2c": return cls.startsWith("com.kyobo.ebook.common.b2c.viewer.") && Arrays.asList("ViewerEpubMainActivity","ViewerPdfMainActivity","ViewerComicMainActivity").contains(suffix);
            case "com.yes24.ebook.fourth": return cls.startsWith(pkg+".ui.viewer.") && Arrays.asList("EpubActivity","PDFActivity","ComicActivity").contains(suffix);
            case "kr.co.aladin.ebook": return cls.equals("kr.co.aladin.epubreader.readonbook.bookrender.ReadONBookRenderActivity") || cls.equals(pkg+".cpviewer.ViewerActivity");
            default: return false;
        }
    }
}
