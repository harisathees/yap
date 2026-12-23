package com.hari.receptionist;

import java.io.*;
import java.net.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.cert.X509Certificate;
import javax.net.ssl.*;

/** A small adb client. It only ever connects to this phone itself (127.0.0.1). */
class Adb implements Closeable {
    static final int CNXN = 0x4e584e43, AUTH = 0x48545541, STLS = 0x534c5453, OPEN = 0x4e45504f, OKAY = 0x59414b4f, WRTE = 0x45545257, CLSE = 0x45534c43;
    private Socket s; private DataInputStream in; private OutputStream out; private int cmd, arg0, arg1, next = 1; private byte[] data;

    /** waitMs is how long to wait for the person to tap Allow. */
    Adb(int port, AdbKey key, int waitMs) throws IOException, GeneralSecurityException {
        s = new Socket(); boolean ok = false;
        try {
            s.connect(new InetSocketAddress(InetAddress.getByAddress(new byte[]{127, 0, 0, 1}), port), 3000); s.setSoTimeout(8000); streams();
            send(CNXN, 0x01000000, 65536, "host::\0".getBytes()); boolean signed = false; read();
            while (cmd != CNXN) {
                if (cmd == STLS) { send(STLS, 0x01000000, 0, new byte[0]); encrypt(key); }
                else if (cmd == AUTH && arg0 == 1 && !signed) { signed = true; send(AUTH, 2, 0, key.signToken(data)); }
                else if (cmd == AUTH && arg0 == 1) { s.setSoTimeout(waitMs); send(AUTH, 3, 0, (key.adbPublic() + " Yap\0").getBytes()); }
                else throw new IOException("unexpected answer");
                read();
            }
            s.setSoTimeout(15000); ok = true;
        } finally { if (!ok) close(); }
    }
    private void streams() throws IOException { in = new DataInputStream(new BufferedInputStream(s.getInputStream())); out = s.getOutputStream(); }

    private void encrypt(AdbKey key) throws IOException, GeneralSecurityException { s = wrap(s, key, null); streams(); }
    static SSLSocket wrap(Socket s, AdbKey key, Provider provider) throws IOException, GeneralSecurityException {
        final X509Certificate cert = key.certificate();
        X509ExtendedKeyManager mine = new X509ExtendedKeyManager() {
            public String[] getClientAliases(String t, Principal[] i) { return new String[]{"k"}; } public String chooseClientAlias(String[] t, Principal[] i, Socket s) { return "k"; }
            public String chooseEngineClientAlias(String[] t, Principal[] i, SSLEngine e) { return "k"; }
            public String[] getServerAliases(String t, Principal[] i) { return null; } public String chooseServerAlias(String t, Principal[] i, Socket s) { return null; }
            public X509Certificate[] getCertificateChain(String a) { return new X509Certificate[]{cert}; } public PrivateKey getPrivateKey(String a) { return key.priv; }
        };
        // adb has no server certificates to check. The connection stays inside the phone and carries no secrets (see CallAudio).
        X509ExtendedTrustManager any = new X509ExtendedTrustManager() {
            public void checkClientTrusted(X509Certificate[] c, String a) { } public void checkServerTrusted(X509Certificate[] c, String a) { }
            public void checkClientTrusted(X509Certificate[] c, String a, Socket s) { } public void checkServerTrusted(X509Certificate[] c, String a, Socket s) { }
            public void checkClientTrusted(X509Certificate[] c, String a, SSLEngine e) { } public void checkServerTrusted(X509Certificate[] c, String a, SSLEngine e) { }
            public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
        };
        SSLContext c = provider == null ? SSLContext.getInstance("TLSv1.3") : SSLContext.getInstance("TLSv1.3", provider); c.init(new KeyManager[]{mine}, new TrustManager[]{any}, new SecureRandom());
        SSLSocket t = (SSLSocket) c.getSocketFactory().createSocket(s, "127.0.0.1", s.getPort(), true); t.setEnabledProtocols(new String[]{"TLSv1.3"}); t.setUseClientMode(true); t.startHandshake(); return t;
    }
    private void send(int c, int a, int b, byte[] d) throws IOException {
        int sum = 0; for (byte x : d) sum += x & 255;
        out.write(ByteBuffer.allocate(24 + d.length).order(ByteOrder.LITTLE_ENDIAN).putInt(c).putInt(a).putInt(b).putInt(d.length).putInt(sum).putInt(~c).put(d).array()); out.flush();
    }
    private void read() throws IOException {
        byte[] h = new byte[24]; in.readFully(h); ByteBuffer b = ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN); cmd = b.getInt(); arg0 = b.getInt(); arg1 = b.getInt(); int n = b.getInt();
        if (n < 0 || n > 1 << 20 || b.getInt(20) != ~cmd) throw new IOException("not an adb connection"); data = new byte[n]; in.readFully(data);
    }
    /** Runs one shell command and returns what it printed. */
    String shell(String command) throws IOException {
        int id = next++; ByteArrayOutputStream o = new ByteArrayOutputStream(); send(OPEN, id, 0, ("shell:" + command + "\0").getBytes(StandardCharsets.UTF_8));
        while (true) {
            read(); if (arg1 != id) continue;
            if (cmd == WRTE) { o.write(data); send(OKAY, id, arg0, new byte[0]); } else if (cmd == CLSE) { send(CLSE, id, arg0, new byte[0]); return o.toString("UTF-8").trim(); }
        }
    }
    @Override public void close() { try { s.close(); } catch (IOException e) { } }
}
