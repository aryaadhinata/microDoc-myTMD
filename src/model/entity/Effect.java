package model.entity;
import model.world.GameWorld;

/**
 * Animasi serangan dokter (attack.png) pada sasarannya. Model hanya menyimpan posisi tetap dan
 * umur dalam frame; View memilih frame gambar dari {@link #getAge()} terhadap {@link #DURATION}.
 * Presenter membuat efek saat serangan mengenai, memajukannya tiap frame lewat {@link #tick()},
 * dan membuang yang sudah {@link #isFinished() selesai}, semuanya dengan lock {@link GameWorld}.
 */
public class Effect {
    /**
     * Lama animasi dalam frame (60 frame = 1 detik). Dokter juga berdiri diam selama durasi
     * ini setelah menyerang, supaya animasi selesai diputar.
     */
    public static final int DURATION = 60;

    /** Posisi efek (piksel). */
    private final double x;
    /** Posisi efek (piksel). */
    private final double y;
    /** Jumlah frame sejak efek dibuat. */
    private int age;

    /**
     * @param x koordinat x pusat efek di arena (piksel)
     * @param y koordinat y pusat efek di arena (piksel)
     */
    public Effect(double x, double y) {
        this.x = x;
        this.y = y;
    }

    /** Memajukan animasi satu frame. */
    public void tick() {
        age++;
    }

    /** True bila umur sudah mencapai {@link #DURATION} sehingga efek boleh dibuang. */
    public boolean isFinished() {
        return age >= DURATION;
    }

    /** Koordinat x pusat efek (piksel). */
    public double getX() {
        return x;
    }

    /** Koordinat y pusat efek (piksel). */
    public double getY() {
        return y;
    }

    /** Umur efek dalam frame. */
    public int getAge() {
        return age;
    }
}
