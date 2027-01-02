package com.neuroface.app;
public class PreviewGeometryTest {
    static void near(float v,float expected){if(Math.abs(v-expected)>.01f)throw new AssertionError(v+" != "+expected);}
    public static void main(String[] args){
        PreviewGeometry g=new PreviewGeometry(480,640,360,720,false);
        near(g.width,540);near(g.height,720);near(g.left,-90);near(g.top,0);
        near(g.x(.5f),180);near(g.y(.5f),360);near(g.x(.25f),45);near(g.y(.25f),180);
        PreviewGeometry m=new PreviewGeometry(480,640,360,720,true);
        near(m.x(.25f),315);near(m.y(.25f),180);near(m.x(.5f),180);
        PreviewGeometry landscape=new PreviewGeometry(1920,1080,360,640,false);
        near(landscape.x(.5f),180);near(landscape.y(.5f),320);
        PreviewGeometry tablet=new PreviewGeometry(720,1280,800,400,false);
        near(tablet.x(0),0);near(tablet.x(1),800);near(tablet.y(.5f),200);
        PreviewGeometry crop=new PreviewGeometry(600,800,50,100,300,600,360,720,false);
        near(crop.x(50f/600),0);near(crop.x(350f/600),360);near(crop.y(.125f),0);
        PreviewGeometry selfie=new PreviewGeometry(600,800,50,100,300,600,360,720,true);
        near(selfie.x(50f/600),360);near(selfie.x(350f/600),0);near(selfie.y(.875f),720);
        System.out.println("Preview geometry: center crop and mirrored cases passed");
    }
}
