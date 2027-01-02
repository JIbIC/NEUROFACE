package com.neuroface.app;

/** Center crop used by both the bitmap and the corresponding normalized landmarks. */
final class PreviewGeometry {
    final float left, top, width, height; final boolean mirrored;
    PreviewGeometry(int imageWidth,int imageHeight,int viewWidth,int viewHeight,boolean mirrored){
        float scale=Math.max((float)viewWidth/imageWidth,(float)viewHeight/imageHeight);
        width=imageWidth*scale;height=imageHeight*scale;
        left=(viewWidth-width)/2f;top=(viewHeight-height)/2f;this.mirrored=mirrored;
    }
    float x(float normalized){return left+(mirrored?1-normalized:normalized)*width;}
    float y(float normalized){return top+normalized*height;}
}
