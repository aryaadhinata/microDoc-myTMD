package model.type;

/** Peristiwa yang perlu diberi suara. Presenter yang memicunya, View yang memutar. */
public enum SoundCue {
    /** Musik layar utama. */
    MENU_MUSIC(true),
    /** Musik selama permainan berlangsung. */
    GAME_MUSIC(true),
    /** Dokter memberikan serangan. */
    ATTACK(false),
    /** Musuh meninggalkan impact di peta. */
    MARK(false);

    /** True bila berupa musik latar, bukan efek. */
    private final boolean music;

    SoundCue(boolean music) {
        this.music = music;
    }

    /** Musik berputar terus dan berganti-ganti; selain itu efek sekali putar. */
    public boolean isMusic() {
        return music;
    }
}
