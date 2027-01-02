package com.neuroface.app;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.ReaderException;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import java.nio.ByteBuffer;
import java.util.regex.Pattern;

final class BridgeQr {
    private static final Pattern CODE=Pattern.compile("ZOI2\\|[0-9]{1,3}(?:\\.[0-9]{1,3}){3}\\|[0-9A-F]{64}\\|[0-9A-F]{64}");
    private final QRCodeReader reader=new QRCodeReader();
    private byte[] pixels=new byte[0];

    // YUV_420_888 has one byte per luminance sample, with optional row padding.
    String read(ByteBuffer plane,int width,int height,int stride){
        if(width<=0||height<=0||stride<width||plane.remaining()<(long)(height-1)*stride+width)return null;
        if(pixels.length!=width*height)pixels=new byte[width*height];
        ByteBuffer data=plane.duplicate();
        int start=data.position();
        for(int y=0;y<height;y++){
            data.position(start+y*stride);
            data.get(pixels,y*width,width);
        }
        var image=new PlanarYUVLuminanceSource(pixels,width,height,0,0,width,height,false);
        try{
            String value=reader.decode(new BinaryBitmap(new HybridBinarizer(image))).getText();
            return CODE.matcher(value).matches()?value:null;
        }catch(ReaderException ignored){return null;}
        finally{reader.reset();}
    }
}
