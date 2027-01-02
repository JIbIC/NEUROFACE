package com.neuroface.app;

import java.io.*;
import java.security.*;
import java.util.Locale;

final class UpdateFile {
    static final long LIMIT=200L*1024*1024;
    static String hex(byte[] data){
        StringBuilder s=new StringBuilder();
        for(byte b:data)s.append(String.format(Locale.ROOT,"%02x",b&255));
        return s.toString();
    }
    static void copy(InputStream in,OutputStream out,long size,String digest)throws Exception{
        if(size<=0||size>LIMIT||!digest.matches("sha256:[a-f0-9]{64}"))throw new IOException();
        MessageDigest sha=MessageDigest.getInstance("SHA-256");
        byte[] buffer=new byte[65536];long total=0;
        for(int n;(n=in.read(buffer))!=-1;){
            total+=n;
            if(total>size||Thread.currentThread().isInterrupted())throw new IOException();
            sha.update(buffer,0,n);out.write(buffer,0,n);
        }
        if(total!=size||!digest.equals("sha256:"+hex(sha.digest())))throw new IOException();
    }
}
