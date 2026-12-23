package com.hari.receptionist;
import java.io.File; import java.nio.file.*; import java.security.*; import java.security.spec.PKCS8EncodedKeySpec; import java.util.Base64; import javax.crypto.Cipher;
/** Runs on the laptop: AdbKeyTest KEY KEY.pub   (a throwaway pair from "adb keygen") */
public class AdbKeyTest {
    public static void main(String[] a) throws Exception {
        String pem = new String(Files.readAllBytes(Paths.get(a[0]))).replaceAll("-----[^-]+-----|\\s", "");
        AdbKey k = new AdbKey(KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(pem)))); int bad = 0;
        boolean x = k.adbPublic().equals(new String(Files.readAllBytes(Paths.get(a[1]))).trim().split(" ")[0]); System.out.println((x ? "PASS" : "FAIL") + " public key matches Google's adb"); if (!x) bad++;
        k.certificate().verify(k.pub); k.certificate().checkValidity(); System.out.println("PASS certificate is valid");
        byte[] token = new byte[20]; new SecureRandom().nextBytes(token); Cipher c = Cipher.getInstance("RSA/ECB/PKCS1Padding"); c.init(Cipher.DECRYPT_MODE, k.pub); byte[] d = c.doFinal(k.signToken(token));
        x = d.length == 35 && java.util.Arrays.equals(java.util.Arrays.copyOfRange(d, 15, 35), token); System.out.println((x ? "PASS" : "FAIL") + " login signature"); if (!x) bad++;
        File f = File.createTempFile("adbkey", ".key"); f.delete(); x = AdbKey.load(f).adbPublic().equals(AdbKey.load(f).adbPublic()); f.delete(); System.out.println((x ? "PASS" : "FAIL") + " new key is kept"); if (!x) bad++;
        System.exit(bad);
    }
}
