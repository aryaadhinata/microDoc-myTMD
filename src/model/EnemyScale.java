package model;

/**
 * Pengali kekuatan musuh pada satu stage dan wave. Semua nilai 1.0 berarti
 * stat dasar jenis musuh.
 *
 * @param hp         pengali HP
 * @param damage     pengali damage per serangan
 * @param speed      pengali kecepatan gerak
 * @param aggression pengali keagresifan: serangan dan penaruhan impact lebih
 *                   sering, jarak kejar lebih jauh
 */
public record EnemyScale(double hp, double damage, double speed, double aggression) {
    public static final EnemyScale NONE = new EnemyScale(1, 1, 1, 1);

    /** Semua nilai dikali faktor yang sama. */
    public EnemyScale times(double factor) {
        return new EnemyScale(hp * factor, damage * factor, speed * factor, aggression * factor);
    }

    /** Dikali per atribut. */
    public EnemyScale times(EnemyScale other) {
        return new EnemyScale(hp * other.hp, damage * other.damage,
                speed * other.speed, aggression * other.aggression);
    }
}
