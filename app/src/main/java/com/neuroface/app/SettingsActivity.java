package com.neuroface.app;

import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;

public class SettingsActivity extends AppCompatActivity {
    private int dp(float v){ return (int)(v*getResources().getDisplayMetrics().density+0.5f); }
    private android.content.SharedPreferences prefs;
    private LinearLayout root;
    private EditText ip, port;
    private Switch showPoints;
    private Spinner quality, fps, resolution, camera;

    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        prefs=getSharedPreferences("settings",MODE_PRIVATE);
        getWindow().setStatusBarColor(Color.rgb(13,10,31));
        getWindow().setNavigationBarColor(Color.rgb(13,10,31));
        ScrollView scroll=new ScrollView(this);
        root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18),dp(18),dp(18),dp(28)); root.setBackgroundColor(Color.rgb(13,10,31));
        scroll.addView(root);
        TextView title=label("⚙  "+I18n.t(this,"НАСТРОЙКИ"),24,true);
        title.setPadding(0,0,0,dp(18)); root.addView(title);
        addSection("ЯЗЫК");
        Button lang=new Button(this); lang.setText(I18n.t(this,"ЯЗЫК / LANGUAGE")+"  ·  "+languageName());
        lang.setAllCaps(false); lang.setOnClickListener(v->I18n.showPicker(this,lang,()->{lang.setText(I18n.t(this,"ЯЗЫК / LANGUAGE")+"  ·  "+languageName());recreate();}));
        root.addView(lang,lp());
        addSection("ОТОБРАЖЕНИЕ");
        showPoints=new Switch(this); showPoints.setText(I18n.t(this,"Показывать точки на лице"));
        showPoints.setTextColor(Color.WHITE); showPoints.setChecked(prefs.getBoolean("show_points",true));
        root.addView(showPoints,lp());
        addSection("ПОДКЛЮЧЕНИЕ");
        ip=edit(I18n.t(this,"IP компьютера"),prefs.getString("ip","192.168.0.36"),false);
        port=edit(I18n.t(this,"Порт"),String.valueOf(prefs.getInt("port",11111)),true);
        addSection("ВИДЕО");
        quality=spinner(new String[]{I18n.t(this,"Экономное"),I18n.t(this,"Сбалансированное"),I18n.t(this,"Высокое")},new String[]{"low","balanced","high"},prefs.getString("quality","high"));
        fps=spinner(new String[]{"15 FPS","24 FPS","30 FPS","60 FPS"},new String[]{"15","24","30","60"},String.valueOf(prefs.getInt("fps",30)));
        resolution=spinner(new String[]{"640 × 480","720 × 720","1280 × 720","1920 × 1080"},new String[]{"640x480","720x720","1280x720","1920x1080"},prefs.getString("resolution","640x480"));
        camera=spinner(new String[]{I18n.t(this,"Фронтальная камера"),I18n.t(this,"Основная камера")},new String[]{"front","back"},prefs.getString("camera","front"));
        addSection("КАМЕРА И ОБРАБОТКА");
        addRow("Качество обработки",quality); addRow("Частота кадров",fps); addRow("Разрешение",resolution); addRow("Источник камеры",camera);
        TextView note=label(I18n.t(this,"FPS задаёт частоту обработки кадров распознавания лица; частота предпросмотра зависит от камеры. Доступные разрешения зависят от устройства."),12,false);
        note.setTextColor(Color.rgb(166,158,190)); note.setPadding(0,dp(12),0,dp(12)); root.addView(note);
        Button save=new Button(this); save.setText(I18n.t(this,"СОХРАНИТЬ")); save.setAllCaps(false);
        save.setTextColor(Color.WHITE); save.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(139,76,255)));
        save.setOnClickListener(v->save()); root.addView(save,lp());
        setContentView(scroll);
    }
    private String languageName(){String[] names={"Русский","English","中文","Deutsch","Français","Español","日本語","한국어"};String[] codes={"ru","en","zh","de","fr","es","ja","ko"};String c=I18n.language(this);for(int i=0;i<codes.length;i++)if(codes[i].equals(c))return names[i];return "English";}
    private TextView label(String s,int size,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextColor(Color.WHITE);t.setTextSize(size);if(bold)t.setTypeface(null,1);return t;}
    private void addSection(String s){TextView t=label(I18n.t(this,s),12,true);t.setTextColor(Color.rgb(181,142,255));t.setPadding(0,dp(18),0,dp(8));root.addView(t);}
    private LinearLayout.LayoutParams lp(){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(50));p.bottomMargin=dp(8);return p;}
    private EditText edit(String hint,String value,boolean numeric){EditText e=new EditText(this);e.setSingleLine(true);e.setHint(hint);e.setText(value);e.setTextColor(Color.WHITE);e.setHintTextColor(Color.LTGRAY);e.setPadding(dp(14),0,dp(12),0);e.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(156,116,255)));if(numeric)e.setInputType(2);root.addView(e,lp());return e;}
    private Spinner spinner(String[] labels,String[] values,String selected){Spinner s=new Spinner(this);ArrayAdapter<String>a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,labels);s.setAdapter(a);for(int i=0;i<values.length;i++)if(values[i].equals(selected)){s.setSelection(i);break;}s.setTag(values);return s;}
    private void addRow(String title,Spinner s){LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);TextView t=label(I18n.t(this,title),14,false);row.addView(t,new LinearLayout.LayoutParams(0,dp(52),1));row.addView(s,new LinearLayout.LayoutParams(dp(165),dp(52)));root.addView(row);}
    private String selected(Spinner s){String[] values=(String[])s.getTag();return values[s.getSelectedItemPosition()];}
    private void save(){String host=ip.getText().toString().trim();int p;try{p=Integer.parseInt(port.getText().toString().trim());if(p<1||p>65535)throw new Exception();}catch(Exception e){port.setError(I18n.t(this,"Порт: 1–65535"));return;}if(host.isEmpty()){ip.setError(I18n.t(this,"Укажи IP компьютера"));return;}
        prefs.edit().putString("ip",host).putInt("port",p).putBoolean("show_points",showPoints.isChecked()).putString("quality",selected(quality)).putInt("fps",Integer.parseInt(selected(fps))).putString("resolution",selected(resolution)).putString("camera",selected(camera)).apply();
        Toast.makeText(this,I18n.t(this,"Настройки сохранены"),Toast.LENGTH_SHORT).show();finish();
    }
}