package com.neuroface.app;

import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import org.json.*;
import java.io.*;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import java.util.concurrent.*;

final class GithubUpdates {
    private static final String REPO="JIbIC/NEUROFACE";
    private static final String RELEASES="https://github.com/"+REPO+"/releases";
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final SettingsActivity activity;
    private volatile boolean closed;
    GithubUpdates(SettingsActivity activity){this.activity=activity;}
    private String t(String key){return I18n.t(activity,key);}
    void close(){
        closed=true;
        worker.shutdownNow();
    }
    private JSONObject latest() throws Exception{
        HttpsURLConnection c=(HttpsURLConnection)new URL("https://api.github.com/repos/"+REPO+"/releases/latest").openConnection();
        c.setConnectTimeout(8000);c.setReadTimeout(10000);c.setUseCaches(false);
        c.setRequestProperty("User-Agent","NEUROFACE-Android");
        c.setRequestProperty("Accept","application/vnd.github+json");
        try{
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
    private void open(String url){
        try{activity.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}
        catch(android.content.ActivityNotFoundException e){Toast.makeText(activity,t("Нет браузера"),Toast.LENGTH_LONG).show();}
    }
    void check(TextView label,String installed){
        View row=(View)label.getParent();
        if(!row.isEnabled()||closed)return;
        row.setEnabled(false);label.setText(t("Проверка…"));
        worker.execute(()->{
            String tag=null,download=null;
            boolean ok=false;
            try{
                JSONObject release=latest();
                if(release.getBoolean("draft")||release.getBoolean("prerelease"))throw new IOException();
                tag=release.getString("tag_name");
                if(ReleaseVersion.newer(tag,installed)){
                    JSONArray assets=release.getJSONArray("assets");
                    for(int i=0;i<assets.length();i++){
                        JSONObject asset=assets.getJSONObject(i);
                        String name=asset.getString("name");
                        if(!name.matches("[a-zA-Z0-9_.-]+[.]apk")||!"uploaded".equals(asset.optString("state"))||asset.optLong("size")<=0)continue;
                        String expected=RELEASES+"/download/"+tag+"/"+name;
                        if(expected.equals(asset.getString("browser_download_url"))){
                            download=expected;
                            if(name.equals("app-release.apk"))break;
                        }
                    }
                    if(download==null)throw new IOException();
                }
                ok=true;
            }catch(Exception ignored){}
            final String assetUrl=download,version=tag;
            final boolean success=ok;
            activity.runOnUiThread(()->{
                if(closed||activity.isFinishing()||activity.isDestroyed())return;
                row.setEnabled(true);label.setText(installed);
                AlertDialog.Builder dialog=new AlertDialog.Builder(activity).setTitle(t("Обновления"));
                if(!success)dialog.setMessage(t("Не удалось проверить обновления.")).setPositiveButton("GitHub",(d,i)->open(RELEASES));
                else if(assetUrl==null)dialog.setMessage(t("Установлена последняя версия")+" · "+installed);
                else dialog.setMessage(installed+" → "+version+"\n\n"+t("Откройте скачанный APK и подтвердите установку."))
                        .setPositiveButton(t("Скачать APK"),(d,i)->open(assetUrl));
                dialog.setNegativeButton(android.R.string.cancel,null).show();
            });
        });
    }
}
