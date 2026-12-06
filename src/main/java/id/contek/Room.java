package id.contek;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Ruang ujian yang dibangun otomatis di langit (y=oy).
 * Tiap baris: meja (z), murid (z+1), lorong guru (z+2). Koridor di kiri & kanan.
 */
final class Room {
    final ServerLevel level;
    final int ox, oy, oz, cols, rows, seats;
    private final int minX, maxX, minZ, maxZ;

    Room(ServerLevel level, int ox, int oy, int oz, int seats) {
        this.level = level;
        this.ox = ox;
        this.oy = oy;
        this.oz = oz;
        this.seats = seats;
        this.cols = Math.min(4, Math.max(1, seats));
        this.rows = (seats + cols - 1) / cols;
        this.minX = ox - 3;
        this.maxX = ox + (cols - 1) * 3 + 3;
        this.minZ = oz - 1;
        this.maxZ = oz + (rows - 1) * 3 + 3;
    }

    double corrL() { return ox - 2 + 0.5; }
    double corrR() { return ox + (cols - 1) * 3 + 2 + 0.5; }
    double aisleZ(int r) { return oz + r * 3 + 2 + 0.5; }
    double floorY() { return oy + 1; }

    Vec3 seatPos(int s) {
        int c = s % cols, r = s / cols;
        return new Vec3(ox + c * 3 + 0.5, floorY(), oz + r * 3 + 1 + 0.5);
    }

    Vec3 aislePos(int s) {
        int c = s % cols, r = s / cols;
        return new Vec3(ox + c * 3 + 0.5, floorY(), aisleZ(r));
    }

    AABB bounds() {
        return new AABB(minX - 1, oy, minZ - 1, maxX + 2, oy + 6, maxZ + 2);
    }

    private static boolean near(double a, double b) { return Math.abs(a - b) < 0.01; }

    private boolean inCorridor(Vec3 v) { return near(v.x, corrL()) || near(v.x, corrR()); }

    /** Rute sumbu-sejajar lewat lorong/koridor supaya guru tidak menembus meja. */
    List<Vec3> route(Vec3 from, Vec3 to) {
        List<Vec3> out = new ArrayList<>();
        double y = floorY();
        if (inCorridor(from)) {
            if (!near(from.z, to.z)) out.add(new Vec3(from.x, y, to.z));
            if (!near(from.x, to.x)) out.add(to);
            if (out.isEmpty()) out.add(to);
        } else {
            if (near(from.z, to.z)) {
                out.add(to);
            } else {
                double cx = Math.abs(from.x - corrL()) <= Math.abs(from.x - corrR()) ? corrL() : corrR();
                out.add(new Vec3(cx, y, from.z));
                out.add(new Vec3(cx, y, to.z));
                out.add(to);
            }
        }
        return out;
    }

    void build() { fill(false); }
    void clear() { fill(true); }

    private void fill(boolean erase) {
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState floor = Blocks.POLISHED_ANDESITE.defaultBlockState();
        BlockState wall = Blocks.BIRCH_PLANKS.defaultBlockState();
        BlockState ceil = Blocks.WHITE_CONCRETE.defaultBlockState();
        BlockState lamp = Blocks.SEA_LANTERN.defaultBlockState();
        for (int x = minX - 1; x <= maxX + 1; x++) {
            for (int z = minZ - 1; z <= maxZ + 1; z++) {
                boolean isWall = x == minX - 1 || x == maxX + 1 || z == minZ - 1 || z == maxZ + 1;
                for (int y = oy; y <= oy + 5; y++) {
                    BlockState s;
                    if (erase) s = air;
                    else if (y == oy) s = floor;
                    else if (y == oy + 5) s = ((x - minX) % 4 == 0 && (z - minZ) % 4 == 0) ? lamp : ceil;
                    else if (isWall) s = wall;
                    else s = air;
                    level.setBlock(new BlockPos(x, y, z), s, 2);
                }
            }
        }
        if (!erase) {
            BlockState desk = Blocks.OAK_SLAB.defaultBlockState();
            for (int s = 0; s < seats; s++) {
                int c = s % cols, r = s / cols;
                level.setBlock(new BlockPos(ox + c * 3, oy + 1, oz + r * 3), desk, 2);
            }
        }
    }
}
