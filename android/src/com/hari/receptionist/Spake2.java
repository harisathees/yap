package com.hari.receptionist;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.nio.*;
import java.security.*;
import java.util.Arrays;

/** SPAKE2 over edwards25519, the way BoringSSL (and so Android's pairing) does it: proves both sides know the code without sending it. */
class Spake2 {
    static final BigInteger P = BigInteger.ONE.shiftLeft(255).subtract(BigInteger.valueOf(19)), L = BigInteger.ONE.shiftLeft(252).add(new BigInteger("27742317777372353535851937790883648493"));
    static final BigInteger D = BigInteger.valueOf(-121665).multiply(BigInteger.valueOf(121666).modInverse(P)).mod(P), I = BigInteger.valueOf(2).modPow(P.subtract(BigInteger.ONE).shiftRight(2), P), TWO = BigInteger.valueOf(2);
    static final BigInteger[] ZERO = {BigInteger.ZERO, BigInteger.ONE, BigInteger.ONE, BigInteger.ZERO};
    static final BigInteger[] B = decode(hex("5866666666666666666666666666666666666666666666666666666666666666"));
    static final BigInteger[] M = decode(hex("5ada7e4bf6ddd9adb6626d32131c6b5c51a1e347a3478f53cfcf441b88eed12e")), N = decode(hex("10e3df0ae37d8e7a99b5fe74b44672103dbddcbd06af680d71329a11693bc778"));
    private final boolean client; private final byte[] myName, theirName, hash, message; private final BigInteger secret, pw;

    Spake2(boolean client, byte[] myName, byte[] theirName, byte[] password) throws GeneralSecurityException {
        this.client = client; this.myName = myName; this.theirName = theirName; hash = MessageDigest.getInstance("SHA-512").digest(password);
        BigInteger s = little(hash).mod(L); for (int i = 0; i < 3; i++) if (s.testBit(i)) s = s.add(L.shiftLeft(i)); pw = s;  // made a multiple of 8, as BoringSSL does
        byte[] r = new byte[64]; new SecureRandom().nextBytes(r); secret = little(r).mod(L).shiftLeft(3);
        message = encode(add(mul(secret, B), mul(pw, client ? M : N)));
    }
    byte[] message() { return message; }
    byte[] key(byte[] theirs) throws GeneralSecurityException {
        if (theirs.length != 32) throw new GeneralSecurityException("bad message");
        BigInteger[] mask = mul(pw, client ? N : M), q = add(decode(theirs), new BigInteger[]{P.subtract(mask[0]).mod(P), mask[1], mask[2], P.subtract(mask[3]).mod(P)}); byte[] shared = encode(mul(secret, q));
        MessageDigest d = MessageDigest.getInstance("SHA-512"); for (byte[] x : client ? new byte[][]{myName, theirName, message, theirs, shared, hash} : new byte[][]{theirName, myName, theirs, message, shared, hash}) { d.update(ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putLong(x.length).array()); d.update(x); }
        return d.digest();
    }
    static BigInteger little(byte[] b) { byte[] r = new byte[b.length]; for (int i = 0; i < r.length; i++) r[i] = b[b.length - 1 - i]; return new BigInteger(1, r); }
    static byte[] hex(String s) { byte[] b = new byte[s.length() / 2]; for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16); return b; }
    static BigInteger[] add(BigInteger[] p, BigInteger[] q) {  // extended coordinates
        BigInteger a = p[1].subtract(p[0]).multiply(q[1].subtract(q[0])).mod(P), b = p[1].add(p[0]).multiply(q[1].add(q[0])).mod(P), c = p[3].multiply(q[3]).mod(P).multiply(TWO).multiply(D).mod(P), d = p[2].multiply(q[2]).multiply(TWO).mod(P);
        BigInteger e = b.subtract(a), f = d.subtract(c), g = d.add(c), h = b.add(a); return new BigInteger[]{e.multiply(f).mod(P), g.multiply(h).mod(P), f.multiply(g).mod(P), e.multiply(h).mod(P)};
    }
    static BigInteger[] mul(BigInteger k, BigInteger[] p) { BigInteger[] r = ZERO; for (int i = k.bitLength() - 1; i >= 0; i--) { r = add(r, r); if (k.testBit(i)) r = add(r, p); } return r; }
    static byte[] encode(BigInteger[] p) {
        BigInteger z = p[2].modInverse(P), x = p[0].multiply(z).mod(P), y = p[1].multiply(z).mod(P); byte[] b = y.toByteArray(), o = new byte[32]; for (int i = 0; i < 32 && i < b.length; i++) o[i] = b[b.length - 1 - i]; if (x.testBit(0)) o[31] |= (byte) 0x80; return o;
    }
    static BigInteger[] decode(byte[] s) {
        BigInteger y = little(s).clearBit(255), y2 = y.multiply(y).mod(P), x2 = y2.subtract(BigInteger.ONE).multiply(D.multiply(y2).add(BigInteger.ONE).modInverse(P)).mod(P), x = x2.modPow(P.add(BigInteger.valueOf(3)).shiftRight(3), P);
        if (!x.multiply(x).mod(P).equals(x2)) x = x.multiply(I).mod(P); if (!x.multiply(x).mod(P).equals(x2)) throw new IllegalArgumentException("not a point");
        if (x.testBit(0) != ((s[31] & 0x80) != 0)) x = P.subtract(x).mod(P); return new BigInteger[]{x, y, BigInteger.ONE, x.multiply(y).mod(P)};
    }
}
