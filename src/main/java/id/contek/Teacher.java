package id.contek;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Guru bot: Villager vanilla tanpa AI bawaan, digerakkan manual dari server.
 * Patroli zig-zag, berhenti di belakang tiap murid, kepala menoleh kiri-kanan,
 * langkah kakinya terdengar (guru galak berjalan diam-diam), dan sesekali "sibuk".
 */
final class Teacher {
    private record Node(Vec3 pos, int seat) {}

    private enum Mode { WALK, WAIT }
    private enum Goal { PATROL, INVESTIGATE, DISTRACTED }

    private final MinecraftServer server;
    private final ServerLevel level;
    private final Room room;
    private final Difficulty diff;
    private final List<Node> patrol = new ArrayList<>();
    private final Deque<Vec3> route = new ArrayDeque<>();

    private Mob entity;
    private Vec3 pos;
    private Vec3 lastPos;
    private float yaw = 0f;
    private float swing = 0f;
    private long t = 0;
    private double stepAccum = 0;
    private Mode mode = Mode.WALK;
    private Goal goal = Goal.PATROL;
    private int pi = 0;
    private int timer = 0;
    private int lingerTicks = 0;
    private int watchSeat = -1;

    Teacher(MinecraftServer server, ServerLevel level, Room room, Difficulty diff, int seats) {
        this.server = server;
        this.level = level;
        this.room = room;
        this.diff = diff;
        double y = room.floorY();
        for (int r = 0; r < room.rows; r++) {
            double z = room.aisleZ(r);
            boolean ltr = r % 2 == 0;
            patrol.add(new Node(new Vec3(ltr ? room.corrL() : room.corrR(), y, z), -1));
            for (int k = 0; k < room.cols; k++) {
                int c = ltr ? k : room.cols - 1 - k;
                int seat = r * room.cols + c;
                if (seat < seats) patrol.add(new Node(room.aislePos(seat), seat));
            }
            patrol.add(new Node(new Vec3(ltr ? room.corrR() : room.corrL(), y, z), -1));
        }
        pos = patrol.get(0).pos();
        lastPos = pos;
    }

    boolean spawn() {
        Mob m = EntityType.VILLAGER.create(level, EntitySpawnReason.COMMAND);
        if (m == null) return false;
        m.setPos(pos.x, pos.y, pos.z);
        m.setNoAi(true);
        m.setInvulnerable(true);
        m.setSilent(true);
        m.setPersistenceRequired();
        m.setCustomNameVisible(true);
        level.addFreshEntity(m);
        entity = m;
        label("");
        startPatrol();
        return true;
    }

    void remove() {
        if (entity != null) entity.discard();
        entity = null;
    }

    Vec3 position() { return pos; }

    /** Seat yang sedang diawasi guru (diam di belakangnya), atau -1. */
    int waitingAt() { return mode == Mode.WAIT && goal != Goal.DISTRACTED ? watchSeat : -1; }

    boolean canInterrupt() { return goal == Goal.PATROL; }

    boolean isBusy() { return goal == Goal.DISTRACTED; }

    /** Guru menuju lorong di belakang seat tertentu lalu diam sebentar. */
    void investigate(int seat, int linger, boolean angry) {
        goal = Goal.INVESTIGATE;
        lingerTicks = linger;
        watchSeat = seat;
        mode = Mode.WALK;
        route.clear();
        route.add(lastPos);
        route.addAll(room.route(lastPos, room.aislePos(seat)));
        label(angry ? " - !" : " - ?");
        Fx.sound(server, angry ? "minecraft:entity.villager.no" : "minecraft:entity.villager.ambient", pos, 1.2f, 0.7f);
    }

    /** Guru sibuk (misalnya ditelepon): kembali ke depan kelas dan tidak melihat apa-apa. */
    void distract(int ticks) {
        goal = Goal.DISTRACTED;
        lingerTicks = ticks;
        watchSeat = -1;
        mode = Mode.WALK;
        route.clear();
        route.add(lastPos);
        route.addAll(room.route(lastPos, patrol.get(0).pos()));
        label(" - sibuk");
        Fx.sound(server, "minecraft:entity.villager.trade", pos, 1.0f, 1.0f);
    }

    /** Apakah guru bisa melihat titik ini (jarak, sudut pandang, dan tidak terhalang blok)? */
    boolean canSee(Vec3 target) {
        if (entity == null) return false;
        if (goal == Goal.DISTRACTED && mode == Mode.WAIT) return false;
        Vec3 eye = pos.add(0, 1.6, 0);
        double dx = target.x - eye.x, dy = target.y - eye.y, dz = target.z - eye.z;
        double hd = Math.sqrt(dx * dx + dz * dz);
        if (Math.sqrt(hd * hd + dy * dy) > diff.range) return false;
        if (hd > 0.3) {
            double face = Math.toRadians(yaw + swing);
            double fx = -Math.sin(face), fz = Math.cos(face);
            double dot = (fx * dx + fz * dz) / hd;
            double ang = Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, dot))));
            if (ang > diff.halfFov) return false;
        }
        ClipContext ctx = new ClipContext(eye, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity);
        return level.clip(ctx).getType() == HitResult.Type.MISS;
    }

    void tick() {
        if (entity == null) return;
        t++;
        if (mode == Mode.WALK) walk();
        else waitStep();
        double amp = (mode == Mode.WAIT && goal != Goal.DISTRACTED) ? diff.sweep * 0.25 : diff.sweep;
        swing = (float) (amp * Math.sin(t * 0.06));
        entity.setPos(pos.x, pos.y, pos.z);
        entity.setYRot(yaw);
        entity.setXRot(0f);
        entity.setYHeadRot(yaw + swing);
        entity.setYBodyRot(yaw);
    }

    private void label(String suffix) {
        if (entity != null) entity.setCustomName(Component.literal("Guru (" + diff.label + ")" + suffix));
    }

    private void startPatrol() {
        goal = Goal.PATROL;
        mode = Mode.WALK;
        route.clear();
        route.addAll(room.route(lastPos, patrol.get(pi).pos()));
        label("");
    }

    private void walk() {
        Vec3 target = route.peek();
        if (target == null) { arrive(); return; }
        double dx = target.x - pos.x, dz = target.z - pos.z;
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d > 1e-6) yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        double moved = Math.min(d, diff.speed);
        stepAccum += moved;
        if (stepAccum >= 0.9) {
            stepAccum = 0;
            Fx.sound(server, "minecraft:block.wood.step", pos, diff.stepVol, 0.85f);
        }
        if (d <= diff.speed) {
            pos = new Vec3(target.x, pos.y, target.z);
            lastPos = pos;
            route.poll();
            if (route.isEmpty()) arrive();
        } else {
            pos = new Vec3(pos.x + dx / d * diff.speed, pos.y, pos.z + dz / d * diff.speed);
        }
    }

    private void arrive() {
        if (goal == Goal.DISTRACTED) {
            mode = Mode.WAIT;
            timer = lingerTicks;
            yaw = 0f;
            return;
        }
        if (goal == Goal.INVESTIGATE) {
            mode = Mode.WAIT;
            timer = lingerTicks;
            yaw = 180f;
            return;
        }
        Node n = patrol.get(pi);
        if (n.seat() >= 0) {
            mode = Mode.WAIT;
            timer = diff.pauseTicks;
            yaw = 180f;
            watchSeat = n.seat();
        } else {
            pi = (pi + 1) % patrol.size();
            startPatrol();
        }
    }

    private void waitStep() {
        if (--timer > 0) return;
        watchSeat = -1;
        if (goal == Goal.PATROL) pi = (pi + 1) % patrol.size();
        startPatrol();
    }
}
