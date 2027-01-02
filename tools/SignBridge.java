import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
class SignBridge {
    public static void main(String[] args) throws Exception {
        KeyStore store=KeyStore.getInstance(new java.io.File(args[0]),System.getenv("STORE_PASSWORD").toCharArray());
        String alias=System.getenv("KEY_ALIAS");
        var cert=store.getCertificate(alias);
        var sha=MessageDigest.getInstance("SHA-256");
        if(!HexFormat.of().formatHex(sha.digest(cert.getEncoded())).equals("a455c2a9421a643b137974a3151e4be81f56d802df713f838b34bdefef5be28c"))throw new SecurityException("Unexpected certificate");
        String hash=HexFormat.of().formatHex(sha.digest(Files.readAllBytes(Path.of(args[1]))));
        byte[] data=("FaceStudioBridge:"+args[2]+":"+hash).getBytes(StandardCharsets.UTF_8);
        var signer=Signature.getInstance("SHA256withRSA");
        signer.initSign((PrivateKey)store.getKey(alias,System.getenv("KEY_PASSWORD").toCharArray()));
        signer.update(data);
        byte[] sig=signer.sign();
        signer.initVerify(cert); signer.update(data);
        if(!signer.verify(sig))throw new SecurityException();
        var b=Base64.getEncoder();
        Files.writeString(Path.of(args[1]+".sig"),b.encodeToString(cert.getEncoded())+"\n"+b.encodeToString(sig)+"\n");
    }
}
