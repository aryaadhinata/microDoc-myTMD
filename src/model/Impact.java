package model;

/**
 * Jejak yang ditinggalkan musuh di peta. Muncul bertahap mengikuti tiga frame
 * impact.png, dan hilang setelah tiga kali diserang (satu frame per serangan).
 */
public class Impact extends Entity {
    public static final int SIZE = 56;
    public static final int HITS_TO_REMOVE = 3;
    /** Lama tiap frame saat impact sedang muncul. */
    private static final int GROW_FRAMES = 45;

    public Impact(double centerX, double centerY) {
        super(centerX, centerY, SIZE, SIZE, HITS_TO_REMOVE);
    }

    /** Berapa pun damage dokter, satu serangan hanya mengurangi satu tahap. */
    @Override
    public void receiveAttack(int damage) {
        takeDamage(1);
    }

    /** Frame sprite (0-2): tumbuh seiring waktu, menyusut saat diserang. */
    public int getFrame() {
        int grown = getAnimationTick() / GROW_FRAMES;
        return Math.max(0, Math.min(grown, hp - 1));
    }
}
