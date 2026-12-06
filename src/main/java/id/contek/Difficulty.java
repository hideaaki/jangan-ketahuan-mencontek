package id.contek;

import java.util.Random;

/** Tingkat kesulitan guru. Medium punya peluang paling besar. */
enum Difficulty {
    //        label     bobot  kecepatan  jeda  jarak  FOV/2  curiga/dtk  toleh  suara-langkah  jeda-acara(dtk)  lama-sibuk(tick)
    EASY("Santai", 25, 0.07, 100, 7.0, 45.0, 12.0, 0.0, 0.9f, 60, 100, 240),
    MEDIUM("Biasa", 50, 0.10, 70, 10.0, 60.0, 20.0, 20.0, 0.5f, 90, 150, 200),
    HARD("Galak", 25, 0.14, 40, 13.0, 80.0, 32.0, 35.0, 0.18f, 150, 240, 160);

    final String label;
    final int weight;
    final double speed;        // blok per tick
    final int pauseTicks;      // lama berdiri di belakang murid
    final double range;        // jarak pandang
    final double halfFov;      // setengah sudut pandang (derajat)
    final double rate;         // laju kecurigaan per detik
    final double sweep;        // ayunan kepala kiri-kanan (derajat)
    final float stepVol;       // volume langkah kaki (galak = diam-diam)
    final int eventMinSec;     // jarak antar "guru sibuk"
    final int eventMaxSec;
    final int eventTicks;      // lama guru sibuk

    Difficulty(String label, int weight, double speed, int pauseTicks, double range, double halfFov,
               double rate, double sweep, float stepVol, int eventMinSec, int eventMaxSec, int eventTicks) {
        this.label = label;
        this.weight = weight;
        this.speed = speed;
        this.pauseTicks = pauseTicks;
        this.range = range;
        this.halfFov = halfFov;
        this.rate = rate;
        this.sweep = sweep;
        this.stepVol = stepVol;
        this.eventMinSec = eventMinSec;
        this.eventMaxSec = eventMaxSec;
        this.eventTicks = eventTicks;
    }

    static Difficulty random(Random r) {
        int roll = r.nextInt(100);
        int acc = 0;
        for (Difficulty d : values()) {
            acc += d.weight;
            if (roll < acc) return d;
        }
        return MEDIUM;
    }
}
