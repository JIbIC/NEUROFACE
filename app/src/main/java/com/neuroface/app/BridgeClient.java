package com.neuroface.app;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.cert.*;
import javax.net.ssl.*;
import org.json.*;

final class BridgeClient {
    static final int PORT=38471;
    static String transfer(String qr,double[] profile,String report) throws Exception {
        String[] parts=qr.split("\\|",-1);
        if(parts.length!=4||!"ZOI2".equals(parts[0])||!parts[1].matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")
            ||!parts[2].matches("[A-F0-9]{64}")||!parts[3].matches("[A-F0-9]{64}"))throw new IOException();
        JSONObject body=new JSONObject().put("token",parts[3]).put("op",profile==null?"pair":"profile");
        if(profile!=null)body.put("values",new JSONArray(profile)).put("report",report);
        byte[] bytes=body.toString().getBytes(StandardCharsets.UTF_8);
        InetAddress ip=InetAddress.getByName(parts[1]);
        try{send(ip,parts[2],bytes);}
        catch(IOException ex){
            ip=discover(parts[2]);
            send(ip,parts[2],bytes);
        }
        parts[1]=ip.getHostAddress();
        return String.join("|",parts);
    }
    static InetAddress discover(String pin) throws IOException {
        try(DatagramSocket socket=new DatagramSocket()){
            socket.setBroadcast(true);
            byte[] data=("ZOI2?"+pin).getBytes(StandardCharsets.US_ASCII);
            socket.send(new DatagramPacket(data,data.length,InetAddress.getByName("255.255.255.255"),PORT));
            long end=android.os.SystemClock.elapsedRealtime()+1800;
            while(true){
                long left=end-android.os.SystemClock.elapsedRealtime();
                if(left<=0)throw new SocketTimeoutException();
                socket.setSoTimeout((int)left);
                DatagramPacket p=new DatagramPacket(new byte[128],128);
                socket.receive(p);
                if(p.getPort()==PORT&&("ZOI2!"+pin).equals(new String(p.getData(),0,p.getLength(),StandardCharsets.US_ASCII)))return p.getAddress();
            }
        }
    }
    static void send(InetAddress ip,String pin,byte[] bytes) throws Exception {
        if(!(ip instanceof Inet4Address)||!ip.isSiteLocalAddress())throw new IOException();
        SSLContext context=SSLContext.getInstance("TLS");
        context.init(null,new TrustManager[]{new X509TrustManager(){
            public X509Certificate[] getAcceptedIssuers(){return new X509Certificate[0];}
            public void checkClientTrusted(X509Certificate[] chain,String type)throws CertificateException{throw new CertificateException();}
            public void checkServerTrusted(X509Certificate[] chain,String type)throws CertificateException{
                if(chain==null||chain.length==0)throw new CertificateException();
                chain[0].checkValidity();
                try{
                    byte[] digest=MessageDigest.getInstance("SHA-256").digest(chain[0].getEncoded());
                    for(int i=0;i<digest.length;i++) if((digest[i]&255)!=Integer.parseInt(pin.substring(i*2,i*2+2),16))throw new CertificateException();
                }catch(NoSuchAlgorithmException e){throw new CertificateException(e);}
            }
        }},null);
        try(Socket raw=new Socket()){
            raw.connect(new InetSocketAddress(ip,PORT),1800);
            raw.setSoTimeout(4000);
            try(SSLSocket tls=(SSLSocket)context.getSocketFactory().createSocket(raw,ip.getHostAddress(),PORT,true)){
                tls.setSoTimeout(4000);tls.startHandshake();
                DataOutputStream out=new DataOutputStream(tls.getOutputStream());
                out.writeInt(bytes.length);out.write(bytes);out.flush();
                if(tls.getInputStream().read()!=1)throw new IOException();
            }
        }
    }
}
