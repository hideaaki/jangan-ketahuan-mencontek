package id.contek;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Satu sesi ujian: lobi -> hitung mundur -> ujian -> hasil. */
public final class Game {
    enum Phase { LOBBY, STARTING, EXAM, ENDED }

    private record Task(long at, Runnable run) {}

    static Game INSTANCE;

    // ---- Pengaturan (ubah di sini) ----
    static final boolean USE_CUSTOM_MODELS = true; // false = pakai item/meja vanilla (kalau klien belum punya model 3D)
    static final int MAX_PLAYERS = 16;
    static final int MAX_VIOLATIONS = 3;
    static final int EXAM_SECONDS = 15 * 60;       // lama ujian
    static final int ROOM_Y = 200;                 // tinggi lantai ruang ujian
    static final double DECAY_PER_SEC = 6.0;       // meteran turun per detik kalau aman
    static final double ALERT_AT = 50.0;           // di atas ini guru mulai curiga & datangi
    static final int WHISTLE_COOLDOWN = 20 * 20;   // 20 detik
    static final int PHOTO_TICKS = 20;             // animasi foto
    static final int SEARCH_TICKS = 100;           // loading cari jawaban (5 detik)
    static final int ANSWERS_PER_PHOTO = 2;
    static final String[] SUBJECTS = {
        "Matematika", "Bahasa Indonesia", "Bahasa Inggris", "IPA", "IPS", "PPKn", "Sejarah", "Seni Budaya", "Informatika"
    };

    final MinecraftServer server;
    final UUID host;
    final LinkedHashMap<UUID, PlayerState> players = new LinkedHashMap<>();
    final Map<String, String> lastCarrier = new HashMap<>();
    final Random rnd = new Random();
    private final List<Task> tasks = new ArrayList<>();

    Phase phase = Phase.LOBBY;
    boolean dead;
    long tick;
    int phaseTimer;
    int examLeft;
    private long nextAmbient;
    private long nextEvent;

    ServerLevel level;
    String subject;
    int total;
    int[] key = new int[0];
    Difficulty diff;
    Room room;
    Teacher teacher;
    ServerBossEvent timerBar;

    private Game(MinecraftServer server, UUID host) {
        this.server = server;
        this.host = host;
    }

    // ================= Command =================

    static int cmdCreate(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer p = src.getPlayerOrException();
        if (INSTANCE != null) {
            src.sendFailure(Component.literal("Sudah ada ujian berjalan. Pakai /contek gabung."));
            return 0;
        }
        INSTANCE = new Game(src.getServer(), p.getUUID());
        INSTANCE.players.put(p.getUUID(), new PlayerState(p.getUUID(), p.getName().getString()));
        src.sendSuccess(() -> Component.literal("Ujian dibuat! Suruh teman ketik /contek gabung, lalu ketik /contek mulai."), false);
        return 1;
    }

    static int cmdJoin(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer p = src.getPlayerOrException();
        Game g = INSTANCE;
        if (g == null || g.phase != Phase.LOBBY) {
            src.sendFailure(Component.literal("Tidak ada lobi ujian yang terbuka."));
            return 0;
        }
        if (g.players.containsKey(p.getUUID())) {
            src.sendFailure(Component.literal("Kamu sudah bergabung."));
            return 0;
        }
        if (g.players.size() >= MAX_PLAYERS) {
            src.sendFailure(Component.literal("Lobi penuh."));
            return 0;
        }
        g.players.put(p.getUUID(), new PlayerState(p.getUUID(), p.getName().getString()));
        g.tellAll(p.getName().getString() + " bergabung (" + g.players.size() + " peserta).");
        return 1;
    }

    static int cmdStart(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer p = src.getPlayerOrException();
        Game g = INSTANCE;
        if (g == null) {
            src.sendFailure(Component.literal("Belum ada ujian. Ketik /contek buat dulu."));
            return 0;
        }
        if (!g.host.equals(p.getUUID())) {
            src.sendFailure(Component.literal("Hanya pembuat ujian yang bisa memulai."));
            return 0;
        }
        if (g.phase != Phase.LOBBY) {
            src.sendFailure(Component.literal("Ujian sudah dimulai."));
            return 0;
        }
        if (!p.level().dimension().equals(Level.OVERWORLD)) {
            src.sendFailure(Component.literal("Ujian hanya bisa dimulai dari Overworld."));
            return 0;
        }
        g.start(p);
        return 1;
    }

    static int cmdCancel(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer p = src.getPlayerOrException();
        Game g = INSTANCE;
        if (g == null || !g.host.equals(p.getUUID())) {
            src.sendFailure(Component.literal("Tidak ada ujian milikmu untuk dibatalkan."));
            return 0;
        }
        g.abort();
        return 1;
    }

    static int cmdTune(CommandSourceStack src, String name, double value) throws CommandSyntaxException {
        ServerPlayer p = src.getPlayerOrException();
        Game g = INSTANCE;
        if (g != null && !g.host.equals(p.getUUID())) {
            src.sendFailure(Component.literal("Hanya pembuat ujian yang bisa mengatur posisi."));
            return 0;
        }
        if (!Props.set(name, value)) {
            src.sendFailure(Component.literal("Nama tidak dikenal. Pilihan: tinggi_duduk, arah_duduk, arah_kursi, kursi_x, kursi_z, meja_x, meja_z, arah_meja"));
            return 0;
        }
        if (g != null) g.rebuildProps();
        src.sendSuccess(() -> Component.literal("Diatur: " + Props.dump()), false);
        return 1;
    }

    static int cmdPos(CommandSourceStack src) {
        src.sendSuccess(() -> Component.literal("Posisi saat ini: " + Props.dump()), false);
        return 1;
    }

    /** Membangun ulang meja, kursi, dan papan tulis, lalu mendudukkan semua pemain lagi. */
    void rebuildProps() {
        if (room == null || phase == Phase.LOBBY) return;
        Props.spawn(server, room, players.size());
        for (PlayerState ps : players.values()) {
            if (ps.expelled) continue;
            ServerPlayer sp = online(ps);
            if (sp != null) Props.mount(server, sp, ps.seat);
        }
        if (phase == Phase.EXAM) updateBoard();
    }

    static int cmdHelp(CommandSourceStack src) {
        String[] lines = {
            "=== Jangan Ketahuan Mencontek ===",
            "/contek buat  - buat lobi ujian (kamu jadi pembuat)",
            "/contek gabung - ikut lobi",
            "/contek mulai - mulai ujian (pembuat, di Overworld)",
            "/contek batal - batalkan ujian (pembuat)",
            "/contek posisi - lihat pengaturan posisi kursi/meja; /contek atur <nama> <nilai> - ubah langsung",
            "Kamu duduk di kursi. Klik kanan LJK untuk mengarsir a-e (atau arahkan kursor lalu tekan 1-5), HP untuk mencontek, Peluit untuk memancing guru.",
            "Tekan Q pada kertas untuk melemparnya ke teman. Dengarkan langkah guru!"
        };
        for (String l : lines) src.sendSuccess(() -> Component.literal(l), false);
        return 1;
    }

    // ================= Alur =================

    void start(ServerPlayer hp) {
        level = (ServerLevel) hp.level();
        List<PlayerState> list = new ArrayList<>();
        for (PlayerState ps : new ArrayList<>(players.values())) {
            ServerPlayer sp = online(ps);
            if (sp == null || sp.level() != level) {
                players.remove(ps.id);
                tellAll(ps.name + " tidak ikut (offline / beda dimensi).");
                continue;
            }
            list.add(ps);
        }
        subject = SUBJECTS[rnd.nextInt(SUBJECTS.length)];
        total = 45 + rnd.nextInt(6);
        key = new int[total];
        for (int i = 0; i < total; i++) key[i] = rnd.nextInt(5);
        diff = Difficulty.random(rnd);

        int seat = 0;
        for (PlayerState ps : list) {
            ps.seat = seat++;
            ps.answers = new int[total];
            Arrays.fill(ps.answers, -1);
            ps.hinted = new boolean[total];
        }

        room = new Room(level, hp.blockPosition().getX(), ROOM_Y, hp.blockPosition().getZ(), list.size());
        room.build();
        Props.spawn(server, room, list.size());
        teacher = new Teacher(server, level, room, diff, list.size());
        if (!teacher.spawn()) {
            ContekMod.LOG.error("Gagal membuat guru.");
        }

        for (PlayerState ps : list) {
            ServerPlayer sp = online(ps);
            ps.rx = sp.getX();
            ps.ry = sp.getY();
            ps.rz = sp.getZ();
            ps.ryaw = sp.getYRot();
            ps.rpitch = sp.getXRot();
            ps.origMode = sp.gameMode.getGameModeForPlayer();
            Fx.tp(server, sp, room.seatPos(ps.seat), 180f, 0f);
            sp.setGameMode(GameType.ADVENTURE);
            Props.mount(server, sp, ps.seat);
        }
        phase = Phase.STARTING;
        phaseTimer = 100;
        Props.board(server, "UJIAN " + subject.toUpperCase() + "\nHarap duduk dan tenang");
    }

    void tick() {
        tick++;
        runTasks();
        switch (phase) {
            case LOBBY -> { }
            case STARTING -> tickStarting();
            case EXAM -> tickExam();
            case ENDED -> {
                enforceSeats();
                if (--phaseTimer <= 0) teardown();
            }
        }
    }

    private void tickStarting() {
        enforceSeats();
        if (phaseTimer % 20 == 0 && phaseTimer > 0) {
            int sec = phaseTimer / 20;
            for (PlayerState ps : players.values()) {
                ServerPlayer sp = online(ps);
                if (sp == null) continue;
                sp.displayClientMessage(Component.literal("Ujian " + subject + " dimulai dalam "
                    + sec + " detik | Guru: " + diff.label), true);
                if (sec <= 3) Fx.soundTo(server, sp, "minecraft:block.note_block.hat", 0.8f, 1.0f + (3 - sec) * 0.25f);
            }
        }
        if (--phaseTimer <= 0) beginExam();
    }

    private void beginExam() {
        phase = Phase.EXAM;
        examLeft = EXAM_SECONDS * 20;
        nextAmbient = tick + 80;
        nextEvent = tick + (diff.eventMinSec + rnd.nextInt(diff.eventMaxSec - diff.eventMinSec + 1)) * 20L;
        timerBar = new ServerBossEvent(Component.literal("Sisa waktu"), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);
        Vec3 mid = room.seatPos(0);
        Fx.sound(server, "minecraft:block.bell.use", mid, 4.0f, 0.9f);
        schedule(25, () -> Fx.sound(server, "minecraft:block.bell.use", mid, 4.0f, 0.9f));
        for (PlayerState ps : players.values()) {
            ServerPlayer sp = online(ps);
            if (sp == null) continue;
            ExamItems.giveSheet(server, sp, ps.name);
            ExamItems.givePhone(server, sp);
            ExamItems.giveWhistle(server, sp);
            ps.bar = new ServerBossEvent(Component.literal("Kecurigaan guru: 0%"), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.PROGRESS);
            ps.bar.setProgress(0f);
            ps.bar.addPlayer(sp);
            timerBar.addPlayer(sp);
            Fx.title(server, sp, "UJIAN DIMULAI", subject + " | " + total + " soal | Guru " + diff.label, "gold");
            sp.sendSystemMessage(Component.literal("[Ujian] Guru membagikan kertas jawaban. Isi LJK dengan jawaban yang benar. Target: nilai 100. Jangan ketahuan!"));
        }
        updateBoard();
    }

    private void tickExam() {
        examLeft--;
        updateTimerBar();
        teacher.tick();
        enforceSeats();

        if (examLeft % 20 == 0) {
            timeWarnings(examLeft / 20);
            updateBoard();
        }
        ambient();
        schoolEvent();

        Map<UUID, String> caught = new LinkedHashMap<>();
        scanSheets(caught);

        for (PlayerState ps : players.values()) {
            if (ps.expelled || ps.submitted) continue;
            ServerPlayer sp = online(ps);
            if (sp == null) { ps.submitted = true; continue; }

            boolean seen = teacher.canSee(sp.getEyePosition());
            phoneTick(ps, sp, seen);
            boolean cheating = ps.phoneTick >= 0;
            boolean luring = tick < ps.lureUntil && teacher.waitingAt() == ps.seat;
            double gain = (cheating ? 1.0 : 0.0) + (luring ? 0.5 : 0.0);

            if (tick >= ps.immuneUntil && seen && gain > 0) {
                double mult = teacher.waitingAt() == ps.seat ? 1.5 : 1.0;
                ps.suspicion += diff.rate * gain * mult / 20.0;
            } else {
                ps.suspicion = Math.max(0, ps.suspicion - DECAY_PER_SEC / 20.0);
            }

            if (ps.suspicion >= 100) {
                caught.putIfAbsent(ps.id, "Meteran kecurigaan penuh!");
            } else if (ps.suspicion >= ALERT_AT && tick >= ps.alertReady && teacher.canInterrupt()) {
                teacher.investigate(ps.seat, 60, false);
                ps.alertReady = tick + 200;
            }
            heartbeat(ps, sp);
            updateBar(ps);
        }

        for (Map.Entry<UUID, String> e : caught.entrySet()) {
            PlayerState ps = players.get(e.getKey());
            if (ps != null && !ps.expelled && !ps.submitted) violate(ps, e.getValue());
        }

        if (examLeft <= 0 || allDone()) finish();
    }

    // ================= Suasana: suara, kursi, acara =================

    private void schedule(int delayTicks, Runnable r) {
        tasks.add(new Task(tick + delayTicks, r));
    }

    private void runTasks() {
        if (tasks.isEmpty()) return;
        List<Task> due = new ArrayList<>();
        for (Task t : tasks) if (t.at() <= tick) due.add(t);
        tasks.removeAll(due);
        for (Task t : due) t.run().run();
    }

    /** Pemain wajib duduk: kalau turun dari kursi (misalnya tekan Shift), langsung didudukkan lagi. */
    private void enforceSeats() {
        if (tick % 5 != 0) return;
        for (PlayerState ps : players.values()) {
            if (ps.expelled) continue;
            ServerPlayer sp = online(ps);
            if (sp != null && !sp.isPassenger()) Props.mount(server, sp, ps.seat);
        }
    }

    private void timeWarnings(int sec) {
        if (EXAM_SECONDS > 300 && sec == 300) warn("Sisa waktu 5 menit!");
        if (EXAM_SECONDS > 60 && sec == 60) warn("Sisa waktu 1 menit!");
        if (EXAM_SECONDS > 30 && sec == 30) warn("Sisa waktu 30 detik!");
        if (sec <= 10 && sec > 0) {
            for (PlayerState ps : players.values()) {
                ServerPlayer sp = online(ps);
                if (sp != null) Fx.soundTo(server, sp, "minecraft:block.note_block.hat", 0.9f, 2.0f - sec * 0.1f);
            }
        }
    }

    private void warn(String msg) {
        tellAll(msg);
        for (PlayerState ps : players.values()) {
            ServerPlayer sp = online(ps);
            if (sp == null) continue;
            sp.displayClientMessage(Component.literal(msg).withStyle(ChatFormatting.GOLD), true);
            Fx.soundTo(server, sp, "minecraft:block.bell.use", 0.8f, 1.4f);
        }
    }

    /** Bunyi kelas: halaman dibalik, pena diklik, batuk kecil. */
    private void ambient() {
        if (tick < nextAmbient) return;
        nextAmbient = tick + 50 + rnd.nextInt(150);
        List<PlayerState> act = new ArrayList<>();
        for (PlayerState ps : players.values()) if (!ps.expelled) act.add(ps);
        if (act.isEmpty()) return;
        ServerPlayer sp = online(act.get(rnd.nextInt(act.size())));
        if (sp == null) return;
        String[] sounds = {"minecraft:item.book.page_turn", "minecraft:block.wooden_button.click_on", "minecraft:entity.villager.ambient"};
        int k = rnd.nextInt(sounds.length);
        float vol = k == 2 ? 0.25f : 0.6f;
        float pitch = k == 2 ? 1.9f : 1.0f + rnd.nextFloat() * 0.6f;
        Fx.sound(server, sounds[k], sp.position(), vol, pitch);
    }

    /** Sesekali guru sibuk (ditelepon): jendela aman untuk mencontek. */
    private void schoolEvent() {
        if (tick < nextEvent || !teacher.canInterrupt()) return;
        teacher.distract(diff.eventTicks);
        nextEvent = tick + (diff.eventMinSec + rnd.nextInt(diff.eventMaxSec - diff.eventMinSec + 1)) * 20L + diff.eventTicks;
    }

    private void heartbeat(PlayerState ps, ServerPlayer sp) {
        if (ps.suspicion < 40) return;
        int interval = Math.max(8, (int) (36 - ps.suspicion * 0.26));
        if (tick % interval == 0) {
            Fx.soundTo(server, sp, "minecraft:entity.warden.heartbeat", (float) (0.5 + ps.suspicion / 200.0), 1.0f);
        }
    }

    // ================= Item =================

    boolean onUse(ServerPlayer sp, ItemStack st) {
        if (phase != Phase.EXAM) return false;
        PlayerState ps = players.get(sp.getUUID());
        if (ps == null || ps.expelled || ps.submitted) return false;

        if (ExamItems.isPhone(st)) {
            if (ps.phoneTick >= 0) {
                sp.displayClientMessage(Component.literal("HP masih mencari jawaban..."), true);
            } else {
                ps.phoneTick = 0;
            }
            return true;
        }
        if (ExamItems.isWhistle(st)) {
            useWhistle(sp, ps);
            return true;
        }
        String owner = ExamItems.sheetOwner(st);
        if (owner != null) {
            PlayerState os = byName(owner);
            if (os != null) SheetMenu.open(sp, this, os, ps);
            return true;
        }
        return false;
    }

    private void phoneTick(PlayerState ps, ServerPlayer sp, boolean seen) {
        if (ps.phoneTick < 0) return;
        int t = ps.phoneTick++;
        Vec3 at = sp.position();
        String warn = seen ? "   [TERLIHAT GURU!]" : "";
        if (t < PHOTO_TICKS) {
            sp.displayClientMessage(Component.literal("[FOTO] Memotret soal..." + warn), true);
            if (t == 5) Fx.sound(server, "minecraft:block.dispenser.fail", at, 0.5f, 2.0f);
        } else if (t < PHOTO_TICKS + SEARCH_TICKS) {
            int done = (t - PHOTO_TICKS) * 10 / SEARCH_TICKS;
            sp.displayClientMessage(Component.literal("Mencari jawaban [" + "#".repeat(done) + "-".repeat(10 - done) + "]" + warn), true);
            if ((t - PHOTO_TICKS) % 10 == 0) {
                Fx.soundTo(server, sp, "minecraft:block.note_block.bit", 0.5f, 0.7f + done * 0.12f);
            }
        } else {
            ps.phoneTick = -1;
            revealAnswers(ps, sp);
        }
    }

    private void revealAnswers(PlayerState ps, ServerPlayer sp) {
        List<Integer> cand = new ArrayList<>();
        for (int i = 0; i < total; i++) {
            if (ps.answers[i] != key[i]) cand.add(i);
        }
        if (cand.isEmpty()) {
            sp.sendSystemMessage(Component.literal("[HP] Semua jawabanmu sudah benar!"));
            return;
        }
        Collections.shuffle(cand, rnd);
        StringBuilder sb = new StringBuilder("[HP] ");
        for (int k = 0; k < Math.min(ANSWERS_PER_PHOTO, cand.size()); k++) {
            int i = cand.get(k);
            ps.hinted[i] = true;
            if (k > 0) sb.append("  |  ");
            sb.append("Soal ").append(i + 1).append(" = ").append("ABCDE".charAt(key[i]));
        }
        Fx.soundTo(server, sp, "minecraft:block.note_block.chime", 0.9f, 1.3f);
        schedule(4, () -> Fx.soundTo(server, sp, "minecraft:block.note_block.chime", 0.9f, 1.9f));
        sp.sendSystemMessage(Component.literal(sb.toString()).withStyle(ChatFormatting.GREEN));
        sp.displayClientMessage(Component.literal(sb.toString()).withStyle(ChatFormatting.GREEN), true);
    }

    private void useWhistle(ServerPlayer sp, PlayerState ps) {
        if (teacher.isBusy()) {
            sp.displayClientMessage(Component.literal("Guru sedang sibuk, siulanmu tidak didengar."), true);
            return;
        }
        if (tick < ps.whistleReady) {
            sp.displayClientMessage(Component.literal("Peluit belum siap ("
                + ((ps.whistleReady - tick) / 20 + 1) + " dtk)"), true);
            return;
        }
        ps.whistleReady = tick + WHISTLE_COOLDOWN;
        ps.lureUntil = tick + 200;
        Vec3 at = sp.position();
        Fx.sound(server, "minecraft:block.note_block.flute", at, 3.0f, 1.5f);
        schedule(3, () -> Fx.sound(server, "minecraft:block.note_block.flute", at, 3.0f, 2.0f));
        teacher.investigate(ps.seat, 80, false);
        sp.displayClientMessage(Component.literal("Fiuuit! Guru menuju ke mejamu..."), true);
    }

    // ================= Kertas: lempar & ketahuan =================

    private void scanSheets(Map<UUID, String> caught) {
        for (PlayerState ps : players.values()) {
            ServerPlayer sp = online(ps);
            if (sp == null) continue;
            Inventory inv = sp.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                String owner = ExamItems.sheetOwner(inv.getItem(i));
                if (owner == null) continue;
                lastCarrier.put(owner, ps.name);
                if (!owner.equals(ps.name) && teacher.canSee(sp.getEyePosition())) {
                    markPair(caught, owner, ps.name);
                }
            }
        }
        for (ItemEntity ie : level.getEntitiesOfClass(ItemEntity.class, room.bounds())) {
            String owner = ExamItems.sheetOwner(ie.getItem());
            if (owner == null) continue;
            if (teacher.canSee(ie.position().add(0, 0.2, 0))) {
                markPair(caught, owner, lastCarrier.getOrDefault(owner, owner));
            }
        }
    }

    private void markPair(Map<UUID, String> caught, String a, String b) {
        String reason = "Kertas jawaban berpindah tangan di depan guru!";
        PlayerState pa = byName(a), pb = byName(b);
        if (pa != null) caught.putIfAbsent(pa.id, reason);
        if (pb != null) caught.putIfAbsent(pb.id, reason);
    }

    private void confiscateSheets(String owner) {
        for (PlayerState ps : players.values()) {
            ServerPlayer sp = online(ps);
            if (sp == null) continue;
            Inventory inv = sp.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                if (owner.equals(ExamItems.sheetOwner(inv.getItem(i)))) inv.setItem(i, ItemStack.EMPTY);
            }
        }
        if (level != null && room != null) {
            for (ItemEntity ie : level.getEntitiesOfClass(ItemEntity.class, room.bounds())) {
                if (owner.equals(ExamItems.sheetOwner(ie.getItem()))) ie.discard();
            }
        }
        lastCarrier.remove(owner);
    }

    private void clearExamItems(ServerPlayer sp) {
        Inventory inv = sp.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (ExamItems.isExamItem(inv.getItem(i))) inv.setItem(i, ItemStack.EMPTY);
        }
    }

    // ================= Pelanggaran =================

    private void violate(PlayerState ps, String reason) {
        ps.violations++;
        ServerPlayer sp = online(ps);
        confiscateSheets(ps.name);
        ps.phoneTick = -1;
        ps.suspicion = 0;
        if (sp != null) sp.closeContainer();

        if (ps.violations >= MAX_VIOLATIONS) {
            expel(ps, sp);
            return;
        }
        Arrays.fill(ps.answers, -1);
        Arrays.fill(ps.hinted, false);
        ps.immuneUntil = tick + 100;
        tellAll(ps.name + " ketahuan mencontek! Pelanggaran " + ps.violations + "/" + MAX_VIOLATIONS + ".");
        Fx.particle(server, "minecraft:angry_villager", teacher.position().add(0, 2.2, 0), 0.3, 0.2, 0.3, 0.0, 8);
        if (sp != null) {
            ExamItems.giveSheet(server, sp, ps.name);
            Fx.title(server, sp, "KETAHUAN!", reason + " (Pelanggaran " + ps.violations + "/" + MAX_VIOLATIONS + ")", "red");
            Fx.soundTo(server, sp, "minecraft:entity.villager.no", 1.0f, 0.8f);
            Fx.soundTo(server, sp, "minecraft:block.anvil.land", 0.5f, 0.7f);
            sp.sendSystemMessage(Component.literal("[Ujian] Kertasmu dikosongkan, ujian diulang dari awal!").withStyle(ChatFormatting.RED));
        }
        teacher.investigate(ps.seat, 80, true);
    }

    private void expel(PlayerState ps, ServerPlayer sp) {
        ps.expelled = true;
        ps.score = 0;
        removeBar(ps);
        if (sp != null) {
            clearExamItems(sp);
            Fx.title(server, sp, "DIKELUARKAN", "Pelanggaran ke-" + MAX_VIOLATIONS + ". Nilai: 0", "dark_red");
            Fx.soundTo(server, sp, "minecraft:entity.villager.death", 1.0f, 0.7f);
            Fx.soundTo(server, sp, "minecraft:block.iron_door.close", 1.0f, 0.8f);
            Props.dismount(server, sp);
            tpBack(ps, sp);
        }
        tellAll(ps.name + " DIKELUARKAN dari ruang ujian. Nilai 0.");
    }

    void submit(PlayerState ps) {
        if (ps.submitted || ps.expelled) return;
        ps.submitted = true;
        ps.phoneTick = -1;
        confiscateSheets(ps.name);
        ServerPlayer sp = online(ps);
        if (sp != null) {
            clearExamItems(sp);
            Fx.soundTo(server, sp, "minecraft:block.note_block.pling", 1.0f, 1.4f);
            sp.sendSystemMessage(Component.literal("[Ujian] Kertas dikumpulkan. Tunggu waktu ujian habis."));
        }
        removeBar(ps);
        tellAll(ps.name + " sudah mengumpulkan kertas.");
    }

    private boolean allDone() {
        for (PlayerState ps : players.values()) {
            if (!ps.expelled && !ps.submitted) return false;
        }
        return true;
    }

    // ================= Selesai =================

    private int correct(PlayerState ps) {
        int c = 0;
        for (int i = 0; i < total; i++) if (ps.answers[i] == key[i]) c++;
        return c;
    }

    private void finish() {
        phase = Phase.ENDED;
        phaseTimer = 200;
        if (teacher != null) teacher.remove();
        if (timerBar != null) timerBar.removeAllPlayers();
        Vec3 mid = room.seatPos(0);
        Fx.sound(server, "minecraft:block.bell.use", mid, 4.0f, 0.8f);
        schedule(25, () -> Fx.sound(server, "minecraft:block.bell.use", mid, 4.0f, 0.8f));
        schedule(50, () -> Fx.sound(server, "minecraft:block.bell.use", mid, 4.0f, 0.8f));

        List<PlayerState> list = new ArrayList<>(players.values());
        for (PlayerState ps : list) {
            ps.score = ps.expelled ? 0 : (int) Math.round(100.0 * correct(ps) / total);
            removeBar(ps);
            ServerPlayer sp = online(ps);
            if (sp != null) {
                sp.closeContainer();
                clearExamItems(sp);
                if (!ps.expelled) {
                    boolean perfect = ps.score == 100;
                    Fx.title(server, sp, "NILAI: " + ps.score,
                        correct(ps) + "/" + total + " benar" + (perfect ? " - SEMPURNA!" : ""),
                        perfect ? "gold" : "white");
                    if (perfect) {
                        Fx.soundTo(server, sp, "minecraft:ui.toast.challenge_complete", 1.0f, 1.0f);
                        Fx.particle(server, "minecraft:totem_of_undying", sp.position().add(0, 1, 0), 0.6, 1.0, 0.6, 0.3, 40);
                    }
                }
            }
        }
        list.sort((a, b) -> Integer.compare(b.score, a.score));
        tellAll("=== HASIL UJIAN " + subject.toUpperCase() + " (Guru " + diff.label + ") ===");
        int rank = 1;
        for (PlayerState ps : list) {
            String extra = ps.expelled ? " (dikeluarkan)" : " (" + correct(ps) + "/" + total + ")";
            String perfect = ps.score == 100 ? "  NILAI SEMPURNA!" : "";
            tellAll(rank++ + ". " + ps.name + " - " + ps.score + extra + perfect);
        }
        Props.board(server, "UJIAN SELESAI\nTerima kasih");
    }

    private void teardown() {
        Props.clear(server);
        for (PlayerState ps : players.values()) {
            ServerPlayer sp = online(ps);
            if (sp != null && !ps.expelled) tpBack(ps, sp);
        }
        if (room != null) room.clear();
        dead = true;
    }

    void abort() {
        if (teacher != null) teacher.remove();
        if (timerBar != null) timerBar.removeAllPlayers();
        if (phase != Phase.LOBBY) Props.clear(server);
        for (PlayerState ps : players.values()) {
            removeBar(ps);
            ServerPlayer sp = online(ps);
            if (sp != null) {
                sp.closeContainer();
                clearExamItems(sp);
                if (phase != Phase.LOBBY && !ps.expelled) tpBack(ps, sp);
            }
        }
        if (room != null && phase != Phase.LOBBY) room.clear();
        tellAll("Ujian dibatalkan.");
        dead = true;
    }

    private void tpBack(PlayerState ps, ServerPlayer sp) {
        Fx.tp(server, sp, new Vec3(ps.rx, ps.ry, ps.rz), ps.ryaw, ps.rpitch);
        if (ps.origMode != null) sp.setGameMode(ps.origMode);
    }

    // ================= Util =================

    private void updateBoard() {
        int sec = Math.max(0, examLeft / 20);
        int done = 0;
        for (PlayerState ps : players.values()) if (ps.submitted || ps.expelled) done++;
        Props.board(server, "UJIAN " + subject.toUpperCase() + "\n" + total + " soal\n"
            + "Sisa waktu " + String.format("%02d:%02d", sec / 60, sec % 60) + "\n"
            + "Selesai " + done + "/" + players.size());
    }

    private void updateTimerBar() {
        if (timerBar == null) return;
        int sec = Math.max(0, examLeft / 20);
        timerBar.setName(Component.literal(String.format("Sisa waktu %02d:%02d  |  %s  |  Guru %s", sec / 60, sec % 60, subject, diff.label)));
        timerBar.setProgress(Math.max(0f, Math.min(1f, examLeft / (float) (EXAM_SECONDS * 20))));
    }

    private void updateBar(PlayerState ps) {
        if (ps.bar == null) return;
        double s = Math.min(100, ps.suspicion);
        ps.bar.setProgress((float) (s / 100.0));
        ps.bar.setColor(s < 40 ? BossEvent.BossBarColor.GREEN : s < 70 ? BossEvent.BossBarColor.YELLOW : BossEvent.BossBarColor.RED);
        ps.bar.setName(Component.literal("Kecurigaan guru: " + (int) s + "%  |  Pelanggaran " + ps.violations + "/" + MAX_VIOLATIONS));
    }

    private void removeBar(PlayerState ps) {
        if (ps.bar != null) {
            ps.bar.removeAllPlayers();
            ps.bar = null;
        }
    }

    private ServerPlayer online(PlayerState ps) {
        return server.getPlayerList().getPlayer(ps.id);
    }

    PlayerState byName(String name) {
        for (PlayerState ps : players.values()) if (ps.name.equals(name)) return ps;
        return null;
    }

    private void tellAll(String msg) {
        Component c = Component.literal("[Ujian] " + msg);
        for (PlayerState ps : players.values()) {
            ServerPlayer sp = online(ps);
            if (sp != null) sp.sendSystemMessage(c);
        }
    }
}
