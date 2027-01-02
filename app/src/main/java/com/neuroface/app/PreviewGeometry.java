package com.neuroface.app;

/** CameraX rotates analysis pixels upright. The shared viewport defines the visible crop. */
final class PreviewGeometry {
    final float left,top,width,height;
    final boolean mirrored;
    PreviewGeometry(int imageWidth,int imageHeight,int viewWidth,int viewHeight,boolean front){
        this(imageWidth,imageHeight,0,0,imageWidth,imageHeight,viewWidth,viewHeight,front);
    }
    PreviewGeometry(int iw,int ih,int cropLeft,int cropTop,int cw,int ch,int vw,int vh,boolean front){
        float scale=Math.max((float)vw/cw,(float)vh/ch);
        width=iw*scale;height=ih*scale;
        left=(vw-cw*scale)/2f-(front?iw-cropLeft-cw:cropLeft)*scale;
        top=(vh-ch*scale)/2f-cropTop*scale;
        mirrored=front;
    }
    float x(float normalized){return left+(mirrored?1-normalized:normalized)*width;}
    float y(float normalized){return top+normalized*height;}
}
