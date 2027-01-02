package com.neuroface.app;
public class ReleaseVersionTest {
    public static void main(String[] args)throws Exception{
        for(String repo:new String[]{"NEUROFACE","inZOI-Face-Studio","untrusted"}){
            String url="https://github.com/JIbIC/"+repo+"/releases/download/1.9.2/app-release.apk";
            if(ReleaseVersion.trusted(url,"1.9.2","app-release.apk")==repo.equals("untrusted"))throw new AssertionError();
            if(ReleaseVersion.trusted(url,"1.9.3","app-release.apk"))throw new AssertionError();
        }
        String digest="sha256:ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
        for(String text:new String[]{"abc","ab","abcd","abd"}){
            java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
            try{
                UpdateFile.copy(new java.io.ByteArrayInputStream(text.getBytes("UTF-8")),out,3,digest);
                if(!text.equals("abc")||!out.toString("UTF-8").equals(text))throw new AssertionError();
            }catch(java.io.IOException e){if(text.equals("abc"))throw e;}
        }
        if(!ReleaseVersion.newer("v1.10.0","1.8.0")||!ReleaseVersion.newer("1.8.1","1.8.0")
           ||ReleaseVersion.newer("1.8.0","1.8.0")||ReleaseVersion.newer("1.7.9","1.8.0"))throw new AssertionError();
        for(String bad:new String[]{"1.9.0-beta","../1.8.0","1.8","v2.0.0/evil"}){
            try{ReleaseVersion.newer(bad,"1.8.0");throw new AssertionError();}
            catch(IllegalArgumentException expected){}
        }
    }
}
