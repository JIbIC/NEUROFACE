package com.neuroface.app;
import java.nio.ByteBuffer;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.qrcode.QRCodeWriter;
import org.junit.Test;
import static org.junit.Assert.*;

public class BridgeQrTest {
    @Test public void decodesPaddedFramesInAllOrientations() throws Exception {
        String code="ZOI2|192.168.0.36|"+"AB".repeat(32)+"|"+"23".repeat(32);
        var decoder=new BridgeQr();
        for(String payload:new String[]{code,"unrelated"}){
            var qr=new QRCodeWriter().encode(payload,BarcodeFormat.QR_CODE,244,244);
            for(int rotation=0;rotation<4;rotation++){
                var frame=ByteBuffer.allocate(672*480+5);
                frame.position(5);
                for(int y=0;y<480;y++)for(int x=0;x<640;x++){
                    int u=x-198,v=y-118;
                    for(int i=0;i<rotation;i++){int tmp=u;u=243-v;v=tmp;}
                    boolean black=u>=0&&v>=0&&u<244&&v<244&&qr.get(u,v);
                    frame.put(5+y*672+x,(byte)(black?12:235));
                }
                assertEquals(payload.equals(code)?code:null,decoder.read(frame,640,480,672));
            }
        }
        assertNull(decoder.read(ByteBuffer.allocate(20),640,480,672));
    }
}
