package com.neuroface.app;
import java.net.UnknownHostException;
import org.junit.Test;
import static org.junit.Assert.*;
public class BridgeAddressTest {
    @Test public void acceptsOnlyPrivateIpv4() throws Exception {
        for(String ip:new String[]{"192.168.0.36","172.16.0.1","172.31.255.2","10.3.2.1"})
            assertEquals(ip,BridgeAddress.local(" "+ip+" ").getHostAddress());
        for(String ip:new String[]{"","localhost","172.32.0.1","0.0.0.0","127.0.0.1","169.254.5.1","192.168.0.256","10.1","192.168.2.2:38471","8.8.8.8"})
            assertThrows(UnknownHostException.class,()->BridgeAddress.local(ip));
    }
}
