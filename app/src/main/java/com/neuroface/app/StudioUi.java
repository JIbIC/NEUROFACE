package com.neuroface.app;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

final class StudioUi {
    static final int BG=0xff171625, CARD=0xff29263e, NAV=0xff2e293f,
            PURPLE=0xffc096ff, WHITE=0xfff9f7ff, MUTED=0xffbcb6cb;
    private StudioUi(){}
    static int dp(Context c,float d){return Math.round(d*c.getResources().getDisplayMetrics().density);}
    static GradientDrawable round(int color,float radius,Context c){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(c,radius));return d;
    }
    static GradientDrawable gradient(Context c,int a,int b,float radius){
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{a,b});
        d.setCornerRadius(dp(c,radius));return d;
    }
    static Drawable clickable(Context c,int color,float radius){
        return new RippleDrawable(ColorStateList.valueOf(0x33ffffff),round(color,radius,c),round(0xffffffff,radius,c));
    }
    static Drawable actionBackground(Context c){
        GradientDrawable bg=gradient(c,0xffac79ff,0xff6129eb,32);
        bg.setStroke(dp(c,2),0xffd5bcff);
        return new RippleDrawable(ColorStateList.valueOf(0x44ffffff),bg,round(0xffffffff,32,c));
    }
    static TextView text(Context c,String text,float size,int color,boolean bold){
        TextView t=new TextView(c);t.setText(text);t.setTextSize(size);t.setTextColor(color);
        t.setGravity(Gravity.CENTER_VERTICAL); if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        return t;
    }
    static void insets(Activity a,View root,int horizontal,int top,int bottom){
        WindowCompat.setDecorFitsSystemWindows(a.getWindow(),false);
        a.getWindow().setStatusBarColor(Color.TRANSPARENT);a.getWindow().setNavigationBarColor(Color.TRANSPARENT);
        if(android.os.Build.VERSION.SDK_INT>=29)a.getWindow().setNavigationBarContrastEnforced(false);
        WindowCompat.getInsetsController(a.getWindow(),root).setAppearanceLightStatusBars(false);
        WindowCompat.getInsetsController(a.getWindow(),root).setAppearanceLightNavigationBars(false);
        ViewCompat.setOnApplyWindowInsetsListener(root,(v,in)->{
            androidx.core.graphics.Insets bars=in.getInsets(WindowInsetsCompat.Type.systemBars()|WindowInsetsCompat.Type.displayCutout());
            v.setPadding(bars.left+dp(a,horizontal),bars.top+dp(a,top),bars.right+dp(a,horizontal),bars.bottom+dp(a,bottom));return in;
        });
        ViewCompat.requestApplyInsets(root);
    }
    static Button button(Context c,String s,boolean primary){
        Button b=new Button(c);b.setText(s);b.setAllCaps(false);b.setTextColor(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{0xffa19bad,WHITE}));b.setTextSize(15);
        b.setMinHeight(0);b.setMinimumHeight(0);b.setPadding(dp(c,12),0,dp(c,12),0);
        b.setBackground(primary?actionBackground(c):clickable(c,CARD,14));
        b.setBackgroundTintList(null);b.setStateListAnimator(null);
        return b;
    }
    static LinearLayout navigation(Context c,boolean home,Runnable openHome,Runnable openReport){
        LinearLayout row=new LinearLayout(c);row.setGravity(Gravity.CENTER);row.setBackgroundColor(NAV);
        addTab(row,"capture",I18n.t(c,"Захват мимики"),home,openHome);
        addTab(row,"portrait",I18n.t(c,"Создание своего ZOI"),!home,openReport);
        return row;
    }
    private static void addTab(LinearLayout row,String icon,String title,boolean selected,Runnable callback){
        Context c=row.getContext();int color=selected?PURPLE:MUTED;
        LinearLayout tab=new LinearLayout(c);tab.setOrientation(LinearLayout.VERTICAL);tab.setGravity(Gravity.CENTER);
        tab.setBackground(clickable(c,NAV,0));
        Icon image=new Icon(c,icon,color);tab.addView(image,new LinearLayout.LayoutParams(dp(c,28),dp(c,28)));
        TextView text=text(c,title,13,color,selected);text.setMaxLines(2);text.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(c,4);tab.addView(text,p);
        tab.setContentDescription(title);tab.setSelected(selected);tab.setOnClickListener(v->{if(callback!=null)callback.run();});
        row.addView(tab,new LinearLayout.LayoutParams(0,-1,1));
    }
    static final class Icon extends View {
        final String type;final Paint p=new Paint(3); final int color;
        Icon(Context c,String type,int color){super(c);this.type=type;this.color=color;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        private void line(Canvas c,float... xy){Path a=new Path();a.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)a.lineTo(xy[i],xy[i+1]);c.drawPath(a,p);}
        private void fill(Canvas c,float... xy){p.setStyle(Paint.Style.FILL);Path a=new Path();a.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)a.lineTo(xy[i],xy[i+1]);a.close();c.drawPath(a,p);p.setStyle(Paint.Style.STROKE);}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);float size=Math.min(getWidth(),getHeight());c.save();c.translate((getWidth()-size)/2,(getHeight()-size)/2);c.scale(size/24,size/24);
            p.setColor(color);p.setStrokeWidth(1.8f);p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
            switch(type){
                case "capture":
                    line(c,2,8,2,4,4,2,8,2);line(c,16,2,20,2,22,4,22,8);
                    line(c,2,16,2,20,4,22,8,22);line(c,16,22,20,22,22,20,22,16);
                    line(c,8,9,8,11);line(c,16,9,16,11);
                    c.drawArc(7,10,17,17,25,130,false,p);break;
                case "portrait":
                    c.drawCircle(9,7,4.5f,p);
                    Path shoulders=new Path();
                    shoulders.moveTo(2,21);shoulders.cubicTo(2,15,6,13.8f,9,13.8f);
                    shoulders.lineTo(10.5f,14);shoulders.moveTo(2,21);shoulders.lineTo(9,21);
                    c.drawPath(shoulders,p);
                    line(c,12,21,12.8f,17.4f,19.5f,10.7f,22.3f,13.5f,15.6f,20.2f,12,21);
                    line(c,17.7f,12.5f,20.5f,15.3f);break;
                case "update":
                    line(c,12,2,12,15);line(c,7,10,12,15,17,10);
                    line(c,3,15,3,21,21,21,21,15);break;
                case "gear":
                    Path gear=new Path();
                    for(int i=0;i<32;i++){double a=Math.PI*2*i/32-Math.PI/2;float r=(i%4==0||i%4==3)?8.4f:10.4f;float x=12+(float)Math.cos(a)*r,y=12+(float)Math.sin(a)*r;if(i==0)gear.moveTo(x,y);else gear.lineTo(x,y);}
                    gear.close();c.drawPath(gear,p);c.drawCircle(12,12,4,p);break;
                case "camera":p.setStyle(Paint.Style.FILL);c.drawRoundRect(2,6,22,21,3,3,p);c.drawRoundRect(8,3,16,9,2,2,p);p.setStyle(Paint.Style.STROKE);p.setColor(0xff7737e9);p.setStrokeWidth(2.6f);c.drawCircle(12,13,4.1f,p);break;
                case "globe":c.drawCircle(12,12,10,p);c.drawOval(7,2,17,22,p);line(c,2.5f,12,21.5f,12);c.drawArc(3,3,21,13,18,144,false,p);c.drawArc(3,11,21,21,198,144,false,p);break;
                case "points":line(c,2,8,2,3,7,3);line(c,17,3,22,3,22,8);line(c,2,16,2,21,7,21);line(c,17,21,22,21,22,16);p.setStyle(Paint.Style.FILL);c.drawCircle(12,12,3,p);break;
                case "wifi":c.drawArc(0,3,24,27,222,96,false,p);c.drawArc(4,8,20,24,222,96,false,p);c.drawArc(8,13,16,21,222,96,false,p);p.setStyle(Paint.Style.FILL);c.drawCircle(12,20,1.3f,p);break;
                case "port":line(c,8,3,16,3,19,6,19,10,5,10,5,20,19,20,19,15,9,15);line(c,12,3,12,6);break;
                case "video":p.setStyle(Paint.Style.FILL);c.drawRoundRect(2,5,16,19,2,2,p);fill(c,16,10,23,6,23,18,16,14);break;
                case "star":Path star=new Path();for(int i=0;i<10;i++){double a=-Math.PI/2+i*Math.PI/5;float r=i%2==0?11:5;float x=12+(float)Math.cos(a)*r,y=12+(float)Math.sin(a)*r;if(i==0)star.moveTo(x,y);else star.lineTo(x,y);}star.close();p.setStyle(Paint.Style.FILL);c.drawPath(star,p);break;
                case "speed":c.drawArc(2,4,22,24,175,190,false,p);line(c,12,14,17,8);line(c,5,11,7,12);line(c,12,5,12,8);break;
                case "screen":c.drawRoundRect(2,4,22,20,2,2,p);line(c,5,7,7,7);line(c,17,17,19,17);break;
                case "info":c.drawCircle(12,12,10,p);line(c,12,11,12,17);p.setStyle(Paint.Style.FILL);c.drawCircle(12,7,1.2f,p);break;
                case "back":line(c,15,4,7,12,15,20);break;
                case "chevron":line(c,9,5,16,12,9,19);break;
            }c.restore();
        }
    }
}
