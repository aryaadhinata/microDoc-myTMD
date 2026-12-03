package view;

import model.SoundCue;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import java.io.BufferedInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

/**
 * Memutar musik dan efek suara untuk {@link SoundCue}.
 *
 * <p>Musik selalu masuk dengan fade-in agar tidak mengagetkan, dan berganti
 * dengan fade-out singkat. Efek suara memakai beberapa suara cadangan per jenis
 * supaya serangan beruntun tidak saling memotong. Bila perangkat audio atau
 * berkas suara tidak ada, game tetap jalan tanpa suara.
 */
public class SoundPlayer {
    /** Lama musik naik dari senyap ke volume penuh. */
    public static final long FADE_IN_MS = 2000;
    /** Lama musik lama meredup saat diganti musik lain. */
    public static final long FADE_OUT_MS = 500;
    /** Volume musik dibuat rendah agar efek suara tetap terdengar. */
    public static final float MUSIC_GAIN_DB = -12f;
    /** Batas terbawah gain saat fade (praktis senyap). */
    static final float SILENT_DB = -80f;

    private static final long TICK_MS = 25;
    private static final long MAX_STEP_MS = 200;

    /** Satu suara yang bisa diputar. Implementasi nyata memakai {@link Clip}. */
    public interface Voice {
        /** Memutar dari awal; {@code loop} mengulang terus. */
        void start(boolean loop);

        void stop();

        void setGainDb(float db);

        boolean isRunning();
    }

    /** Memuat satu berkas suara dari folder aset. */
    public interface VoiceLoader {
        Voice load(String resource) throws Exception;
    }

    /** Berkas dan volume tiap cue; efek diberi {@code voices} cadangan. */
    private record Spec(String file, float gainDb, int voices) { }

    private static final Map<SoundCue, Spec> SPECS = new EnumMap<>(SoundCue.class);

    static {
        SPECS.put(SoundCue.MENU_MUSIC, new Spec("sounds/backsound.wav", MUSIC_GAIN_DB, 1));
        SPECS.put(SoundCue.GAME_MUSIC, new Spec("sounds/InGame_Backsound.wav", MUSIC_GAIN_DB, 1));
        // attack_sound.wav aslinya pelan (puncak -17 dBFS), jadi dinaikkan.
        SPECS.put(SoundCue.ATTACK, new Spec("sounds/attack_sound.wav", 6f, 3));
        SPECS.put(SoundCue.MARK, new Spec("sounds/marking_sound.wav", -3f, 3));
    }

    /** Keadaan fade satu musik: {@code level} 0 (senyap) sampai 1 (penuh). */
    private static final class Fade {
        double level;
        double target;
        boolean playing;
    }

    private final Map<SoundCue, List<Voice>> voices = new EnumMap<>(SoundCue.class);
    private final Map<SoundCue, Fade> fades = new EnumMap<>(SoundCue.class);
    private SoundCue music;
    private boolean musicOn = true;
    private long lastTickMs = -1;

    public SoundPlayer() {
        this(SoundPlayer::loadClip, true);
    }

    /**
     * @param loader   pemuat suara; null dari {@code load} atau exception berarti suara itu mati
     * @param autoTick true menjalankan pengatur fade di thread latar; tes memanggil {@link #tick}
     */
    public SoundPlayer(VoiceLoader loader, boolean autoTick) {
        boolean any = false;
        for (Map.Entry<SoundCue, Spec> entry : SPECS.entrySet()) {
            List<Voice> list = new ArrayList<>();
            try {
                for (int i = 0; i < entry.getValue().voices(); i++) {
                    Voice voice = loader.load(entry.getValue().file());
                    if (voice != null) {
                        voice.setGainDb(entry.getKey().isMusic() ? SILENT_DB : entry.getValue().gainDb());
                        list.add(voice);
                    }
                }
            } catch (Exception e) {
                System.err.println("Suara " + entry.getKey() + " dinonaktifkan: " + e.getMessage());
                list.clear();
            }
            voices.put(entry.getKey(), list);
            any |= !list.isEmpty();
            if (entry.getKey().isMusic()) {
                fades.put(entry.getKey(), new Fade());
            }
        }
        if (any && autoTick) {
            ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor(task -> {
                Thread thread = new Thread(task, "sound-fade");
                thread.setDaemon(true);
                return thread;
            });
            timer.scheduleAtFixedRate(() -> tick(System.nanoTime() / 1_000_000),
                    TICK_MS, TICK_MS, java.util.concurrent.TimeUnit.MILLISECONDS);
        }
    }

    /** Musik: berganti ke cue ini dengan fade. Efek: diputar sekali. */
    public synchronized void play(SoundCue cue) {
        if (cue.isMusic()) {
            if (cue != music) {
                music = cue;
                applyMusicTargets();
            }
        } else {
            playEffect(cue);
        }
    }

    /** Menyalakan atau mematikan musik; efek suara tidak terpengaruh. */
    public synchronized void toggleMusic() {
        musicOn = !musicOn;
        applyMusicTargets();
    }

    public synchronized boolean isMusicOn() {
        return musicOn;
    }

    /**
     * Memajukan fade sampai waktu {@code nowMs}. Dipanggil berkala oleh thread
     * latar; langkah waktu dibatasi agar jeda panjang tidak melompatkan volume.
     */
    public synchronized void tick(long nowMs) {
        long step = lastTickMs < 0 ? 0 : Math.min(MAX_STEP_MS, Math.max(0, nowMs - lastTickMs));
        lastTickMs = nowMs;
        for (Map.Entry<SoundCue, Fade> entry : fades.entrySet()) {
            Fade fade = entry.getValue();
            if (!fade.playing) {
                continue;
            }
            if (fade.level < fade.target) {
                fade.level = Math.min(fade.target, fade.level + step / (double) FADE_IN_MS);
            } else if (fade.level > fade.target) {
                fade.level = Math.max(fade.target, fade.level - step / (double) FADE_OUT_MS);
            }
            applyLevel(entry.getKey(), fade.level);
            if (fade.level <= 0 && fade.target <= 0) {
                fade.playing = false;
                voices.get(entry.getKey()).forEach(Voice::stop);
            }
        }
    }

    private void applyMusicTargets() {
        for (Map.Entry<SoundCue, Fade> entry : fades.entrySet()) {
            Fade fade = entry.getValue();
            boolean wanted = musicOn && entry.getKey() == music;
            fade.target = wanted ? 1 : 0;
            List<Voice> list = voices.get(entry.getKey());
            if (wanted && !fade.playing && !list.isEmpty()) {
                // Mulai dari senyap lalu naik; gain diset sebelum diputar agar tidak ada letupan.
                fade.level = 0;
                fade.playing = true;
                applyLevel(entry.getKey(), 0);
                list.get(0).start(true);
            }
        }
    }

    private void applyLevel(SoundCue cue, double level) {
        float db = level <= 0.001 ? SILENT_DB : (float) (20 * Math.log10(level));
        voices.get(cue).forEach(voice -> voice.setGainDb(SPECS.get(cue).gainDb() + db));
    }

    private void playEffect(SoundCue cue) {
        List<Voice> list = voices.get(cue);
        if (list.isEmpty()) {
            return;
        }
        for (Voice voice : list) {
            if (!voice.isRunning()) {
                voice.start(false);
                return;
            }
        }
        list.get(0).start(false); // semua sibuk: ulangi yang pertama
    }

    private static Voice loadClip(String resource) throws Exception {
        try (InputStream in = new BufferedInputStream(AssetLoader.resource(resource).openStream());
             AudioInputStream audio = AudioSystem.getAudioInputStream(in)) {
            Clip clip = AudioSystem.getClip();
            clip.open(audio);
            return new ClipVoice(clip);
        }
    }

    /** {@link Voice} berbasis {@link Clip} Java Sound. */
    private static final class ClipVoice implements Voice {
        private final Clip clip;
        private final FloatControl gain;

        ClipVoice(Clip clip) {
            this.clip = clip;
            this.gain = clip.isControlSupported(FloatControl.Type.MASTER_GAIN)
                    ? (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN) : null;
        }

        @Override
        public void start(boolean loop) {
            clip.stop();
            clip.setFramePosition(0);
            if (loop) {
                clip.loop(Clip.LOOP_CONTINUOUSLY);
            } else {
                clip.start();
            }
        }

        @Override
        public void stop() {
            clip.stop();
        }

        @Override
        public void setGainDb(float db) {
            if (gain != null) {
                gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), db)));
            }
        }

        @Override
        public boolean isRunning() {
            return clip.isRunning();
        }
    }
}
