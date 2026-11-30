package kr.krono.shelf;

import android.content.SharedPreferences;
import android.net.Uri;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.AtomicFile;
import android.view.View;
import android.widget.ImageView;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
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
        if (!found.isEmpty() || cache.getLong("author-retry-v2-"+key,0)>System.currentTimeMillis() || !pending.add(key)) return found;
        worker.execute(()->{
            long delay=24*60*60*1000L;
            String result="";
            try { result=search(title); }
            catch (IOException | RuntimeException unavailable) { delay=5*60*1000L; }
            SharedPreferences.Editor edit=cache.edit();
            if (result.isEmpty()) edit.putLong("author-retry-v2-"+key,System.currentTimeMillis()+delay);
            else edit.putString("credit-"+key,result).remove("author-retry-v2-"+key);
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

    private static Document page(String query,String target,int number) throws IOException {
        String url=Uri.parse("https://search.kyobobook.co.kr/search").buildUpon()
                .appendQueryParameter("keyword",query).appendQueryParameter("target",target)
                .appendQueryParameter("page",Integer.toString(number)).build().toString();
        return Jsoup.connect(url).userAgent("BamtiLibrary/1.2 (book metadata lookup)")
                .timeout(10000).maxBodySize(4*1024*1024).get();
    }

    private static int total(Document page) throws IOException {
        Element summary=page.selectFirst("#result_contents[data-total-count]");
        if (summary==null) throw new IOException("Missing catalog results");
        return Integer.parseInt(summary.attr("data-total-count").replace(",",""));
    }

    private static String findCover(String title,String author) throws IOException {
        String query=title+" "+author;
        for (int number=1;number<=50;number++) {
            Document page=page(query,"total",number);
            Elements books=page.select("li.prod_item");
            String isbn=coverIsbn(books,title,author);
            if (!isbn.isEmpty()) return isbn;
            if (books.isEmpty() || number*20>=total(page)) break;
        }
        return "";
    }

    private static String catalogTitle(String text) {
        return normalize(text).replaceFirst("\\((개정판|개정증보판|양장특별판|큰글자도서|스페셜에디션)\\)$","");
    }

    private static String search(String title) throws IOException {
        String wanted=catalogTitle(title);
        for (String target:new String[]{"ebook","total"}) {
            Set<String> seen=new HashSet<>();
            Set<String> credits=new HashSet<>();
            for (int number=1; ; number++) {
                Document page=page(title,target,number);
                int count=total(page);
                for (Element book:page.select("li.prod_item")) {
                    Element name=book.selectFirst(".prod_info [id^=cmdtName_]");
                    if (name==null || !seen.add(name.id())) throw new IOException("Incomplete catalog page");
                    if (!wanted.equals(catalogTitle(name.text()))) continue;
                    Element item=book.selectFirst("input[data-code]");
                    if (item==null || !java.util.Arrays.asList("KOR","ENG","EBK").contains(item.attr("data-code"))) continue;
                    Set<String> names=authors(book);
                    if (names.isEmpty()) return "";
                    credits.add(String.join(", ",names));
                    if (credits.size()>1) return "";
                }
                if (seen.size()>=count) break;
                if (page.selectFirst("li.prod_item")==null || number>=50) throw new IOException("Incomplete catalog search");
            }
            if (credits.size()==1) return credits.iterator().next();
        }
        return "";
    }

    private static Set<String> authors(Element book) {
        Set<String> names=new LinkedHashSet<>();
        String person="";
        for (Element part:book.select(".prod_author_info a.author, .prod_author_info span.type")) {
            if (part.hasClass("author")) person=part.text().trim();
            else {
                if (part.text().startsWith("저자") && !person.isEmpty()) names.add(person);
                person="";
            }
        }
        return names;
    }

    static String coverIsbn(Elements books,String title,String author) {
        for (Element book:books) {
            Element name=book.selectFirst(".prod_info [id^=cmdtName_]");
            if (name==null || !catalogTitle(name.text()).equals(catalogTitle(title))) continue;
            Set<String> names=authors(book);
            if (names.isEmpty() || !normalize(String.join(", ",names)).equals(normalize(author))) continue;
            Element image=book.selectFirst(".prod_thumb_box img[data-kbbfn-bid]");
            if (image==null) continue;
            String type=image.attr("data-kbbfn-type");
            if (!"KOR".equals(type) && !"EBK".equals(type)) continue;
            String isbn=image.attr("data-kbbfn-bid");
            if (isbn.matches("97[89][0-9]{10}")) return isbn;
        }
        return "";
    }

    static void displayCover(ShelfActivity activity,String title,String author,ImageView image) {
        if (title.isEmpty() || title.length()>180 || author.trim().isEmpty()) return;
        String key=UUID.nameUUIDFromBytes((normalize(title)+"\n"+normalize(author))
                .getBytes(StandardCharsets.UTF_8)).toString();
        if (key.equals(image.getTag())) return;
        image.setTag(key);
        SharedPreferences cache=activity.getSharedPreferences("book_catalog",0);
        worker.execute(()->{
            AtomicFile file=new AtomicFile(new File(activity.getCacheDir(),"cover-"+key+".jpg"));
            Bitmap bitmap=BitmapFactory.decodeFile(file.getBaseFile().getPath());
            if (bitmap==null) {
                if (cache.getLong("cover-retry-v2-"+key,0)>System.currentTimeMillis()) return;
                long retry=5*60*1000L;
                try {
                    String isbn=findCover(title,author);
                    if (isbn.isEmpty()) retry=24*60*60*1000L;
                    else {
                        byte[] bytes=Jsoup.connect("https://contents.kyobobook.co.kr/sih/fit-in/400x0/pdt/"+isbn+".jpg")
                                .timeout(10000).maxBodySize(1024*1024).ignoreContentType(true).execute().bodyAsBytes();
                        bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.length);
                        if (bitmap!=null) {
                            FileOutputStream out=file.startWrite();
                            try { out.write(bytes); file.finishWrite(out); }
                            catch (IOException e) { file.failWrite(out); throw e; }
                        }
                    }
                } catch (IOException | RuntimeException unavailable) { /* Retry on a later home visit. */ }
                if (bitmap==null) {
                    cache.edit().putLong("cover-retry-v2-"+key,System.currentTimeMillis()+retry).apply();
                    return;
                }
            }
            Bitmap cover=bitmap;
            activity.runOnUiThread(()->{
                if (image.isAttachedToWindow() && key.equals(image.getTag())) {
                    image.setImageBitmap(cover);
                    ((View)image.getParent()).setVisibility(View.VISIBLE);
                }
            });
        });
    }
}
