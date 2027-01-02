package com.neuroface.app;

final class ReleaseVersion {
    private static int[] parts(String value){
        if(!value.matches("v?[0-9]{1,9}([.][0-9]{1,9}){2}"))throw new IllegalArgumentException("Invalid release");
        String[] n=value.replaceFirst("^v","").split("[.]");
        return new int[]{Integer.parseInt(n[0]),Integer.parseInt(n[1]),Integer.parseInt(n[2])};
    }
    static boolean trusted(String url,String tag,String name){
        String path="/releases/download/"+tag+"/"+name;
        return url.equals("https://github.com/JIbIC/NEUROFACE"+path)
            ||url.equals("https://github.com/JIbIC/inZOI-Face-Studio"+path);
    }
    static boolean newer(String tag,String installed){
        int[] next=parts(tag),current=parts(installed);
        for(int i=0;i<3;i++)if(next[i]!=current[i])return next[i]>current[i];
        return false;
    }
}
