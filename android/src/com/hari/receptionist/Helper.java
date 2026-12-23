package com.hari.receptionist;

import android.os.Handler;
import java.io.*;
import java.net.*;

/** The app's end of the link to CallAudio, which runs as the shell user.
 *  Every message, both ways, is: one letter, a 4-byte length, the data. */
class Helper {
    interface Events { void helperReady(); void started(String error); void caller(byte[] pcm16k); void queued(int ms); void lines(String s); void helperGone(); }
    private final Socket s = new Socket(); private final DataOutputStream out; private volatile boolean closed;
    private final java.util.concurrent.ExecutorService writer = java.util.concurrent.Executors.newSingleThreadExecutor();  // Android forbids network writes on the main thread

    /** Throws if the helper is not running. Not for the main thread. */
    Helper(AdbKey key, String apk, Handler h, Events ev) throws Exception {
        try {
            s.connect(new InetSocketAddress(InetAddress.getByAddress(new byte[]{127, 0, 0, 1}), CallAudio.PORT), 1500); s.setTcpNoDelay(true); s.setSoTimeout(5000);
            DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream())); out = new DataOutputStream(new BufferedOutputStream(s.getOutputStream()));
            byte[] nonce = new byte[32]; in.readFully(nonce); byte[] sig = key.sign("SHA256withRSA", CallAudio.PURPOSE, nonce); out.writeInt(sig.length); out.write(sig); out.writeInt(CallAudio.VERSION); out.writeUTF(apk); out.flush();
            int first; try { first = in.readByte(); } catch (EOFException e) { throw new IOException("the helper is restarting"); }  // it hands over to new code after an app update
            if (first != 'R') throw new IOException("the helper is restarting"); in.readInt(); s.setSoTimeout(0);
            Thread t = new Thread(() -> {
                try {
                    while (true) {
                        int kind = in.readByte(), n = in.readInt(); if (n < 0 || n > 1 << 20) throw new IOException("bad message"); byte[] b = new byte[n]; in.readFully(b);
                        if (kind == 'A') ev.caller(b);
                        else if (kind == 'E') { String x = new String(b, "UTF-8"); h.post(() -> ev.started(x)); }
                        else if (kind == 'C') { String x = new String(b, "UTF-8"); h.post(() -> ev.lines(x)); }
                        else if (kind == 'Q') { int q = Integer.parseInt(new String(b, "UTF-8")); h.post(() -> ev.queued(q)); }
                    }
                } catch (Exception e) { if (!closed) { closed = true; writer.shutdownNow(); h.post(ev::helperGone); } }
            }, "helper-in"); t.start();
        } catch (Exception e) { s.close(); writer.shutdown(); throw e; }
    }
    private void send(char kind, byte[] b) { if (!closed) try { writer.execute(() -> { try { out.writeByte(kind); out.writeInt(b.length); out.write(b); out.flush(); } catch (IOException e) { /* helperGone reports it */ } }); } catch (java.util.concurrent.RejectedExecutionException e) { /* closing */ } }
    void start(boolean muteMic) { send('S', new byte[]{(byte) (muteMic ? 1 : 0)}); }
    void play(byte[] pcm24k) { send('P', pcm24k); }
    void flush() { send('F', new byte[0]); }
    void askLines() { send('C', new byte[0]); }
    void stop() { send('X', new byte[0]); }
    void close() { closed = true; writer.shutdown(); try { s.close(); } catch (IOException e) { } }  // the helper stops the audio and unmutes when the link closes
}
