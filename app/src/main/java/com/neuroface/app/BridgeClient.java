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
    static class Rejected extends IOException {}
    static class Unconfirmed extends IOException {}
    static String transfer(String qr,double[] profile,String report,String fallback,double[] front) throws Exception {
        String[] parts=qr.split("\\|",-1);
        if(parts.length!=4||!"ZOI2".equals(parts[0])||!parts[1].matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")
            ||!parts[2].matches("[A-F0-9]{64}")||!parts[3].matches("[A-F0-9]{64}"))throw new IOException();
        JSONObject body=new JSONObject().put("token",parts[3]).put("op",profile==null?"pair":"profile");
        if(profile!=null)body.put("values",new JSONArray(profile)).put("report",report);
        if(front!=null)body.put("frontXY",new JSONArray(front));
        byte[] bytes=body.toString().getBytes(StandardCharsets.UTF_8);
        Exception failure=null;
        var seen=new java.util.HashSet<InetAddress>();
        for(int attempt=0;attempt<3;attempt++){
            InetAddress ip;
            try{
                ip=attempt==2?discover(parts[2]):BridgeAddress.local(attempt==0?parts[1]:fallback);
            }catch(IOException e){if(failure==null)failure=e;continue;}
            if(!seen.add(ip)||!ip.isSiteLocalAddress())continue;
            try{
                send(ip,parts[2],bytes);
                parts[1]=ip.getHostAddress();
                return String.join("|",parts);
            }catch(Rejected|Unconfirmed e){throw e;}
            catch(IOException e){
                if(failure==null||failure instanceof UnknownHostException||e instanceof SSLException)failure=e;
            }
        }
        throw failure!=null?failure:new ConnectException();
    }
    static InetAddress discover(String pin) throws IOException {
        try(DatagramSocket socket=new DatagramSocket()){
            socket.setBroadcast(true);
            byte[] data=("ZOI2?"+pin).getBytes(StandardCharsets.US_ASCII);
            var targets=new java.util.LinkedHashSet<InetAddress>();
            targets.add(InetAddress.getByName("255.255.255.255"));
            var adapters=NetworkInterface.getNetworkInterfaces();
            while(adapters!=null&&adapters.hasMoreElements()){
                NetworkInterface net=adapters.nextElement();
                if(!net.isUp()||net.isLoopback())continue;
                for(InterfaceAddress addr:net.getInterfaceAddresses())
                    if(addr.getAddress().isSiteLocalAddress()&&addr.getBroadcast()!=null)targets.add(addr.getBroadcast());
            }
            for(InetAddress target:targets){
                try{socket.send(new DatagramPacket(data,data.length,target,PORT));}catch(IOException ignored){}
            }
            long end=android.os.SystemClock.elapsedRealtime()+1800;
            while(true){
                long left=end-android.os.SystemClock.elapsedRealtime();
                if(left<=0)throw new SocketTimeoutException();
                socket.setSoTimeout((int)left);
                DatagramPacket p=new DatagramPacket(new byte[128],128);
                socket.receive(p);
                if(p.getAddress().isSiteLocalAddress()&&p.getPort()==PORT&&("ZOI2!"+pin).equals(new String(p.getData(),0,p.getLength(),StandardCharsets.US_ASCII)))return p.getAddress();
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
        boolean submitted=false,accepted=false;
        try(Socket raw=new Socket()){
            raw.connect(new InetSocketAddress(ip,PORT),3000);
            raw.setSoTimeout(5500);
            try(SSLSocket tls=(SSLSocket)context.getSocketFactory().createSocket(raw,ip.getHostAddress(),PORT,true)){
                tls.setSoTimeout(5500);
                tls.startHandshake();
                DataOutputStream out=new DataOutputStream(tls.getOutputStream());
                submitted=true;
                out.writeInt(bytes.length);out.write(bytes);out.flush();
                int reply=tls.getInputStream().read();
                if(reply==2)throw new Rejected();
                if(reply!=1)throw new Unconfirmed();
                accepted=true;
            }
        }catch(Rejected e){throw e;}
        catch(IOException e){
            if(accepted)return;
            if(submitted)throw new Unconfirmed();
            throw e;
        }
    }
}
