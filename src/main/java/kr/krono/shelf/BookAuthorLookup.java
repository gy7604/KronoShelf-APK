package kr.krono.shelf;

import android.content.SharedPreferences;
import android.net.Uri;
import android.widget.TextView;
import java.io.IOException;
import java.text.Normalizer;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.HashSet;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

final class BookAuthorLookup {
    private static final Executor worker=Executors.newSingleThreadExecutor();
    // Accessed only on the UI thread. Share requests across home redraws.
    private static final Set<String> pending=new HashSet<>();

    static String resolve(ShelfActivity activity,String title,TextView author) {
        String key=normalize(title);
        if (key.isEmpty() || title.length()>180) return "";
        SharedPreferences cache=activity.getSharedPreferences("book_catalog",0);
        String found=cache.getString("credit-"+key,"");
        if (!found.isEmpty() || cache.getLong("retry-"+key,0)>System.currentTimeMillis() || !pending.add(key)) return found;
        worker.execute(()->{
            long delay=24*60*60*1000L;
            String result="";
            try { result=search(title); }
            catch (IOException | RuntimeException unavailable) { delay=5*60*1000L; }
            SharedPreferences.Editor edit=cache.edit();
            if (result.isEmpty()) edit.putLong("retry-"+key,System.currentTimeMillis()+delay);
            else edit.putString("credit-"+key,result).remove("retry-"+key);
            edit.apply();
            activity.runOnUiThread(()->{
                pending.remove(key);
                if (!activity.isDestroyed()) activity.frame.invalidate();
                author.invalidate();
            });
        });
        return "";
    }

    private static String normalize(String value) {
        return Normalizer.normalize(value,Normalizer.Form.NFKC).replaceAll("[\\s\\p{Z}]+","")
                .toLowerCase(java.util.Locale.ROOT);
    }

    private static String search(String title) throws IOException {
        String url=Uri.parse("https://search.kyobobook.co.kr/search").buildUpon()
                .appendQueryParameter("keyword",title).build().toString();
        Document page=Jsoup.connect(url).userAgent("BamtiLibrary/1.2 (book metadata lookup)")
                .timeout(10000).maxBodySize(4*1024*1024).get();
        Element summary=page.selectFirst("#result_contents[data-total-count]");
        if (summary==null) throw new IOException("Missing catalog results");
        Elements books=page.select("li.prod_item");
        int total=Integer.parseInt(summary.attr("data-total-count").replace(",",""));
        if (total>books.size()) return "";
        String wanted=normalize(title);
        Set<String> candidates=new HashSet<>();
        for (Element book:books) {
            Element name=book.selectFirst(".prod_info [id^=cmdtName_]");
            if (name==null || !normalize(name.text()).equals(wanted)) continue;
            Set<String> names=new LinkedHashSet<>();
            String person="";
            for (Element part:book.select(".prod_author_info a.author, .prod_author_info span.type")) {
                if (part.hasClass("author")) person=part.text().trim();
                else {
                    if (part.text().startsWith("저자") && !person.isEmpty()) names.add(person);
                    person="";
                }
            }
            if (names.isEmpty()) return "";
            candidates.add(String.join(", ",names));
        }
        return candidates.size()==1 ? candidates.iterator().next() : "";
    }
}
