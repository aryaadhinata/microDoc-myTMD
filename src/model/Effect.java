package model;

/** Animasi serangan dokter (attack.png) pada sasarannya. */
public class Effect {
    public static final int DURATION = 60;

    private final double x;
    private final double y;
    private int age;

    public Effect(double x, double y) {
        this.x = x;
        this.y = y;
    }

    public void tick() {
        age++;
    }

    public boolean isFinished() {
        return age >= DURATION;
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
