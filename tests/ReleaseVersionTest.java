package com.neuroface.app;
public class ReleaseVersionTest {
    public static void main(String[] args){
        if(!ReleaseVersion.newer("v1.10.0","1.8.0")||!ReleaseVersion.newer("1.8.1","1.8.0")
           ||ReleaseVersion.newer("1.8.0","1.8.0")||ReleaseVersion.newer("1.7.9","1.8.0"))throw new AssertionError();
        for(String bad:new String[]{"1.9.0-beta","../1.8.0","1.8","v2.0.0/evil"}){
            try{ReleaseVersion.newer(bad,"1.8.0");throw new AssertionError();}
            catch(IllegalArgumentException expected){}
        }
    }
}
