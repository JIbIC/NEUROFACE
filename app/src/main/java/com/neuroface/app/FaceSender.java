package com.neuroface.app;

import java.io.IOException;
import java.net.*;

/** One socket per scan, with address resolution on the network worker only. */
final class FaceSender implements AutoCloseable {
    private final String host;
    private final int port;
    private DatagramSocket socket;
    private InetAddress address;
    private boolean closed;
    FaceSender(String host,int port){this.host=host;this.port=port;}
    void send(byte[] data)throws IOException {
        if(address==null)address=InetAddress.getByName(host);
        DatagramSocket current;
        synchronized(this){
            if(closed)throw new SocketException("Stopped");
            if(socket==null)socket=new DatagramSocket();
            current=socket;
        }
        current.send(new DatagramPacket(data,data.length,address,port));
    }
    @Override public synchronized void close(){
        closed=true;
        if(socket!=null)socket.close();
    }
}
