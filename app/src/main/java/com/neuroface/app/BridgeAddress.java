package com.neuroface.app;
import java.net.*;
final class BridgeAddress {
    static InetAddress local(String value) throws UnknownHostException {
        String[] parts=value.trim().split("\\.",-1);
        byte[] raw=new byte[4];
        if(parts.length!=4)throw new UnknownHostException();
        for(int i=0;i<4;i++){
            if(!parts[i].matches("[0-9]{1,3}"))throw new UnknownHostException();
            int n=Integer.parseInt(parts[i]);
            if(n>255)throw new UnknownHostException();
            raw[i]=(byte)n;
        }
        InetAddress ip=InetAddress.getByAddress(raw);
        if(!ip.isSiteLocalAddress())throw new UnknownHostException();
        return ip;
    }
}
