package com.neuroface.app;

import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

public class LiveFaceTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static String read(DataInputStream d)throws IOException{
        int len=d.readInt();check(len>0&&len<128);
        return new String(d.readNBytes(len),StandardCharsets.UTF_8);
    }
    public static void main(String[] args)throws Exception{
        String id="$12345678-1234-1234-1234-123456789abc";
        InetAddress local=InetAddress.getByName("127.0.0.1");
        try(DatagramSocket receiver=new DatagramSocket(0,local);
            FaceSender sender=new FaceSender(local.getHostAddress(),receiver.getLocalPort())){
            receiver.setSoTimeout(2000);
            int port=0;
            for(int i=0;i<9;i++){
                LiveFace f=new LiveFace();
                float[] expected=new float[61];
                if(i==1){
                    f.set("_neutral",1);f.set("jawOpen",.7f);f.set("eyeBlinkRight",2);
                    f.set("eyeLookOutLeft",.5f);f.set("eyeLookUpRight",.8f);
                    f.set("noseSneerRight",.6f);f.set("mouthSmileLeft",Float.NaN);
                    f.pose(new float[]{0,0,-1,0, 0,1,0,0, 1,0,0,0, 0,0,0,1});
                    expected[17]=.7f;expected[7]=1;expected[3]=.5f;expected[11]=.8f;
                    expected[50]=.6f;expected[52]=-(float)Math.PI/2;expected[55]=.26f;expected[59]=-.32f;
                }
                if(i>=3&&i<5){
                    float sin=i==3?.5f:-.5f,cos=(float)Math.sqrt(.75);
                    f.pose(new float[]{1,0,0,0, 0,cos,sin,0, 0,-sin,cos,0, 0,0,0,1});
                    expected[53]=i==3?-(float)Math.PI/6:(float)Math.PI/6;
                }
                if(i>=5&&i<7){
                    float sin=i==5?.5f:-.5f,cos=(float)Math.sqrt(.75);
                    f.pose(new float[]{cos,0,-sin,0, 0,1,0,0, sin,0,cos,0, 0,0,0,1});
                    expected[52]=i==5?-(float)Math.PI/6:(float)Math.PI/6;
                }
                if(i>=7){
                    float sin=i==7?.5f:-.5f,cos=(float)Math.sqrt(.75);
                    f.pose(new float[]{cos,sin,0,0, -sin,cos,0,0, 0,0,1,0, 0,0,0,1});
                    expected[54]=i==7?-(float)Math.PI/6:(float)Math.PI/6;
                }
                sender.send(f.encode(id,1000+i*25));
                DatagramPacket packet=new DatagramPacket(new byte[512],512);
                receiver.receive(packet);
                if(i==0)port=packet.getPort();
                check(packet.getPort()==port&&packet.getLength()==316);
                DataInputStream d=new DataInputStream(new ByteArrayInputStream(packet.getData(),0,packet.getLength()));
                check(d.readUnsignedByte()==6&&read(d).equals(id)&&read(d).equals("NEUROFACE"));
                check(d.readInt()==60+i*3/2&&d.readFloat()==(i%2==1?.5f:0f));
                check(d.readInt()==60&&d.readInt()==1&&d.readUnsignedByte()==61);
                for(float value:expected)check(Math.abs(d.readFloat()-value)<.00001);
                check(d.available()==0);
            }
            sender.close();
            try{sender.send(new byte[1]);throw new AssertionError();}catch(SocketException expected){}
        }
        System.out.println("UDP loopback OK: 9 x 316 bytes, v6, 61 channels, pose, gaze, neutral reset and stop");
    }
}
