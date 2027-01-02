package com.neuroface.app;

import android.content.*;
import android.content.pm.*;
import android.net.*;
import android.provider.Settings;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.lifecycle.Lifecycle;
import org.json.*;
import java.io.*;
import java.net.URL;
import java.security.MessageDigest;
import javax.net.ssl.HttpsURLConnection;
import java.util.concurrent.*;

final class GithubUpdates {
    private static final String REPO="JIbIC/inZOI-Face-Studio";
    private static final String OLD_REPO="JIbIC/NEUROFACE";
    private static final Object FILE_LOCK=new Object();
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final AppCompatActivity activity;
    private volatile boolean closed;
    private boolean busy;
    private File pending;
    private Runnable deferred;
    GithubUpdates(AppCompatActivity activity){this.activity=activity;}
    private String t(String key){return I18n.t(activity,key);}
    private SharedPreferences prefs(){return activity.getSharedPreferences("settings",0);}
    void close(){closed=true;deferred=null;worker.shutdownNow();}
    private boolean visible(){
        return !closed&&!activity.isFinishing()&&!activity.isDestroyed()
            &&activity.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED);
    }
    private void display(Runnable action){
        activity.runOnUiThread(()->{
            if(closed)return;
            if(visible())action.run();else deferred=action;
        });
    }
    void resume(){
        if(pending!=null){
            File apk=pending;pending=null;
            if(activity.getPackageManager().canRequestPackageInstalls())install(apk);
            return;
        }
        if(deferred!=null){Runnable r=deferred;deferred=null;r.run();}
    }
    void automatic(){
        if(!visible()||busy||"off".equals(prefs().getString("auto_update","wifi")))return;
        long age=System.currentTimeMillis()-prefs().getLong("last_check",0);
        if(age>=0&&age<6*3600000L)return;
        try{check(null,activity.getPackageManager().getPackageInfo(activity.getPackageName(),0).versionName);}
        catch(PackageManager.NameNotFoundException ignored){}
    }
    private HttpsURLConnection connect(String url)throws Exception{
        HttpsURLConnection c=(HttpsURLConnection)new URL(url).openConnection();
        c.setConnectTimeout(10000);c.setReadTimeout(20000);c.setUseCaches(false);
        c.setRequestProperty("User-Agent","NEUROFACE-Android");
        return c;
    }
    private JSONObject latest()throws Exception{
        try{return requestLatest(REPO);}catch(FileNotFoundException missing){return requestLatest(OLD_REPO);}
    }
    private JSONObject requestLatest(String repo)throws Exception{
        HttpsURLConnection c=connect("https://api.github.com/repos/"+repo+"/releases/latest");
        try{
            if(c.getResponseCode()==404)throw new FileNotFoundException();
            if(c.getResponseCode()!=200)throw new IOException();
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buffer=new byte[8192];
                for(int n;(n=in.read(buffer))!=-1;){
                    if(closed||out.size()+n>1048576)throw new IOException();
                    out.write(buffer,0,n);
                }
                return new JSONObject(out.toString("UTF-8"));
            }
        }finally{c.disconnect();}
    }
    private static class Asset {
        String tag,url,digest; long size;
    }
    private Asset find(String installed)throws Exception{
        JSONObject r=latest();
        if(r.getBoolean("draft")||r.getBoolean("prerelease"))throw new IOException();
        String tag=r.getString("tag_name");
        if(!ReleaseVersion.newer(tag,installed))return null;
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("APK-CERT-SHA256: ([0-9a-f]{64})").matcher(r.optString("body"));
        if(m.find()){
            PackageInfo info=activity.getPackageManager().getPackageInfo(activity.getPackageName(),PackageManager.GET_SIGNATURES);
            if(info.signatures==null||info.signatures.length!=1||
                !m.group(1).equals(UpdateFile.hex(MessageDigest.getInstance("SHA-256").digest(info.signatures[0].toByteArray()))))
                throw new WrongSigner();
        }
        JSONArray list=r.getJSONArray("assets");
        for(String name:new String[]{"app-release.apk","app-debug.apk"}){
            for(int i=0;i<list.length();i++){
                JSONObject a=list.getJSONObject(i);
                if(!name.equals(a.getString("name"))||!"uploaded".equals(a.optString("state")))continue;
                Asset asset=new Asset();asset.tag=tag;asset.url=a.getString("browser_download_url");
                asset.size=a.getLong("size");asset.digest=a.getString("digest");
                if(ReleaseVersion.trusted(asset.url,tag,name)&&asset.size>0&&asset.size<=UpdateFile.LIMIT
                    &&asset.digest.matches("sha256:[a-f0-9]{64}"))return asset;
            }
        }
        throw new IOException();
    }
    private void browser(){
        try{activity.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/"+OLD_REPO+"/releases")));}
        catch(ActivityNotFoundException e){Toast.makeText(activity,t("Нет браузера"),Toast.LENGTH_LONG).show();}
    }
    private AlertDialog.Builder dialog(){
        return new AlertDialog.Builder(activity).setTitle(t("Обновления")).setNegativeButton(android.R.string.cancel,null);
    }
    private void problem(String key){
        dialog().setMessage(t(key)).setPositiveButton("GitHub",(d,i)->browser()).show();
    }
    private boolean unmetered(){
        ConnectivityManager cm=activity.getSystemService(ConnectivityManager.class);
        return cm!=null&&cm.getActiveNetwork()!=null&&!cm.isActiveNetworkMetered();
    }
    void check(TextView label,String installed){
        if(busy||closed)return;
        boolean auto=label==null;
        busy=true;
        if(!auto)label.setText(t("Проверка…"));
        worker.execute(()->{
            try{
                Asset a=find(installed);
                if(auto&&a!=null&&"wifi".equals(prefs().getString("auto_update","wifi"))&&unmetered()){
                    download(a,true);return;
                }
                display(()->{
                    busy=false;
                    if(!auto)label.setText(installed);
                    if(auto&&"off".equals(prefs().getString("auto_update","wifi")))return;
                    prefs().edit().putLong("last_check",System.currentTimeMillis()).apply();
                    if(a==null){
                        if(!auto)dialog().setMessage(t("Установлена последняя версия")+" · "+installed).show();
                    }else dialog().setMessage(installed+" → "+a.tag+" · "+Math.round(a.size/1048576.0)+" MB")
                        .setPositiveButton(t("Скачать APK"),(d,i)->{
                            busy=true;Toast.makeText(activity,t("Загрузка…"),Toast.LENGTH_SHORT).show();
                            worker.execute(()->download(a,false));
                        }).show();
                });
            }catch(Exception e){
                display(()->{
                    busy=false;
                    if(!auto)label.setText(installed);
                    if(e instanceof WrongSigner){
                        prefs().edit().putLong("last_check",System.currentTimeMillis()).apply();
                        problem("Другая подпись APK. Обновление поверх этой версии невозможно.");
                    }else if(!auto)problem("Не удалось проверить обновления.");
                });
            }
        });
    }
    private static class WrongSigner extends IOException {}
    private File verified(Asset a,boolean auto)throws Exception{
        synchronized(FILE_LOCK){
            File folder=new File(activity.getCacheDir(),"updates");
            if(!folder.isDirectory()&&!folder.mkdirs())throw new IOException();
            File apk=new File(folder,a.digest.substring(7)+".apk");
            File tmp=File.createTempFile("update",".apk",folder);
            try{
                if(apk.exists()){
                    try(InputStream in=new FileInputStream(apk);OutputStream out=new FileOutputStream(tmp)){
                        UpdateFile.copy(in,out,a.size,a.digest);
                    }catch(Exception e){apk.delete();throw e;}
                }else{
                    HttpsURLConnection c=connect(a.url);
                    try{
                        if(c.getResponseCode()!=200)throw new IOException();
                        try(InputStream in=new FilterInputStream(c.getInputStream()){
                            @Override public int read(byte[] b,int off,int len)throws IOException{
                                if(auto&&(!unmetered()||!"wifi".equals(prefs().getString("auto_update","wifi"))))throw new IOException();
                                return super.read(b,off,len);
                            }
                        };OutputStream out=new FileOutputStream(tmp)){
                            UpdateFile.copy(in,out,a.size,a.digest);
                        }
                    }finally{c.disconnect();}
                }
                PackageManager pm=activity.getPackageManager();
                PackageInfo local=pm.getPackageInfo(activity.getPackageName(),PackageManager.GET_SIGNATURES);
                PackageInfo next=pm.getPackageArchiveInfo(tmp.getAbsolutePath(),PackageManager.GET_SIGNATURES);
                if(next==null||!local.packageName.equals(next.packageName)||next.versionCode<=local.versionCode
                    ||!a.tag.replaceFirst("^v","").equals(next.versionName))throw new IOException();
                if(local.signatures==null||local.signatures.length==0||!java.util.Arrays.equals(local.signatures,next.signatures))
                    throw new WrongSigner();
                if(!apk.exists()&&!tmp.renameTo(apk))throw new IOException();
                File[] files=folder.listFiles();
                if(files!=null)for(File f:files)if(!f.equals(apk))f.delete();
                return apk;
            }finally{tmp.delete();}
        }
    }
    private void download(Asset a,boolean auto){
        try{
            File apk=verified(a,auto);
            display(()->{
                busy=false;
                if(auto&&"off".equals(prefs().getString("auto_update","wifi")))return;
                prefs().edit().putLong("last_check",System.currentTimeMillis()).apply();
                dialog().setMessage("NEUROFACE "+a.tag).setPositiveButton(t("Установить"),(d,i)->install(apk)).show();
            });
        }catch(WrongSigner e){
            display(()->{
                busy=false;
                prefs().edit().putLong("last_check",System.currentTimeMillis()).apply();
                problem("Другая подпись APK. Обновление поверх этой версии невозможно.");
            });
        }catch(Exception e){display(()->{busy=false;if(!auto)problem("Не удалось загрузить или проверить APK.");});}
    }
    private void install(File apk){
        try{
            if(!activity.getPackageManager().canRequestPackageInstalls()){
                pending=apk;
                activity.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+activity.getPackageName())));
                return;
            }
            Uri uri=FileProvider.getUriForFile(activity,activity.getPackageName()+".updates",apk);
            activity.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
        }catch(RuntimeException e){pending=null;problem("Не удалось загрузить или проверить APK.");}
    }
}
