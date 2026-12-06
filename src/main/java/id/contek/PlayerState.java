package id.contek;

import java.util.UUID;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.level.GameType;

/** Data satu peserta ujian. */
final class PlayerState {
    final UUID id;
    final String name;
    int seat;

    int[] answers;      // -1 = kosong, 0..4 = A..E
    boolean[] hinted;   // soal yang jawabannya sudah dibuka lewat HP

    int violations;
    double suspicion;   // 0..100
    boolean expelled;
    boolean submitted;
    int score;
    int page;           // halaman LJK terakhir yang dibuka

    long immuneUntil;   // tick: kebal sebentar setelah ketahuan
    long alertReady;    // tick: kapan guru boleh "curiga" lagi
    long whistleReady;  // tick: cooldown peluit
    long lureUntil;     // tick: masih dianggap pemancing guru
    int phoneTick = -1; // -1 = HP tidak dipakai

    ServerBossEvent bar;

    // posisi asal untuk dikembalikan setelah ujian
    double rx, ry, rz;
    float ryaw, rpitch;
    GameType origMode;

    PlayerState(UUID id, String name) {
        this.id = id;
        this.name = name;
    }
}
