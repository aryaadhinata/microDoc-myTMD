/**
 * Model (M pada MVP): keadaan dan aturan permainan, tanpa Swing/AWT dan tanpa akses ke
 * tampilan. Dibagi menjadi empat sub-paket:
 * <ul>
 *   <li>{@code model.entity}: makhluk dan efek di arena (dokter, musuh, impact).</li>
 *   <li>{@code model.type}: enum penentu angka dan status (tipe dokter, jenis musuh, state).</li>
 *   <li>{@code model.world}: dunia permainan, wave, arena, dan tutorial.</li>
 *   <li>{@code model.persistence}: penyimpanan Achievement ke basis data.</li>
 * </ul>
 */
package model;
