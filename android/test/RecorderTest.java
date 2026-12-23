package com.hari.receptionist;
import java.io.*; import javax.sound.sampled.*;
/** Runs on the laptop: a finished recording and one cut off by a crash must both be playable. */
public class RecorderTest {
    static int bad; static void check(String n, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + n); if (!ok) bad++; }
    static long frames(File f) throws Exception { try (AudioInputStream a = AudioSystem.getAudioInputStream(f)) { return a.getFormat().getSampleRate() == 16000 && a.getFormat().getChannels() == 1 ? a.getFrameLength() : -1; } }
    public static void main(String[] z) throws Exception {
        File f = File.createTempFile("record", ".wav"); Recorder r = new Recorder(f); for (int i = 0; i < 75; i++) r.write(new byte[1280]); check("counts 3 seconds", r.seconds() == 3); r.close(); r.write(new byte[1280]); r.close(); check("finished recording", frames(f) == 48000);
        r = new Recorder(f); for (int i = 0; i < 50; i++) r.write(new byte[1280]); check("repaired after a crash", Recorder.repair(f) == 2 && frames(f) == 32000); f.delete(); System.exit(bad);
    }
}
