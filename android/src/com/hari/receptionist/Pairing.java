package com.hari.receptionist;

import java.io.*;
import java.net.*;
import java.nio.*;
import java.security.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;
import javax.net.ssl.*;
import org.conscrypt.Conscrypt;

/** Pairs this app with the phone's own Wireless debugging, using the 6-digit code Android shows. */
class Pairing {
    static class WrongCode extends IOException { WrongCode() { super("wrong code"); } }
    static void pair(int port, String code, AdbKey key) throws IOException, GeneralSecurityException {
        try (Socket raw = new Socket()) {
            raw.connect(new InetSocketAddress(InetAddress.getByAddress(new byte[]{127, 0, 0, 1}), port), 3000); raw.setSoTimeout(10000);
            SSLSocket s = Adb.wrap(raw, key, Conscrypt.newProvider()); DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream())); OutputStream out = s.getOutputStream();
            byte[] tie = Conscrypt.exportKeyingMaterial(s, "adb-label\0", null, 64), c = code.getBytes("US-ASCII"), pw = Arrays.copyOf(c, c.length + tie.length); System.arraycopy(tie, 0, pw, c.length, tie.length);
            Spake2 k = new Spake2(true, "adb pair client\0".getBytes(), "adb pair server\0".getBytes(), pw); send(out, 0, k.message()); byte[] aes = aesKey(k.key(read(in, 0)));
            byte[] info = new byte[8192], mine = (key.adbPublic() + " Yap\0").getBytes(); System.arraycopy(mine, 0, info, 1, mine.length);
            try { send(out, 1, gcm(Cipher.ENCRYPT_MODE, aes, info)); gcm(Cipher.DECRYPT_MODE, aes, read(in, 1)); }
            catch (EOFException | SocketException | SSLException | AEADBadTagException e) { throw new WrongCode(); }  // Android just hangs up on a wrong code
        }
    }
    static byte[] aesKey(byte[] secret) throws GeneralSecurityException {  // HKDF-SHA256
        Mac m = Mac.getInstance("HmacSHA256"); m.init(new SecretKeySpec(new byte[32], "HmacSHA256")); byte[] prk = m.doFinal(secret); m.init(new SecretKeySpec(prk, "HmacSHA256")); m.update("adb pairing_auth aes-128-gcm key".getBytes()); return Arrays.copyOf(m.doFinal(new byte[]{1}), 16);
    }
    private static byte[] gcm(int mode, byte[] k, byte[] d) throws GeneralSecurityException { Cipher c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(mode, new SecretKeySpec(k, "AES"), new GCMParameterSpec(128, new byte[12])); return c.doFinal(d); }  // one message each way, so counter 0
    private static void send(OutputStream o, int type, byte[] d) throws IOException { o.write(ByteBuffer.allocate(6 + d.length).put((byte) 1).put((byte) type).putInt(d.length).put(d).array()); o.flush(); }
    private static byte[] read(DataInputStream in, int type) throws IOException { int v = in.readByte(), t = in.readByte(), n = in.readInt(); if (v != 1 || t != type || n <= 0 || n > 16384) throw new IOException("unexpected pairing answer"); byte[] b = new byte[n]; in.readFully(b); return b; }
}
