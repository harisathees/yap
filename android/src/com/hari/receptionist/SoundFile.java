package com.hari.receptionist;

import android.media.*;
import android.os.SystemClock;
import java.io.*;
import java.nio.*;
import java.util.Arrays;
import java.util.function.BooleanSupplier;

/** Reads a sound file the owner picked (MP3, M4A, WAV, OGG and whatever else the phone can play) as a raw recording for BusySound. */
class SoundFile {
    /** A problem to show to the owner as it is. */
    static class Bad extends IOException { Bad(String s) { super(s); } }

    /** Returns null if on turns false before the end. */
    static byte[] read(File file, int maxS, BooleanSupplier on) throws IOException {
        MediaExtractor x = new MediaExtractor(); MediaCodec d = null; Bad tooLong = new Bad("That file is longer than " + maxS + " seconds. Pick a shorter one");
        try (FileInputStream in = new FileInputStream(file)) {
            x.setDataSource(in.getFD()); MediaFormat f = null;
            for (int i = 0; i < x.getTrackCount() && f == null; i++) if (x.getTrackFormat(i).getString(MediaFormat.KEY_MIME).startsWith("audio/")) { f = x.getTrackFormat(i); x.selectTrack(i); }
            if (f == null) throw new Bad("There is no sound in that file");
            if (f.containsKey(MediaFormat.KEY_DURATION) && f.getLong(MediaFormat.KEY_DURATION) > maxS * 1000000L + 500000) throw tooLong;
            f.setInteger(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_16BIT); d = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME)); d.configure(f, null, null, 0); d.start();
            MediaCodec.BufferInfo b = new MediaCodec.BufferInfo(); short[] o = new short[1 << 18]; int n = 0, rate = 0; boolean fed = false; long limit = SystemClock.elapsedRealtime() + 30000;
            while (on.getAsBoolean()) {
                if (SystemClock.elapsedRealtime() > limit) throw new IOException("the decoder is stuck");
                if (!fed) { int i = d.dequeueInputBuffer(10000); if (i >= 0) { int k = x.readSampleData(d.getInputBuffer(i), 0); fed = k < 0; d.queueInputBuffer(i, 0, Math.max(0, k), fed ? 0 : x.getSampleTime(), fed ? MediaCodec.BUFFER_FLAG_END_OF_STREAM : 0); if (!fed) x.advance(); } }
                int i = d.dequeueOutputBuffer(b, 10000); if (i < 0) continue;
                if (b.size > 0) {
                    MediaFormat g = d.getOutputFormat(i); int r = g.getInteger(MediaFormat.KEY_SAMPLE_RATE), ch = g.getInteger(MediaFormat.KEY_CHANNEL_COUNT), kind = g.getInteger(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_16BIT);
                    if (rate == 0) rate = r; if (r != rate || r < 4000 || r > 400000 || ch < 1) throw new IOException("unusual sound");
                    ByteBuffer q = d.getOutputBuffer(i); q.position(b.offset).limit(b.offset + b.size); q.order(ByteOrder.nativeOrder()); int width = width(kind) * ch;
                    while (q.remaining() >= width) { float s = 0; for (int c = 0; c < ch; c++) s += one(q, kind); if (n == o.length) o = Arrays.copyOf(o, 2 * n); o[n++] = (short) Math.max(-32768, Math.min(32767, s / ch)); }
                    if (n > (maxS + 0.5) * rate) throw tooLong;
                }
                boolean end = (b.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0; d.releaseOutputBuffer(i, false); if (end) return rate == 0 ? new byte[0] : BusySound.fit(o, n, rate);
            }
            return null;
        } finally { if (d != null) d.release(); x.release(); }
    }
    private static int width(int kind) throws IOException {
        switch (kind) { case AudioFormat.ENCODING_PCM_16BIT: return 2; case AudioFormat.ENCODING_PCM_24BIT_PACKED: return 3; case AudioFormat.ENCODING_PCM_32BIT: case AudioFormat.ENCODING_PCM_FLOAT: return 4; default: throw new IOException("unusual sound"); }
    }
    private static float one(ByteBuffer q, int kind) {
        switch (kind) { case AudioFormat.ENCODING_PCM_16BIT: return q.getShort(); case AudioFormat.ENCODING_PCM_24BIT_PACKED: q.get(); return q.getShort(); case AudioFormat.ENCODING_PCM_32BIT: return q.getInt() / 65536f; default: return q.getFloat() * 32767; }
    }
}
