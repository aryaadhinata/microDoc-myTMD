package view;

import model.SoundCue;

<<<<<<< HEAD
import javax.sound.sampled.AudioFormat;
=======
>>>>>>> e8c9c3ccf7f1c4a30e21a69d369aab9e8c14554c
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import java.io.BufferedInputStream;
import java.io.InputStream;
import java.util.ArrayList;
<<<<<<< HEAD
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
=======
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
>>>>>>> e8c9c3ccf7f1c4a30e21a69d369aab9e8c14554c
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

/**
 * Memutar musik dan efek suara untuk {@link SoundCue}.
 *
 * <p>Musik selalu masuk dengan fade-in agar tidak mengagetkan, dan berganti
<<<<<<< HEAD
 * dengan fade-out singkat. Efek suara memakai beberapa variasi pitch agar
 * serangan dokter dan impact musuh tidak terdengar seragam, sekaligus menjaga
 * suara beruntun tidak saling memotong. Bila perangkat audio atau berkas suara
 * tidak ada, game tetap jalan tanpa suara.
=======
 * dengan fade-out singkat. Efek suara memakai beberapa suara cadangan per jenis
 * supaya serangan beruntun tidak saling memotong. Bila perangkat audio atau
 * berkas suara tidak ada, game tetap jalan tanpa suara.
>>>>>>> e8c9c3ccf7f1c4a30e21a69d369aab9e8c14554c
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
<<<<<<< HEAD
    /** Variasi pengali pitch untuk efek suara (±3 semitone, ~1 semitone per langkah). */
    private static final float[] EFFECT_PITCHES = {0.82f, 0.88f, 0.94f, 1.00f, 1.06f, 1.13f, 1.20f};
    /** Jumlah kandidat pitch terdekat yang diacak saat preferensi pitch diberikan. */
    private static final int VARIATION_POOL = 4;
=======
>>>>>>> e8c9c3ccf7f1c4a30e21a69d369aab9e8c14554c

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
<<<<<<< HEAD

        /** Memuat berkas suara dengan pengali pitch tertentu (1.0 = asli). */
        default Voice load(String resource, float pitch) throws Exception {
            return load(resource);
        }
    }

    /** Berkas, volume, dan daftar pitch tiap cue. */
    private record Spec(String file, float gainDb, float[] pitches) { }

    private record PitchedVoice(Voice voice, float pitch) { }

    private record PcmAudio(AudioFormat format, byte[] samples) { }
=======
    }

    /** Berkas dan volume tiap cue; efek diberi {@code voices} cadangan. */
    private record Spec(String file, float gainDb, int voices) { }
>>>>>>> e8c9c3ccf7f1c4a30e21a69d369aab9e8c14554c

    private static final Map<SoundCue, Spec> SPECS = new EnumMap<>(SoundCue.class);

    static {
<<<<<<< HEAD
        float[] unity = {1.0f};
        SPECS.put(SoundCue.MENU_MUSIC, new Spec("sounds/backsound.wav", MUSIC_GAIN_DB, unity));
        SPECS.put(SoundCue.GAME_MUSIC, new Spec("sounds/InGame_Backsound.wav", MUSIC_GAIN_DB, unity));
        // attack_sound.wav aslinya pelan (puncak -17 dBFS), jadi dinaikkan.
        SPECS.put(SoundCue.ATTACK, new Spec("sounds/attack_sound.wav", 6f, EFFECT_PITCHES));
        SPECS.put(SoundCue.MARK, new Spec("sounds/marking_sound.wav", -3f, EFFECT_PITCHES));
=======
        SPECS.put(SoundCue.MENU_MUSIC, new Spec("sounds/backsound.wav", MUSIC_GAIN_DB, 1));
        SPECS.put(SoundCue.GAME_MUSIC, new Spec("sounds/InGame_Backsound.wav", MUSIC_GAIN_DB, 1));
        // attack_sound.wav aslinya pelan (puncak -17 dBFS), jadi dinaikkan.
        SPECS.put(SoundCue.ATTACK, new Spec("sounds/attack_sound.wav", 6f, 3));
        SPECS.put(SoundCue.MARK, new Spec("sounds/marking_sound.wav", -3f, 3));
>>>>>>> e8c9c3ccf7f1c4a30e21a69d369aab9e8c14554c
    }

    /** Keadaan fade satu musik: {@code level} 0 (senyap) sampai 1 (penuh). */
    private static final class Fade {
        double level;
        double target;
        boolean playing;
    }

<<<<<<< HEAD
    private final Map<SoundCue, List<PitchedVoice>> voices = new EnumMap<>(SoundCue.class);
    private final Map<SoundCue, Fade> fades = new EnumMap<>(SoundCue.class);
    private final Map<SoundCue, Integer> lastVoiceIndex = new EnumMap<>(SoundCue.class);
    private final Random random;
=======
    private final Map<SoundCue, List<Voice>> voices = new EnumMap<>(SoundCue.class);
    private final Map<SoundCue, Fade> fades = new EnumMap<>(SoundCue.class);
>>>>>>> e8c9c3ccf7f1c4a30e21a69d369aab9e8c14554c
    private SoundCue music;
    private boolean musicOn = true;
    private long lastTickMs = -1;

    public SoundPlayer() {
<<<<<<< HEAD
        this(new ClipLoader(), true, new Random());
=======
        this(SoundPlayer::loadClip, true);
>>>>>>> e8c9c3ccf7f1c4a30e21a69d369aab9e8c14554c
    }

    /**
     * @param loader   pemuat suara; null dari {@code load} atau exception berarti suara itu mati
     * @param autoTick true menjalankan pengatur fade di thread latar; tes memanggil {@link #tick}
     */
    public SoundPlayer(VoiceLoader loader, boolean autoTick) {
<<<<<<< HEAD
        this(loader, autoTick, new Random());
    }

    public SoundPlayer(VoiceLoader loader, boolean autoTick, Random random) {
        this.random = random;
        boolean any = false;
        for (Map.Entry<SoundCue, Spec> entry : SPECS.entrySet()) {
            List<PitchedVoice> list = new ArrayList<>();
            try {
                for (float pitch : entry.getValue().pitches()) {
                    Voice voice = loader.load(entry.getValue().file(), pitch);
                    if (voice != null) {
                        voice.setGainDb(entry.getKey().isMusic() ? SILENT_DB : entry.getValue().gainDb());
                        list.add(new PitchedVoice(voice, pitch));
=======
        boolean any = false;
        for (Map.Entry<SoundCue, Spec> entry : SPECS.entrySet()) {
            List<Voice> list = new ArrayList<>();
            try {
                for (int i = 0; i < entry.getValue().voices(); i++) {
                    Voice voice = loader.load(entry.getValue().file());
                    if (voice != null) {
                        voice.setGainDb(entry.getKey().isMusic() ? SILENT_DB : entry.getValue().gainDb());
                        list.add(voice);
>>>>>>> e8c9c3ccf7f1c4a30e21a69d369aab9e8c14554c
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

<<<<<<< HEAD
    /** Musik: berganti ke cue ini dengan fade. Efek: diputar sekali dengan variasi pitch. */
    public synchronized void play(SoundCue cue) {
        play(cue, 0f);
    }

    /**
     * Memutar cue; untuk efek suara, memilih variasi pitch berbeda di sekitar
     * {@code preferredPitch} (bila &gt; 0) dan menghindari pengulangan pitch terakhir.
     */
    public synchronized void play(SoundCue cue, float preferredPitch) {
=======
    /** Musik: berganti ke cue ini dengan fade. Efek: diputar sekali. */
    public synchronized void play(SoundCue cue) {
>>>>>>> e8c9c3ccf7f1c4a30e21a69d369aab9e8c14554c
        if (cue.isMusic()) {
            if (cue != music) {
                music = cue;
                applyMusicTargets();
            }
        } else {
<<<<<<< HEAD
            playEffect(cue, preferredPitch);
=======
            playEffect(cue);
>>>>>>> e8c9c3ccf7f1c4a30e21a69d369aab9e8c14554c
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
<<<<<<< HEAD
                voices.get(entry.getKey()).forEach(pv -> pv.voice().stop());
=======
                voices.get(entry.getKey()).forEach(Voice::stop);
>>>>>>> e8c9c3ccf7f1c4a30e21a69d369aab9e8c14554c
            }
        }
    }

    private void applyMusicTargets() {
        for (Map.Entry<SoundCue, Fade> entry : fades.entrySet()) {
            Fade fade = entry.getValue();
            boolean wanted = musicOn && entry.getKey() == music;
            fade.target = wanted ? 1 : 0;
<<<<<<< HEAD
            List<PitchedVoice> list = voices.get(entry.getKey());
=======
            List<Voice> list = voices.get(entry.getKey());
>>>>>>> e8c9c3ccf7f1c4a30e21a69d369aab9e8c14554c
            if (wanted && !fade.playing && !list.isEmpty()) {
                // Mulai dari senyap lalu naik; gain diset sebelum diputar agar tidak ada letupan.
                fade.level = 0;
                fade.playing = true;
                applyLevel(entry.getKey(), 0);
<<<<<<< HEAD
                list.get(0).voice().start(true);
=======
                list.get(0).start(true);
>>>>>>> e8c9c3ccf7f1c4a30e21a69d369aab9e8c14554c
            }
        }
    }

    private void applyLevel(SoundCue cue, double level) {
        float db = level <= 0.001 ? SILENT_DB : (float) (20 * Math.log10(level));
<<<<<<< HEAD
        voices.get(cue).forEach(pv -> pv.voice().setGainDb(SPECS.get(cue).gainDb() + db));
    }

    private void playEffect(SoundCue cue, float preferredPitch) {
        List<PitchedVoice> list = voices.get(cue);
        if (list.isEmpty()) {
            return;
        }
        int chosen = pickEffectVoice(cue, list, preferredPitch);
        lastVoiceIndex.put(cue, chosen);
        list.get(chosen).voice().start(false);
    }

    private int pickEffectVoice(SoundCue cue, List<PitchedVoice> list, float preferredPitch) {
        if (list.size() == 1) {
            return 0;
        }
        int last = lastVoiceIndex.getOrDefault(cue, -1);
        List<Integer> candidates = candidateIndices(list, preferredPitch);

        List<Integer> ready = new ArrayList<>();
        for (int idx : candidates) {
            if (idx != last && !list.get(idx).voice().isRunning()) {
                ready.add(idx);
            }
        }
        if (!ready.isEmpty()) {
            return ready.get(random.nextInt(ready.size()));
        }
        for (int i = 0; i < list.size(); i++) {
            if (i != last && !list.get(i).voice().isRunning()) {
                ready.add(i);
            }
        }
        if (!ready.isEmpty()) {
            return ready.get(random.nextInt(ready.size()));
        }
        for (int idx : candidates) {
            if (idx != last) {
                ready.add(idx);
            }
        }
        if (!ready.isEmpty()) {
            return ready.get(random.nextInt(ready.size()));
        }
        return candidates.get(random.nextInt(candidates.size()));
    }

    private static List<Integer> candidateIndices(List<PitchedVoice> list, float preferredPitch) {
        List<Integer> all = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            all.add(i);
        }
        if (preferredPitch <= 0f || list.size() <= VARIATION_POOL) {
            return all;
        }
        all.sort(Comparator.comparingDouble(i -> Math.abs(list.get(i).pitch() - preferredPitch)));
        return new ArrayList<>(all.subList(0, VARIATION_POOL));
    }

    /** Memuat dan men-cache PCM per berkas lalu me-resample sesuai pengali pitch. */
    private static final class ClipLoader implements VoiceLoader {
        private final Map<String, PcmAudio> cache = new HashMap<>();

        @Override
        public Voice load(String resource) throws Exception {
            return load(resource, 1.0f);
        }

        @Override
        public Voice load(String resource, float pitch) throws Exception {
            PcmAudio pcm = cache.get(resource);
            if (pcm == null) {
                pcm = readPcm(resource);
                cache.put(resource, pcm);
            }
            byte[] data = resamplePcm16(pcm.samples(), pcm.format().getChannels(), pitch);
            Clip clip = AudioSystem.getClip();
            clip.open(pcm.format(), data, 0, data.length);
            return new ClipVoice(clip);
        }

        private static PcmAudio readPcm(String resource) throws Exception {
            try (InputStream in = new BufferedInputStream(AssetLoader.resource(resource).openStream());
                 AudioInputStream raw = AudioSystem.getAudioInputStream(in)) {
                AudioFormat base = raw.getFormat();
                AudioFormat pcmFormat = new AudioFormat(
                        AudioFormat.Encoding.PCM_SIGNED,
                        base.getSampleRate(),
                        16,
                        base.getChannels(),
                        base.getChannels() * 2,
                        base.getSampleRate(),
                        false);
                if (base.matches(pcmFormat)) {
                    return new PcmAudio(base, raw.readAllBytes());
                }
                try (AudioInputStream converted = AudioSystem.getAudioInputStream(pcmFormat, raw)) {
                    return new PcmAudio(pcmFormat, converted.readAllBytes());
                }
            }
        }
    }

    /** Mengubah pitch audio PCM 16-bit little-endian dengan interpolasi linear. */
    static byte[] resamplePcm16(byte[] src, int channels, float pitch) {
        if (channels <= 0 || pitch <= 0f || Math.abs(pitch - 1.0f) < 0.001f) {
            return src;
        }
        int frameSize = channels * 2;
        int srcFrames = src.length / frameSize;
        if (srcFrames < 2) {
            return src;
        }
        int dstFrames = Math.max(1, (int) Math.floor((srcFrames - 1) / (double) pitch));
        byte[] dst = new byte[dstFrames * frameSize];
        for (int i = 0; i < dstFrames; i++) {
            double srcPos = i * (double) pitch;
            int idx0 = Math.min((int) srcPos, srcFrames - 1);
            int idx1 = Math.min(idx0 + 1, srcFrames - 1);
            double frac = srcPos - idx0;
            for (int c = 0; c < channels; c++) {
                int off0 = idx0 * frameSize + c * 2;
                int off1 = idx1 * frameSize + c * 2;
                short s0 = (short) ((src[off0] & 0xFF) | (src[off0 + 1] << 8));
                short s1 = (short) ((src[off1] & 0xFF) | (src[off1 + 1] << 8));
                int sample = (int) Math.round(s0 + frac * (s1 - s0));
                sample = Math.max(-32768, Math.min(32767, sample));
                int outOff = i * frameSize + c * 2;
                dst[outOff] = (byte) (sample & 0xFF);
                dst[outOff + 1] = (byte) ((sample >> 8) & 0xFF);
            }
        }
        return dst;
=======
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
>>>>>>> e8c9c3ccf7f1c4a30e21a69d369aab9e8c14554c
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
