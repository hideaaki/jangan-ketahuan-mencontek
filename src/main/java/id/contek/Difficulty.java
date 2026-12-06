package id.contek;

import java.util.Random;

/** Tingkat kesulitan guru. Medium punya peluang paling besar. */
enum Difficulty {
    //        label     bobot%  kecepatan(blok/tick)  jeda(tick)  jangkauan  setengah-FOV  laju curiga/detik
    EASY("Santai", 25, 0.07, 100, 7.0, 45.0, 12.0),
    MEDIUM("Biasa", 50, 0.10, 70, 10.0, 60.0, 20.0),
    HARD("Galak", 25, 0.14, 40, 13.0, 80.0, 32.0);

    final String label;
    final int weight;
    final double speed;
    final int pauseTicks;
    final double range;
    final double halfFov;
    final double rate;

    Difficulty(String label, int weight, double speed, int pauseTicks, double range, double halfFov, double rate) {
        this.label = label;
        this.weight = weight;
        this.speed = speed;
        this.pauseTicks = pauseTicks;
        this.range = range;
        this.halfFov = halfFov;
        this.rate = rate;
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
