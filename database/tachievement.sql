-- Skema tabel achievement. Aplikasi membuatnya otomatis; berkas ini hanya
-- untuk membuat manual lewat phpMyAdmin atau klien MySQL.
CREATE DATABASE IF NOT EXISTS dbecowarrior;
USE dbecowarrior;

CREATE TABLE IF NOT EXISTS tachievement (
    username    VARCHAR(50) NOT NULL PRIMARY KEY,
    destroyer   INT NOT NULL DEFAULT 0,  -- jumlah musuh (destroyer) yang dilumpuhkan
    fire        INT NOT NULL DEFAULT 0,  -- jumlah titik api (impact) yang dipadamkan
    achievement INT NOT NULL DEFAULT 0   -- skor Achievement yang tersimpan
);
