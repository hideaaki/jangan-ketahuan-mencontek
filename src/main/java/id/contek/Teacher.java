package id.contek;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Guru bot: Villager vanilla tanpa AI bawaan, digerakkan manual dari server.
 * Keliling meja satu per satu (zig-zag), jeda di belakang tiap murid.
 */
final class Teacher {
    private record Node(Vec3 pos, int seat) {}

    private enum Mode { WALK, WAIT }
    private enum Goal { PATROL, INVESTIGATE }

    private final ServerLevel level;
    private final Room room;
    private final Difficulty diff;
    private final List<Node> patrol = new ArrayList<>();
    private final Deque<Vec3> route = new ArrayDeque<>();

    private Mob entity;
    private Vec3 pos;
    private Vec3 lastPos;
    private float yaw = 0f;
    private Mode mode = Mode.WALK;
    private Goal goal = Goal.PATROL;
    private int pi = 0;
    private int timer = 0;
    private int lingerTicks = 0;
    private int watchSeat = -1;

    Teacher(ServerLevel level, Room room, Difficulty diff, int seats) {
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
        m.setCustomName(Component.literal("Guru (" + diff.label + ")"));
        m.setCustomNameVisible(true);
        level.addFreshEntity(m);
        entity = m;
        startPatrol();
        return true;
    }

    void remove() {
        if (entity != null) entity.discard();
        entity = null;
    }

    /** Seat yang sedang diawasi guru (diam di belakangnya), atau -1. */
    int waitingAt() { return mode == Mode.WAIT ? watchSeat : -1; }

    boolean canInterrupt() { return goal == Goal.PATROL; }

    /** Guru menuju lorong di belakang seat tertentu lalu diam sebentar. */
    void investigate(int seat, int linger) {
        goal = Goal.INVESTIGATE;
        lingerTicks = linger;
        watchSeat = seat;
        mode = Mode.WALK;
        route.clear();
        route.add(lastPos);
        route.addAll(room.route(lastPos, room.aislePos(seat)));
    }

    /** Apakah guru bisa melihat titik ini (jarak, sudut pandang, dan tidak terhalang blok)? */
    boolean canSee(Vec3 target) {
        if (entity == null) return false;
        Vec3 eye = pos.add(0, 1.6, 0);
        double dx = target.x - eye.x, dy = target.y - eye.y, dz = target.z - eye.z;
        double hd = Math.sqrt(dx * dx + dz * dz);
        if (Math.sqrt(hd * hd + dy * dy) > diff.range) return false;
        if (hd > 0.3) {
            double fx = -Math.sin(Math.toRadians(yaw)), fz = Math.cos(Math.toRadians(yaw));
            double dot = (fx * dx + fz * dz) / hd;
            double ang = Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, dot))));
            if (ang > diff.halfFov) return false;
        }
        ClipContext ctx = new ClipContext(eye, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity);
        return level.clip(ctx).getType() == HitResult.Type.MISS;
    }

    void tick() {
        if (entity == null) return;
        if (mode == Mode.WALK) walk();
        else waitStep();
        entity.setPos(pos.x, pos.y, pos.z);
        entity.setYRot(yaw);
        entity.setXRot(0f);
        entity.setYHeadRot(yaw);
        entity.setYBodyRot(yaw);
    }

    private void startPatrol() {
        goal = Goal.PATROL;
        mode = Mode.WALK;
        route.clear();
        route.addAll(room.route(lastPos, patrol.get(pi).pos()));
    }

    private void walk() {
        Vec3 t = route.peek();
        if (t == null) { arrive(); return; }
        double dx = t.x - pos.x, dz = t.z - pos.z;
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d > 1e-6) yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        if (d <= diff.speed) {
            pos = new Vec3(t.x, pos.y, t.z);
            lastPos = pos;
            route.poll();
            if (route.isEmpty()) arrive();
        } else {
            pos = new Vec3(pos.x + dx / d * diff.speed, pos.y, pos.z + dz / d * diff.speed);
        }
    }

    private void arrive() {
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
