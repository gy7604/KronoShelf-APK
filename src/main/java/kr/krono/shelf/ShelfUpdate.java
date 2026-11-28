package kr.krono.shelf;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.*;
import android.net.Uri;
import android.provider.Settings;
import androidx.core.content.FileProvider;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Arrays;
import java.util.concurrent.*;

final class ShelfUpdate {
    static final int PERMISSION=43;
    private static final String REPO="gy7604/KronoShelf-APK";
    private static final ExecutorService IO=Executors.newSingleThreadExecutor();
    private final ShelfActivity activity;
    private boolean busy;

    ShelfUpdate(ShelfActivity activity) { this.activity=activity; }

    private PackageInfo installed() throws PackageManager.NameNotFoundException {
        return activity.getPackageManager().getPackageInfo(activity.getPackageName(),PackageManager.GET_SIGNING_CERTIFICATES);
    }
    String versionName() {
        try { return installed().versionName; }
        catch (PackageManager.NameNotFoundException e) { return ""; }
    }
    private void ui(Runnable action) {
        activity.runOnUiThread(()->{if (!activity.isDestroyed() && !activity.isFinishing()) action.run();});
    }
    private static void fetch(String address,OutputStream out,int limit) throws IOException {
        HttpURLConnection c=(HttpURLConnection)new URL(address).openConnection();
        c.setConnectTimeout(15000); c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent","KronoShelf-Updater");
        try {
            if(c.getResponseCode()!=200) throw new IOException("HTTP "+c.getResponseCode());
            try (InputStream in=c.getInputStream()) {
                byte[] buffer=new byte[8192];
                int len,total=0;
                while ((len=in.read(buffer))!=-1) {
                    total+=len;
                    if(total>limit) throw new IOException("파일 크기 초과");
                    out.write(buffer,0,len);
                }
            }
        } finally { c.disconnect(); }
    }
    void check() {
        if(busy) return;
        busy=true; activity.notice("새 버전을 확인하는 중입니다");
        IO.execute(()->{
            try {
                ByteArrayOutputStream data=new ByteArrayOutputStream();
                fetch("https://api.github.com/repos/"+REPO+"/releases/latest",data,512*1024);
                JSONObject release=new JSONObject(data.toString(StandardCharsets.UTF_8.name()));
                String tag=release.getString("tag_name");
                if(!tag.matches("v[1-9][0-9]{0,8}")) throw new IOException("버전 정보 오류");
                int code=Integer.parseInt(tag.substring(1));
                if(code<=installed().getLongVersionCode()) {
                    ui(()->{busy=false; activity.notice("현재 최신 버전입니다");}); return;
                }
                JSONArray assets=release.getJSONArray("assets");
                boolean found=false;
                for(int i=0;i<assets.length();i++)
                    if("KronoShelf.apk".equals(assets.getJSONObject(i).getString("name"))) found=true;
                if(!found) throw new IOException("업데이트 APK 없음");
                ui(()->{
                    busy=false;
                    new AlertDialog.Builder(activity).setTitle("새 버전이 있습니다")
                        .setMessage(release.optString("name",tag)).setNegativeButton("취소",null)
                        .setPositiveButton("다운로드 및 설치",(d,w)->download(code)).show();
                });
            } catch(Exception e) { error(e); }
        });
    }
    private void error(Exception e) {
        ui(()->{busy=false; activity.notice("업데이트 실패 · "+e.getMessage());});
    }
    private File apk(int code) {return new File(new File(activity.getCacheDir(),"updates"),"v"+code+".apk");}
    private void verify(File file,int code) throws Exception {
        PackageInfo current=installed();
        PackageInfo next=activity.getPackageManager().getPackageArchiveInfo(file.getPath(),PackageManager.GET_SIGNING_CERTIFICATES);
        if(next==null || !current.packageName.equals(next.packageName) || next.getLongVersionCode()!=code
            || code<=current.getLongVersionCode() || next.signingInfo==null
            || !Arrays.equals(current.signingInfo.getApkContentsSigners(),next.signingInfo.getApkContentsSigners()))
            throw new IOException("패키지, 버전 또는 서명이 일치하지 않습니다");
    }
    private void download(int code) {
        if(busy) return;
        busy=true; activity.notice("업데이트를 다운로드하는 중입니다");
        IO.execute(()->{
            File target=apk(code), temp=null;
            try {
                Files.createDirectories(target.getParentFile().toPath());
                temp=File.createTempFile("download-",".apk",target.getParentFile());
                try(OutputStream out=new FileOutputStream(temp)) {
                    fetch("https://github.com/"+REPO+"/releases/download/v"+code+"/KronoShelf.apk",out,64*1024*1024);
                }
                verify(temp,code);
                Files.move(temp.toPath(),target.toPath(),StandardCopyOption.REPLACE_EXISTING);
                ui(()->{
                    busy=false;
                    activity.prefs.edit().putInt("pendingUpdate",code).apply();
                    try {
                        if(activity.getPackageManager().canRequestPackageInstalls()) install(code);
                        else activity.startActivityForResult(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:"+activity.getPackageName())),PERMISSION);
                    } catch(RuntimeException e) {error(e);}
                });
            } catch(Exception e){error(e);}
            finally {if(temp!=null) temp.delete();}
        });
    }
    void afterPermission() {
        int code=activity.prefs.getInt("pendingUpdate",0);
        if(code==0) return;
        if(!activity.getPackageManager().canRequestPackageInstalls()) {
            activity.notice("설치 허용을 취소했습니다"); return;
        }
        try { verify(apk(code),code); install(code); } catch(Exception e) {error(e);}
    }
    private void install(int code) {
        Uri uri=FileProvider.getUriForFile(activity,activity.getPackageName()+".updates",apk(code));
        activity.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
        activity.prefs.edit().remove("pendingUpdate").apply();
    }
}
