package view;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import java.io.BufferedInputStream;
import java.io.InputStream;

/** Musik latar. Bila perangkat audio tidak ada, game tetap jalan tanpa suara. */
public class SoundPlayer {
    private Clip clip;

    public SoundPlayer() {
        try (InputStream in = new BufferedInputStream(
                AssetLoader.resource("sounds/backsound.wav").openStream());
             AudioInputStream audio = AudioSystem.getAudioInputStream(in)) {
            clip = AudioSystem.getClip();
            clip.open(audio);
        } catch (Exception e) {
            System.err.println("Musik latar dinonaktifkan: " + e.getMessage());
            clip = null;
        }
    }

    public void loop() {
        if (clip != null) {
            clip.loop(Clip.LOOP_CONTINUOUSLY);
        }
    }

    public boolean isPlaying() {
        return clip != null && clip.isRunning();
    }

    public void toggle() {
        if (clip == null) {
            return;
        }
        if (clip.isRunning()) {
            clip.stop();
        } else {
            loop();
        }
    }
}
