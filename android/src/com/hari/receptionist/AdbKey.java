package com.hari.receptionist;

import java.io.*;
import java.math.BigInteger;
import java.nio.*;
import java.nio.file.Files;
import java.security.*;
import java.security.cert.*;
import java.security.interfaces.*;
import java.security.spec.*;
import java.util.Base64;

/** This app's own identity for the phone's developer connection. The private key never leaves the app's private storage. */
class AdbKey {
    final RSAPrivateCrtKey priv; final RSAPublicKey pub;
    AdbKey(PrivateKey k) throws GeneralSecurityException {
        priv = (RSAPrivateCrtKey) k; pub = (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(new RSAPublicKeySpec(priv.getModulus(), priv.getPublicExponent()));
    }
    static synchronized AdbKey load(File f) throws GeneralSecurityException, IOException {
        if (!f.exists()) {
            KeyPairGenerator g = KeyPairGenerator.getInstance("RSA"); g.initialize(new RSAKeyGenParameterSpec(2048, RSAKeyGenParameterSpec.F4));
            File t = new File(f.getPath() + ".tmp"); Files.write(t.toPath(), g.generateKeyPair().getPrivate().getEncoded()); if (!t.renameTo(f)) throw new IOException("key not saved");
        }
        return new AdbKey(KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(Files.readAllBytes(f.toPath()))));
    }
    byte[] sign(String algorithm, byte[]... data) throws GeneralSecurityException { Signature s = Signature.getInstance(algorithm); s.initSign(priv); for (byte[] d : data) s.update(d); return s.sign(); }

    /** adb's AUTH token is already a SHA-1 value, so it is signed without hashing again. */
    byte[] signToken(byte[] token) throws GeneralSecurityException {
        return sign("NONEwithRSA", new byte[]{0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e, 0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14}, token);
    }
    /** The public key in adb's own format. */
    String adbPublic() {
        BigInteger n = pub.getModulus(), r32 = BigInteger.ONE.shiftLeft(32);
        ByteBuffer b = ByteBuffer.allocate(524).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(64).putInt(r32.subtract(n.modInverse(r32)).intValue()).put(little(n)).put(little(BigInteger.ONE.shiftLeft(4096).mod(n))).putInt(pub.getPublicExponent().intValue());
        return Base64.getEncoder().encodeToString(b.array());
    }
    private static byte[] little(BigInteger v) { byte[] a = v.toByteArray(), o = new byte[256]; for (int i = 0; i < 256 && i < a.length; i++) o[i] = a[a.length - 1 - i]; return o; }

    private static byte[] der(int tag, byte[]... parts) {
        ByteArrayOutputStream c = new ByteArrayOutputStream(), o = new ByteArrayOutputStream(); for (byte[] p : parts) c.write(p, 0, p.length);
        int n = c.size(); o.write(tag); if (n < 128) o.write(n); else if (n < 256) { o.write(0x81); o.write(n); } else { o.write(0x82); o.write(n >> 8); o.write(n); }
        o.write(c.toByteArray(), 0, n); return o.toByteArray();
    }
    /** A self-signed certificate around the key, which the encrypted connection needs. */
    X509Certificate certificate() throws GeneralSecurityException {
        byte[] alg = der(0x30, new byte[]{6, 9, 0x2a, (byte) 0x86, 0x48, (byte) 0x86, (byte) 0xf7, 0x0d, 1, 1, 11, 5, 0});
        byte[] name = der(0x30, der(0x31, der(0x30, new byte[]{6, 3, 0x55, 4, 3}, der(0x0c, "receptionist".getBytes()))));
        byte[] dates = der(0x30, der(0x17, "200101000000Z".getBytes()), der(0x17, "490101000000Z".getBytes()));
        byte[] tbs = der(0x30, der(0xa0, der(2, new byte[]{2})), der(2, new byte[]{1}), alg, name, dates, name, pub.getEncoded());
        byte[] cert = der(0x30, tbs, alg, der(3, new byte[]{0}, sign("SHA256withRSA", tbs)));
        return (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(cert));
    }
}
