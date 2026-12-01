package model;

/** Animasi singkat sebuah serangan. */
public class Effect {
    public static final int DURATION = 24;

    private final EffectType type;
    private final double x;
    private final double y;
    private int age;

    public Effect(EffectType type, double x, double y) {
        this.type = type;
        this.x = x;
        this.y = y;
    }

    public void tick() {
        age++;
    }

    public boolean isFinished() {
        return age >= DURATION;
    }

    public EffectType getType() {
        return type;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public int getAge() {
        return age;
    }
}
