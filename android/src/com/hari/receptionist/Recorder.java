package com.hari.receptionist;

import java.io.*;
import java.nio.*;

/** Writes 16 kHz mono sound to a WAV file. */
class Recorder {
    final File file; private final RandomAccessFile f; private int bytes; private boolean open = true;
    Recorder(File file) throws IOException { this.file = file; f = new RandomAccessFile(file, "rw"); f.setLength(0); f.write(new byte[44]); }
    synchronized void write(byte[] b) { if (open) try { f.write(b); bytes += b.length; } catch (IOException e) { close(); } }
    synchronized int seconds() { return bytes / 32000; }
    synchronized void close() {
        if (!open) return; open = false;
        try { f.seek(0); f.write(header(bytes)); f.close(); } catch (IOException e) { }
    }
    private static byte[] header(int bytes) {
        ByteBuffer h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
        h.put("RIFF".getBytes()).putInt(36 + bytes).put("WAVEfmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 1).putInt(16000).putInt(32000).putShort((short) 2).putShort((short) 16).put("data".getBytes()).putInt(bytes);
        return h.array();
    }
    /** Makes a recording playable after the app was killed in the middle of it. Returns its length in seconds. */
    static int repair(File file) throws IOException {
        try (RandomAccessFile f = new RandomAccessFile(file, "rw")) { int n = (int) Math.max(0, f.length() - 44) / 2 * 2; f.seek(0); f.write(header(n)); return n / 32000; }
    }
}
