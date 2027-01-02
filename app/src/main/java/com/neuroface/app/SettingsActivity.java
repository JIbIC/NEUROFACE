package com.neuroface.app;

import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

public class SettingsActivity extends AppCompatActivity {
    private final GithubUpdates updates=new GithubUpdates(this);
    @Override protected void onPostResume(){super.onPostResume();updates.resume();}
    @Override protected void onDestroy(){updates.close();super.onDestroy();}
    private SharedPreferences prefs;
    private LinearLayout root;
    private int dp(float v){return StudioUi.dp(this,v);}
    private String t(String s){return I18n.t(this,s);}

    @Override protected void onCreate(Bundle b){
        super.onCreate(b);prefs=getSharedPreferences("settings",MODE_PRIVATE);
        LinearLayout outer=new LinearLayout(this);outer.setOrientation(LinearLayout.VERTICAL);outer.setBackgroundColor(StudioUi.BG);
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);header.setPadding(dp(6),0,dp(16),0);
        FrameLayout back=new FrameLayout(this);back.setBackground(StudioUi.clickable(this,StudioUi.BG,22));
        back.addView(new StudioUi.Icon(this,"back",StudioUi.WHITE),new FrameLayout.LayoutParams(dp(26),dp(26),Gravity.CENTER));
        back.setContentDescription(t("Назад"));back.setOnClickListener(v->finish());
        header.addView(back,new LinearLayout.LayoutParams(dp(44),dp(48)));
        TextView title=StudioUi.text(this,t("Настройки"),22,StudioUi.WHITE,true);header.addView(title,new LinearLayout.LayoutParams(-1,-1));
        outer.addView(header,new LinearLayout.LayoutParams(-1,dp(56)));
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setClipToPadding(false);scroll.setVerticalScrollBarEnabled(false);
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(16),dp(2),dp(16),dp(20));scroll.addView(root,new ScrollView.LayoutParams(-1,-2));
        outer.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));

        LinearLayout language=card(4);
        LinearLayout languageRow=row(language,"globe",false,58);
        LinearLayout languageText=new LinearLayout(this);languageText.setOrientation(LinearLayout.VERTICAL);languageText.setGravity(Gravity.CENTER_VERTICAL);
        TextView languageTitle=StudioUi.text(this,t("Язык / Language"),16,StudioUi.WHITE,false);
        TextView languageValue=StudioUi.text(this,languageName(),14,StudioUi.MUTED,false);
        languageText.addView(languageTitle);languageText.addView(languageValue);languageRow.addView(languageText,new LinearLayout.LayoutParams(0,-2,1));
        arrow(languageRow,StudioUi.MUTED);
        languageRow.setOnClickListener(v->I18n.showPicker(this,languageTitle,this::recreate));

        LinearLayout points=card(12);
        LinearLayout pointRow=row(points,"points",false,54);
        TextView showLabel=StudioUi.text(this,t("Показывать точки на лице"),15,StudioUi.WHITE,false);
        pointRow.addView(showLabel,new LinearLayout.LayoutParams(0,-2,1));
        Switch toggle=new Switch(this);toggle.setShowText(false);toggle.setChecked(prefs.getBoolean("show_points",true));
        toggle.setThumbTintList(ColorStateList.valueOf(StudioUi.WHITE));
        toggle.setTrackTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{0xffa064ff,0xff595368}));
        toggle.setContentDescription(t("Показывать точки на лице"));
        toggle.setOnCheckedChangeListener((button,checked)->prefs.edit().putBoolean("show_points",checked).apply());
        pointRow.addView(toggle,new LinearLayout.LayoutParams(-2,-2));
        pointRow.setOnClickListener(v->toggle.setChecked(!toggle.isChecked()));

        LinearLayout connection=card(12);
        final TextView ip=setting(connection,"wifi",t("IP-адрес"),prefs.getString("ip","192.168.0.36"),false,()->{});
        ip.setTag("ip");((View)ip.getParent()).setOnClickListener(v->editValue(ip,"ip",t("IP-адрес"),false));
        divider(connection);
        final TextView port=setting(connection,"port",t("Порт"),String.valueOf(prefs.getInt("port",11111)),false,()->{});
        ((View)port.getParent()).setOnClickListener(v->editValue(port,"port",t("Порт"),true));

        divider(connection);
        option(connection,"port",t("Формат передачи"),"protocol",new String[]{"Live Link Face v6","NEUROFACE JSON"},new String[]{"live","json"},"live",false);
        LinearLayout video=card(14);
        LinearLayout videoTitle=row(video,"video",false,48);videoTitle.setClickable(false);
        videoTitle.addView(StudioUi.text(this,t("Видео"),18,StudioUi.WHITE,true),new LinearLayout.LayoutParams(0,-2,1));
        divider(video);
        option(video,"star",t("Качество анализа и фото"),"quality",new String[]{t("Экономное"),t("Сбалансированное"),t("Высокое")},new String[]{"low","balanced","high"},"high",false);
        divider(video);
        option(video,"speed",t("Частота кадров"),"fps",new String[]{"15 FPS","24 FPS","30 FPS","60 FPS"},new String[]{"15","24","30","60"},"30",true);
        divider(video);
        option(video,"screen",t("Разрешение"),"resolution",new String[]{"640 × 480","720 × 720","1280 × 720","1920 × 1080"},new String[]{"640x480","720x720","1280x720","1920x1080"},"1280x720",false);
        divider(video);
        option(video,"camera",t("Источник"),"camera",new String[]{t("Фронтальная камера"),t("Основная камера")},new String[]{"front","back"},"front",false);

        LinearLayout updateCard=card(12);
        String version;
        try{version=getPackageManager().getPackageInfo(getPackageName(),0).versionName;}
        catch(android.content.pm.PackageManager.NameNotFoundException e){throw new IllegalStateException(e);}
        TextView installed=setting(updateCard,"update",t("Проверить обновления"),version,true,()->{});
        ((View)installed.getParent()).setOnClickListener(v->updates.check(installed,version));
        divider(updateCard);
        option(updateCard,"update",t("Автообновление"),"auto_update",
            new String[]{t("Безлимитная сеть"),t("Только проверка"),t("Выкл.")},
            new String[]{"wifi","check","off"},"wifi",false);
        LinearLayout note=card(0);LinearLayout noteRow=row(note,"info",true,0);noteRow.setClickable(false);
        TextView noteText=StudioUi.text(this,t("После возврата камера покажет фактические разрешение и FPS. Качество влияет на детализацию анализа и сжатие фото."),13,0xffd9c6f5,false);
        noteText.setPadding(0,dp(11),0,dp(11));noteRow.addView(noteText,new LinearLayout.LayoutParams(0,-2,1));
        setContentView(outer);StudioUi.insets(this,outer,0,0,0);
    }
    private LinearLayout card(int bottom){
        LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);c.setBackground(StudioUi.round(StudioUi.CARD,15,this));c.setClipToOutline(true);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(bottom);root.addView(c,p);return c;
    }
    private LinearLayout row(LinearLayout group,String icon,boolean note,int minHeight){
        LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(14),dp(3),dp(14),dp(3));r.setMinimumHeight(dp(minHeight));
        r.setBackground(StudioUi.clickable(this,note?0xff302743:StudioUi.CARD,0));
        StudioUi.Icon i=new StudioUi.Icon(this,icon,StudioUi.PURPLE);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(25),dp(25));p.rightMargin=dp(14);r.addView(i,p);
        group.addView(r,new LinearLayout.LayoutParams(-1,-2));return r;
    }
    private void arrow(LinearLayout r,int color){
        StudioUi.Icon arrow=new StudioUi.Icon(this,"chevron",color);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(16),dp(20));p.leftMargin=dp(6);r.addView(arrow,p);
    }
    private void divider(LinearLayout group){
        View v=new View(this);v.setBackgroundColor(0x15c4b8ea);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(1));p.leftMargin=dp(53);p.rightMargin=dp(12);group.addView(v,p);
    }
    private TextView setting(LinearLayout group,String icon,String label,String value,boolean purple,Runnable click){
        LinearLayout r=row(group,icon,false,50);
        TextView title=StudioUi.text(this,label,15,StudioUi.WHITE,false);r.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        TextView val=StudioUi.text(this,value,14,purple?StudioUi.PURPLE:StudioUi.MUTED,false);val.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        val.setMaxWidth(dp(156));r.addView(val,new LinearLayout.LayoutParams(-2,-2));
        arrow(r,purple?StudioUi.PURPLE:StudioUi.MUTED);r.setOnClickListener(v->click.run());return val;
    }
    private void option(LinearLayout group,String icon,String label,String key,String[] labels,String[] values,String fallback,boolean numeric){
        String saved=numeric?String.valueOf(prefs.getInt(key,Integer.parseInt(fallback))):prefs.getString(key,fallback);
        int selected=0;for(int i=0;i<values.length;i++)if(values[i].equals(saved))selected=i;
        TextView value=setting(group,icon,label,labels[selected],true,()->{});
        int[] index={selected};
        ((View)value.getParent()).setOnClickListener(v->new AlertDialog.Builder(this).setTitle(label)
            .setSingleChoiceItems(labels,index[0],(dialog,which)->{
                if(numeric)prefs.edit().putInt(key,Integer.parseInt(values[which])).apply();
                else prefs.edit().putString(key,values[which]).apply();
                index[0]=which;value.setText(labels[which]);dialog.dismiss();
            }).setNegativeButton(android.R.string.cancel,null).show());
    }
    private void editValue(TextView value,String key,String label,boolean numeric){
        EditText edit=new EditText(this);edit.setSingleLine(true);edit.setText(value.getText());edit.selectAll();
        edit.setInputType(numeric?InputType.TYPE_CLASS_NUMBER:InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
        FrameLayout box=new FrameLayout(this);box.setPadding(dp(24),dp(6),dp(24),0);box.addView(edit,new FrameLayout.LayoutParams(-1,-2));
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(label).setView(box).setNegativeButton(android.R.string.cancel,null)
            .setPositiveButton(t("СОХРАНИТЬ"),null).create();
        dialog.setOnShowListener(d->{
            edit.requestFocus();dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
                String text=edit.getText().toString().trim();
                if(numeric){
                    int port;
                    try{port=Integer.parseInt(text);if(port<1||port>65535)throw new NumberFormatException();}
                    catch(NumberFormatException e){edit.setError(t("Порт: 1–65535"));return;}
                    prefs.edit().putInt(key,port).apply();
                }else{if(text.isEmpty()){edit.setError(t("Укажи IP компьютера"));return;}prefs.edit().putString(key,text).apply();}
                value.setText(text);dialog.dismiss();
            });
        });dialog.show();
    }
    private String languageName(){String[] names={"Русский","English","中文","Deutsch","Français","Español","日本語","한국어"};String[] codes={"ru","en","zh","de","fr","es","ja","ko"};String code=I18n.language(this);for(int i=0;i<codes.length;i++)if(codes[i].equals(code))return names[i];return "English";}
}
