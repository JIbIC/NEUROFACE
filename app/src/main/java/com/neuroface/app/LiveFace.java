package com.neuroface.app;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Unreal ARKit face stream v6. Channel indices follow EARFaceBlendShape. */
final class LiveFace {
    private static final String[] NAMES = (
        "eyeBlinkLeft eyeLookDownLeft eyeLookInLeft eyeLookOutLeft eyeLookUpLeft eyeSquintLeft eyeWideLeft "+
        "eyeBlinkRight eyeLookDownRight eyeLookInRight eyeLookOutRight eyeLookUpRight eyeSquintRight eyeWideRight "+
        "jawForward jawLeft jawRight jawOpen mouthClose mouthFunnel mouthPucker mouthLeft mouthRight "+
        "mouthSmileLeft mouthSmileRight mouthFrownLeft mouthFrownRight mouthDimpleLeft mouthDimpleRight "+
        "mouthStretchLeft mouthStretchRight mouthRollLower mouthRollUpper mouthShrugLower mouthShrugUpper "+
        "mouthPressLeft mouthPressRight mouthLowerDownLeft mouthLowerDownRight mouthUpperUpLeft mouthUpperUpRight "+
        "browDownLeft browDownRight browInnerUp browOuterUpLeft browOuterUpRight cheekPuff cheekSquintLeft "+
        "cheekSquintRight noseSneerLeft noseSneerRight tongueOut").split(" ");
    private static final Map<String,Integer> INDEX=new HashMap<>();
    static {for(int i=0;i<NAMES.length;i++)INDEX.put(NAMES[i],i);}
    private final float[] channels=new float[61];
    void set(String name,float score){
        Integer i=INDEX.get(name);
        if(i!=null&&Float.isFinite(score))channels[i]=Math.max(0,Math.min(1,score));
    }
    void pose(float[] m){
        // MediaPipe's column-major rotation, decomposed as Y-X-Z, angles in radians.
        if(m==null||m.length!=16)return;
        for(float v:m)if(!Float.isFinite(v))return;
        channels[52]=-(float)Math.atan2(m[8],m[10]);
        channels[53]=(float)Math.atan2(m[9],Math.hypot(m[8],m[10]));
        channels[54]=-(float)Math.atan2(m[1],m[5]);
    }
    byte[] encode(String id,long timeMs){
        // Approximate rotations from the two eyes' directional weights. No torsion estimate.
        channels[55]=.52f*(channels[3]-channels[2]);
        channels[56]=.40f*(channels[1]-channels[4]);
        channels[58]=.52f*(channels[9]-channels[10]);
        channels[59]=.40f*(channels[8]-channels[11]);
        byte[] device=id.getBytes(StandardCharsets.UTF_8);
        byte[] subject="NEUROFACE".getBytes(StandardCharsets.UTF_8);
        ByteBuffer b=ByteBuffer.allocate(26+device.length+subject.length+4*channels.length)
            .order(ByteOrder.BIG_ENDIAN);
        b.put((byte)6).putInt(device.length).put(device).putInt(subject.length).put(subject);
        long ticks=Math.floorMod(timeMs,86400000L)*60L;
        b.putInt((int)(ticks/1000)).putFloat((ticks%1000)/1000f).putInt(60).putInt(1);
        b.put((byte)channels.length);
        for(float value:channels)b.putFloat(value);
        return b.array();
    }
}
