package view.audio;
import view.render.AssetLoader;

import model.type.SoundCue;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import java.io.BufferedInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

/**
 * Memutar musik dan efek suara untuk {@link SoundCue}.
 *
 * <p>Musik selalu masuk dengan fade-in agar tidak mengagetkan, dan berganti
 * dengan fade-out singkat. Efek suara memakai beberapa variasi pitch agar
 * serangan dokter dan impact musuh tidak terdengar seragam, sekaligus menjaga
 * suara beruntun tidak saling memotong. Bila perangkat audio atau berkas suara
 * tidak ada, game tetap jalan tanpa suara.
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

    /** Selang antarlangkah pengatur fade di thread latar, dalam milidetik. */
    private static final long TICK_MS = 25;
    /** Batas langkah waktu satu {@link #tick}, dalam milidetik. */
    private static final long MAX_STEP_MS = 200;
    /** Variasi pengali pitch untuk efek suara (±3 semitone, ~1 semitone per langkah). */
    private static final float[] EFFECT_PITCHES = {0.82f, 0.88f, 0.94f, 1.00f, 1.06f, 1.13f, 1.20f};
    /** Jumlah kandidat pitch terdekat yang diacak saat preferensi pitch diberikan. */
    private static final int VARIATION_POOL = 4;

    /** Satu suara yang bisa diputar. Implementasi nyata memakai {@link Clip}. */
    public interface Voice {
        /** Memutar dari awal; {@code loop} mengulang terus. */
        void start(boolean loop);

        /** Menghentikan suara. */
        void stop();

        /** Menyetel gain dalam dB (0 = tanpa perubahan). */
        void setGainDb(float db);

        /** True bila suara sedang diputar. */
        boolean isRunning();
    }

    /** Memuat satu berkas suara dari folder aset. */
    public interface VoiceLoader {
        /** Memuat berkas {@code resource} dengan pitch asli. */
        Voice load(String resource) throws Exception;

        /** Memuat berkas suara dengan pengali pitch tertentu (1.0 = asli). */
        default Voice load(String resource, float pitch) throws Exception {
            return load(resource);
        }
    }

    /** Berkas, volume, dan daftar pitch tiap cue. */
    private record Spec(String file, float gainDb, float[] pitches) { }

    /** Suara yang sudah di-resample ke {@code pitch} tertentu. */
    private record PitchedVoice(Voice voice, float pitch) { }

    /** Data audio PCM mentah beserta formatnya. */
    private record PcmAudio(AudioFormat format, byte[] samples) { }

    /** Berkas, gain, dan pitch untuk tiap cue. */
    private static final Map<SoundCue, Spec> SPECS = new EnumMap<>(SoundCue.class);

    static {
        float[] unity = {1.0f};
        SPECS.put(SoundCue.MENU_MUSIC, new Spec("sounds/backsound.wav", MUSIC_GAIN_DB, unity));
        SPECS.put(SoundCue.GAME_MUSIC, new Spec("sounds/InGame_Backsound.wav", MUSIC_GAIN_DB, unity));
        // attack_sound.wav aslinya pelan (puncak -17 dBFS), jadi dinaikkan.
        SPECS.put(SoundCue.ATTACK, new Spec("sounds/attack_sound.wav", 6f, EFFECT_PITCHES));
        SPECS.put(SoundCue.MARK, new Spec("sounds/marking_sound.wav", -3f, EFFECT_PITCHES));
    }

    /** Keadaan fade satu musik: {@code level} 0 (senyap) sampai 1 (penuh). */
    private static final class Fade {
        double level;
        double target;
        boolean playing;
    }

    /** Suara tiap cue; daftar kosong berarti cue itu mati (berkas/perangkat tidak tersedia). */
    private final Map<SoundCue, List<PitchedVoice>> voices = new EnumMap<>(SoundCue.class);
    /** Keadaan fade tiap musik. */
    private final Map<SoundCue, Fade> fades = new EnumMap<>(SoundCue.class);
    /** Indeks variasi pitch efek yang terakhir dimainkan, untuk menghindari pengulangan. */
    private final Map<SoundCue, Integer> lastVoiceIndex = new EnumMap<>(SoundCue.class);
    /** Sumber acak untuk memilih variasi pitch. */
    private final Random random;
    /** Musik yang seharusnya sedang berbunyi, atau null. */
    private SoundCue music;
    /** False bila musik dimatikan pemain. */
    private boolean musicOn = true;
    /** Volume utama 0.0 (senyap) sampai 1.0 (penuh), berlaku untuk musik dan efek. */
    private double volume = 1.0;
    /** Waktu {@link #tick} terakhir dalam milidetik; -1 sebelum tick pertama. */
    private long lastTickMs = -1;

    /** Pemutar dengan suara nyata dan pengatur fade di thread latar. */
    public SoundPlayer() {
        this(new ClipLoader(), true, new Random());
    }

    /**
     * @param loader   pemuat suara; null dari {@code load} atau exception berarti suara itu mati
     * @param autoTick true menjalankan pengatur fade di thread latar; tes memanggil {@link #tick}
     */
    public SoundPlayer(VoiceLoader loader, boolean autoTick) {
        this(loader, autoTick, new Random());
    }

    /** Pemutar dengan sumber acak sendiri, agar pemilihan pitch dapat diulang dalam pengujian. */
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

    /** Musik: berganti ke cue ini dengan fade. Efek: diputar sekali dengan variasi pitch. */
    public synchronized void play(SoundCue cue) {
        play(cue, 0f);
    }

    /**
     * Memutar cue; untuk efek suara, memilih variasi pitch berbeda di sekitar
     * {@code preferredPitch} (bila &gt; 0) dan menghindari pengulangan pitch terakhir.
     */
    public synchronized void play(SoundCue cue, float preferredPitch) {
        if (cue.isMusic()) {
            if (cue != music) {
                music = cue;
                applyMusicTargets();
            }
        } else {
            playEffect(cue, preferredPitch);
        }
    }

    /** Menyalakan atau mematikan musik; efek suara tidak terpengaruh. */
    public synchronized void toggleMusic() {
        musicOn = !musicOn;
        applyMusicTargets();
    }

    /** True bila musik tidak dimatikan pemain. */
    public synchronized boolean isMusicOn() {
        return musicOn;
    }

    /** Volume utama 0.0-1.0. */
    public synchronized double getVolume() {
        return volume;
    }

    /** Menaikkan (positif) atau menurunkan (negatif) volume utama sebanyak {@code steps} x 10%. */
    public synchronized void changeVolume(int steps) {
        volume = Math.max(0, Math.min(10, Math.round(volume * 10) + steps)) / 10.0;
        for (Map.Entry<SoundCue, Fade> entry : fades.entrySet()) {
            if (entry.getValue().playing) {
                applyLevel(entry.getKey(), entry.getValue().level);
            }
        }
    }

    /** Volume utama dalam dB; {@link #SILENT_DB} bila senyap. */
    private float volumeDb() {
        return volume <= 0.001 ? SILENT_DB : (float) (20 * Math.log10(volume));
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
                voices.get(entry.getKey()).forEach(pv -> pv.voice().stop());
            }
        }
    }

    /** Menyetel target fade: musik terpilih naik ke penuh, lainnya turun ke senyap. */
    private void applyMusicTargets() {
        for (Map.Entry<SoundCue, Fade> entry : fades.entrySet()) {
            Fade fade = entry.getValue();
            boolean wanted = musicOn && entry.getKey() == music;
            fade.target = wanted ? 1 : 0;
            List<PitchedVoice> list = voices.get(entry.getKey());
            if (wanted && !fade.playing && !list.isEmpty()) {
                // Mulai dari senyap lalu naik; gain diset sebelum diputar agar tidak ada letupan.
                fade.level = 0;
                fade.playing = true;
                applyLevel(entry.getKey(), 0);
                list.get(0).voice().start(true);
            }
        }
    }

    /** Menyetel gain musik {@code cue}: gain dasar + level fade + volume utama (dB). */
    private void applyLevel(SoundCue cue, double level) {
        float db = level <= 0.001 ? SILENT_DB : (float) (20 * Math.log10(level));
        float master = volumeDb();
        voices.get(cue).forEach(pv -> pv.voice().setGainDb(SPECS.get(cue).gainDb() + db + master));
    }

    /** Memutar efek sekali dengan variasi pitch; dilewati bila volume senyap atau cue mati. */
    private void playEffect(SoundCue cue, float preferredPitch) {
        List<PitchedVoice> list = voices.get(cue);
        if (list.isEmpty()) {
            return;
        }
        if (volume <= 0.001) {
            return;
        }
        int chosen = pickEffectVoice(cue, list, preferredPitch);
        lastVoiceIndex.put(cue, chosen);
        Voice voice = list.get(chosen).voice();
        voice.setGainDb(SPECS.get(cue).gainDb() + volumeDb());
        voice.start(false);
    }

    /**
     * Memilih indeks variasi pitch di sekitar {@code preferredPitch}, berbeda dari yang terakhir
     * bila memungkinkan.
     */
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

    /**
     * Indeks variasi pitch terdekat dari {@code preferredPitch}, sebanyak {@link
     * #VARIATION_POOL}.
     */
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
