package kr.krono.shelf;

import android.app.Activity;
import android.appwidget.*;
import android.content.*;
import android.os.Bundle;
import android.os.Process;
import android.util.SizeF;
import android.view.*;
import android.widget.*;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.text.TextUtils;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.LineBreakConfigSpan;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.Collections;

final class RecentBook {
    private static final Pattern TITLE_WORD=Pattern.compile("\\S+");
    private static final int BIND=41, CONFIGURE=42;
    private static final String PACKAGE="kr.co.millie.millieshelf";
    private static final ComponentName PROVIDER=new ComponentName(PACKAGE,
        PACKAGE+".kotlin.ui.appwidget.RecentBookAppWidgetProvider");
    private final ShelfActivity activity;
    private final AppWidgetManager manager;
    final AppWidgetHost host;

    RecentBook(ShelfActivity activity) {
        this.activity=activity;
        manager=AppWidgetManager.getInstance(activity);
        host=new AppWidgetHost(activity,721);
    }
    boolean available() {
        for (AppWidgetProviderInfo info:manager.getInstalledProvidersForPackage(PACKAGE, Process.myUserHandle()))
            if (PROVIDER.equals(info.provider)) return true;
        return false;
    }
    private int id(String name) { return activity.prefs.getInt(name,-1); }
    boolean active() { return id("widget")!=-1; }
    private void discard(String name) {
        int id=id(name);
        if (id!=-1) host.deleteAppWidgetId(id);
        activity.prefs.edit().remove(name).apply();
    }
    void disable() { discard("widget"); }

    void connect() {
        discard("pendingWidget");
        int id=host.allocateAppWidgetId();
        activity.prefs.edit().putInt("pendingWidget",id).apply();
        try {
            if (manager.bindAppWidgetIdIfAllowed(id,PROVIDER)) configure(id);
            else activity.startActivityForResult(new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER,PROVIDER),BIND);
        } catch (RuntimeException e) { failed(); }
    }
    private void failed() {
        discard("pendingWidget");
        activity.notice("밀리의서재 위젯을 연결할 수 없습니다");
    }
    private void configure(int id) {
        AppWidgetProviderInfo info=manager.getAppWidgetInfo(id);
        if (info==null || !PROVIDER.equals(info.provider)) { failed(); return; }
        if (info.configure==null) finish(id);
        else {
            Bundle options=null;
            if (android.os.Build.VERSION.SDK_INT>=34) {
                android.app.ActivityOptions launch=android.app.ActivityOptions.makeBasic();
                launch.setPendingIntentBackgroundActivityStartMode(android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
                options=launch.toBundle();
            }
            host.startAppWidgetConfigureActivityForResult(activity,id,0,CONFIGURE,options);
        }
    }
    private void finish(int id) {
        disable();
        activity.prefs.edit().remove("pendingWidget").putInt("widget",id).apply();
        activity.screen=ShelfActivity.HOME;
        activity.draw();
    }
    boolean result(int request,int result) {
        if (request!=BIND && request!=CONFIGURE) return false;
        int id=id("pendingWidget");
        if (id==-1) return true;
        if (result!=Activity.RESULT_OK) discard("pendingWidget");
        else try {
            if (request==BIND) configure(id); else finish(id);
        } catch (RuntimeException e) { failed(); }
        return true;
    }
    boolean display(FrameLayout card) {
        if (!active()) return false;
        int id=id("widget");
        AppWidgetProviderInfo info=manager.getAppWidgetInfo(id);
        if (info==null || !PROVIDER.equals(info.provider)) return false;
        AppWidgetHostView widget=host.createView(activity,id,info);
        card.findViewById(R.id.layout_book_empty).setVisibility(View.GONE);
        card.findViewById(R.id.layout_book_filled).setVisibility(View.VISIBLE);
        FrameLayout slot=card.findViewById(R.id.cover_slot);
        slot.removeAllViews();
        slot.setVisibility(View.VISIBLE);
        slot.addView(widget,new FrameLayout.LayoutParams(-1,-1));
        widget.setPadding(0,0,0,0);
        widget.getViewTreeObserver().addOnGlobalLayoutListener(()->enlargeCover(widget));
        ImageView override=new ImageView(activity);
        override.setScaleType(ImageView.ScaleType.FIT_CENTER);
        slot.addView(override,new FrameLayout.LayoutParams(-1,-1));
        override.setVisibility(View.GONE);
        TextView caption=card.findViewById(R.id.tv_book_title);
        caption.setOnClickListener(v->tapTitle(widget,caption));

        ((TextView)card.findViewById(R.id.tv_book_app)).setText("밀리의서재  ›");
        TextView author=card.findViewById(R.id.book_author);
        author.setOnClickListener(v->editAuthor(author));
        widget.getViewTreeObserver().addOnPreDrawListener(()->{updateCaption(widget,caption,author,override); return true;});
        widget.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            float density=activity.getResources().getDisplayMetrics().density;
            if (r>l && b>t && (r-l!=or-ol || b-t!=ob-ot)) {
                float width=(r-l)/density,height=(b-t)/density;
                if (android.os.Build.VERSION.SDK_INT>=31)
                    widget.updateAppWidgetSize(new Bundle(),Collections.singletonList(new SizeF(width,height)));
                else widget.updateAppWidgetSize(new Bundle(),Math.round(width),Math.round(height),Math.round(width),Math.round(height));
            }
        });
        return true;
    }
    private int coverId,titleId,authorId;
    private void updateCaption(AppWidgetHostView widget,TextView caption,TextView author,ImageView override) {
        if (coverId==0) {
            try {
                android.content.res.Resources r=activity.getPackageManager().getResourcesForApplication(PACKAGE);
                coverId=r.getIdentifier("recentbook_widget_cover","id",PACKAGE);
                authorId=r.getIdentifier("recentbook_widget_author","id",PACKAGE);
                titleId=r.getIdentifier("recentbook_widget_title","id",PACKAGE);
            } catch(android.content.pm.PackageManager.NameNotFoundException e){return;}
        }
        View image=widget.findViewById(coverId);
        View name=titleId==0 ? null : widget.findViewById(titleId);
        CharSequence supplied=name instanceof TextView ? ((TextView)name).getText() : null;
        if (TextUtils.isEmpty(supplied) && image!=null) {
            CharSequence desc=image.getContentDescription();
            if (desc!=null && !desc.toString().matches("(?i)(책 ?표지|표지|book cover|cover)")) supplied=desc;
        }
        String key=null;
        if (image instanceof ImageView && ((ImageView)image).getDrawable() instanceof BitmapDrawable) {
            Bitmap cover=((BitmapDrawable)((ImageView)image).getDrawable()).getBitmap();
            if (cover!=null && !cover.isRecycled()) {
                int generation=cover.getGenerationId();
                if (caption.getTag()==null || !caption.getTag().equals(generation)) {
                    Bitmap tiny=Bitmap.createScaledBitmap(cover,16,16,true);
                    if(tiny.getConfig()==Bitmap.Config.HARDWARE) tiny=tiny.copy(Bitmap.Config.ARGB_8888,false);
                    int[] pixels=new int[256];
                    tiny.getPixels(pixels,0,16,0,0,16,16);
                    caption.setTag(generation);
                    caption.setTag(R.id.iv_book_cover,"caption-"+Integer.toHexString(java.util.Arrays.hashCode(pixels)));
                }
                key=(String)caption.getTag(R.id.iv_book_cover);
            }
        }
        String observedAuthor="";
        if (MillieMetadataService.MOBILE.equals(activity.stored("observedPackage"))) {
            String title=activity.stored("observedTitle");
            String linked=activity.stored("observedCover");
            if (!title.isEmpty() && (TextUtils.equals(supplied,title) ||
                    (TextUtils.isEmpty(supplied) && key!=null && (linked.isEmpty() || linked.equals(key))))) {
                supplied=title;
                observedAuthor=activity.stored("observedAuthor");
                if (linked.isEmpty() && key!=null) activity.prefs.edit().putString("observedCover",key).apply();
            }
        }
        String bookKey=key!=null ? key : TextUtils.isEmpty(supplied) ? null : "title-"+supplied;
        String value=bookKey==null?"":activity.prefs.getString(bookKey,"");
        if (value.isEmpty() || value.equals("책 제목 입력"))
            value=!TextUtils.isEmpty(supplied) ? supplied.toString() : key==null ? "" : activity.prefs.getString("cover-title-v1-"+key,"책 제목 입력");
        if (!TextUtils.equals(value,caption.getText())) {
            SpannableString title=new SpannableString(value);
            if (android.os.Build.VERSION.SDK_INT>=35) {
                Matcher words=TITLE_WORD.matcher(value);
                while (words.find()) title.setSpan(LineBreakConfigSpan.createNoBreakSpan(),words.start(),words.end(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            caption.setText(title);
        }
        View source=authorId==0 ? null : widget.findViewById(authorId);
        String suppliedAuthor=source instanceof TextView ? ((TextView)source).getText().toString().trim() : "";
        if (suppliedAuthor.isEmpty()) suppliedAuthor=observedAuthor;
        String credit=bookKey==null ? "" : activity.prefs.getString("author-"+bookKey,
                suppliedAuthor.isEmpty() ? activity.prefs.getString("ocr-author-"+key,"") : suppliedAuthor);
        if (bookKey!=null && credit.isEmpty() && !value.isEmpty() && !"책 제목 입력".equals(value)) {
            credit=BookAuthorLookup.resolve(activity,value,author);
        }
        if (!java.util.Objects.equals(override.getTag(),bookKey)) {
            override.setTag(bookKey);
            String custom=bookKey==null ? "" : activity.stored("cover-"+bookKey);
            String app=bookKey==null ? "" : activity.stored("reader-"+bookKey);
            override.setImageDrawable(null);
            override.setBackgroundColor(custom.isEmpty()?0:0xffffffff);
            if (!custom.isEmpty()) {
                byte[] bytes=android.util.Base64.decode(custom,android.util.Base64.DEFAULT);
                override.setImageBitmap(android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.length));
            }
            override.setVisibility(custom.isEmpty() && app.isEmpty() ? View.GONE : View.VISIBLE);
            override.setOnClickListener(v->tapTitle(widget,caption));
            TextView appName=activity.findViewById(R.id.tv_book_app);
            appName.setText((app.isEmpty()?"밀리의서재":activity.label(app))+"  ›");
        }
        author.setTag(bookKey);
        String authorLabel=credit.isEmpty() ? "저자 입력" : credit;
        if (!TextUtils.equals(author.getText(),authorLabel)) author.setText(authorLabel);
        author.setVisibility(bookKey==null ? View.GONE : View.VISIBLE);
        caption.setTag(R.id.tv_book_title,bookKey);
        int visibility=value.isEmpty()?View.GONE:View.VISIBLE;
        if (caption.getVisibility()!=visibility) caption.setVisibility(visibility);
    }
    private void editAuthor(TextView author) {
        String key=(String)author.getTag();
        if (key==null) return;
        EditText field=new EditText(activity);
        field.setSingleLine(true);
        if (!"저자 입력".contentEquals(author.getText())) field.setText(author.getText());
        new android.app.AlertDialog.Builder(activity).setTitle("저자 이름").setView(field)
            .setNegativeButton("취소",null).setPositiveButton("저장",(d,w)->{
                String value=field.getText().toString().trim();
                if (value.isEmpty()) activity.prefs.edit().remove("author-"+key).apply();
                else activity.prefs.edit().putString("author-"+key,value).apply();
                author.invalidate();
            }).show();
    }
    private void tapTitle(AppWidgetHostView widget, TextView caption) {
        if ("책 제목 입력".contentEquals(caption.getText()) && editTitle(caption)) return;
        String app=currentReader();
        if (!app.isEmpty()) { activity.launch(app); return; }
        View target=widget.findViewById(coverId);
        while (target!=null && target!=widget) {
            if (target.hasOnClickListeners() && target.performClick()) return;
            target=target.getParent() instanceof View ? (View)target.getParent() : null;
        }
        open();
    }
    private boolean editTitle(TextView caption) {
        String saveKey=(String)caption.getTag(R.id.tv_book_title);
        if (saveKey==null) return false;
        EditText field=new EditText(activity);
        field.setSingleLine(true);
        field.setText("책 제목 입력".contentEquals(caption.getText()) ? "" : caption.getText());
        new android.app.AlertDialog.Builder(activity).setTitle("이 표지의 책 제목").setView(field)
            .setNegativeButton("취소",null).setPositiveButton("저장",(d,w)->{
                String title=field.getText().toString().trim();
                if(title.isEmpty()) activity.prefs.edit().remove(saveKey).apply();
                else activity.prefs.edit().putString(saveKey,title).apply();
                caption.invalidate();
            }).show();
        return true;
    }
    private void enlargeCover(AppWidgetHostView widget) {
        // Millie can replace its RemoteViews after reload. Adapt only its known cover layout.
        android.content.res.Resources resources;
        try { resources=activity.getPackageManager().getResourcesForApplication(PACKAGE); }
        catch (android.content.pm.PackageManager.NameNotFoundException e) {return;}
        int coverId=resources.getIdentifier("recentbook_widget_cover","id",PACKAGE);
        if (coverId==0) return;
        View cover=widget.findViewById(coverId);
        if (cover==null || !(cover.getParent() instanceof FrameLayout)) return;
        FrameLayout image=(FrameLayout)cover.getParent();
        if (!(image.getParent() instanceof FrameLayout)) return;
        FrameLayout tile=(FrameLayout)image.getParent();
        if (!(tile.getParent() instanceof ViewGroup)) return;
        ViewGroup group=(ViewGroup)tile.getParent();
        View progress=tile.findViewById(resources.getIdentifier("recentbook_widget_progress","id",PACKAGE));
        if (progress==null || progress.getParent()!=tile || image.getHeight()==0 || image.getWidth()==0 || group.getHeight()==0 || group.getWidth()==0) return;
        int gap=activity.dp(2);
        int barSpace=progress.getVisibility()==View.VISIBLE ? progress.getHeight()+gap : 0;
        float inner=Math.min((tile.getWidth()-2*gap)/(float)image.getWidth(),
            (tile.getHeight()-barSpace-2*gap)/(float)image.getHeight());
        if (inner<=0) return;
        float imageHeight=image.getHeight()*inner;
        float top=(tile.getHeight()-barSpace-imageHeight)/2f;
        image.setScaleX(inner);
        image.setScaleY(inner);
        image.setTranslationY(top-image.getTop()+(imageHeight-image.getHeight())/2f);
        progress.setScaleX(inner);
        progress.setTranslationY(top+imageHeight+gap-progress.getTop());
        if (!(group.getParent() instanceof ViewGroup)) return;
        ViewGroup content=(ViewGroup)group.getParent();
        int width=content.getWidth();
        float imageWidth=image.getWidth()*inner;
        float outer=Math.min(width/imageWidth,content.getHeight()/(imageHeight+barSpace));
        if (outer<=0) return;
        // Scale about the artwork itself so the widget's surrounding margins do not limit its size.
        float centerX=tile.getLeft()+image.getLeft()+image.getWidth()/2f;
        float centerY=tile.getTop()+top+(imageHeight+barSpace)/2f;
        group.setPivotX(centerX);
        group.setPivotY(centerY);
        group.setScaleX(outer);
        group.setScaleY(outer);
        group.setTranslationX(width/2f-group.getLeft()-centerX);
        group.setTranslationY(content.getHeight()/2f-group.getTop()-centerY);
    }
    private String currentReader() {
        TextView author=activity.findViewById(R.id.book_author);
        return author==null || author.getTag()==null ? "" : activity.stored("reader-"+author.getTag());
    }
    void open() {
        String app=currentReader();
        if (!app.isEmpty()) {activity.launch(app); return;}
        Intent launch=activity.getPackageManager().getLaunchIntentForPackage(PACKAGE);
        if (launch!=null) activity.startActivity(launch);
    }
}



