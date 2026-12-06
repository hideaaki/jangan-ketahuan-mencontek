package id.contek;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Properti kelas (meja, kursi, papan tulis) dibuat dari entity display lewat command,
 * dan kursi juga punya "tempat duduk" tak terlihat supaya pemain terpaksa duduk.
 */
final class Props {
    private Props() {}

    /** Tinggi tempat duduk tak terlihat dari lantai. Kalau posisi duduk terlalu tinggi/rendah, ubah ini. */
    static final double SEAT_STAND_Y = 0.6;
    /** Arah kursi. Kalau sandaran kursi ternyata menghadap ke depan (bukan ke belakang murid), ganti jadi 180f. */
    static final float CHAIR_YAW = 0f;

    private static String modelItem(String kind) {
        if (Game.USE_CUSTOM_MODELS) {
            return "{id:\"minecraft:paper\",count:1,components:{\"minecraft:item_model\":\"contek:" + kind + "\"}}";
        }
        String vanilla = kind.equals("chair") ? "minecraft:oak_stairs" : "minecraft:crafting_table";
        return "{id:\"" + vanilla + "\",count:1}";
    }

    private static void displayItem(MinecraftServer s, String kind, double x, double y, double z, float yaw) {
        Fx.run(s, "summon minecraft:item_display " + Fx.n(x) + " " + Fx.n(y) + " " + Fx.n(z)
            + " {Tags:[\"contek_prop\"],item_display:\"none\",Rotation:[" + Fx.n(yaw) + "f,0f],item:" + modelItem(kind) + "}");
    }

    static void spawn(MinecraftServer s, Room room, int seats) {
        clear(s);
        double floor = room.floorY();
        for (int seat = 0; seat < seats; seat++) {
            int c = seat % room.cols, r = seat / room.cols;
            double dx = room.ox + c * 3 + 0.5;
            double dz = room.oz + r * 3 + 0.5;
            displayItem(s, "desk", dx, floor + 0.5, dz, 0f);

            Vec3 sp = room.seatPos(seat);
            displayItem(s, "chair", sp.x, floor + 0.5, sp.z, CHAIR_YAW);
            Fx.run(s, "summon minecraft:armor_stand " + Fx.n(sp.x) + " " + Fx.n(floor + SEAT_STAND_Y) + " " + Fx.n(sp.z)
                + " {Tags:[\"contek_prop\",\"contek_seat_" + seat + "\"],Invisible:1b,NoGravity:1b,Marker:1b,Silent:1b,Invulnerable:1b}");
        }
        // papan tulis di dinding depan
        double bx = (room.minX + room.maxX + 1) / 2.0;
        Fx.run(s, "summon minecraft:text_display " + Fx.n(bx) + " " + Fx.n(room.oy + 3.3) + " " + Fx.n(room.minZ + 0.1)
            + " {Tags:[\"contek_prop\",\"contek_board\"],billboard:\"fixed\",background:1073741824,line_width:220,"
            + "text:{text:\"UJIAN\",color:\"white\"},"
            + "transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[1.6f,1.6f,1.6f]}}");
    }

    static void clear(MinecraftServer s) {
        Fx.run(s, "kill @e[tag=contek_prop]");
    }

    static void board(MinecraftServer s, String text) {
        Fx.run(s, "data modify entity @e[type=minecraft:text_display,tag=contek_board,limit=1] text set value {text:\""
            + Fx.clean(text).replace("\n", "\\n") + "\",color:\"white\"}");
    }

    static void mount(MinecraftServer s, ServerPlayer p, int seat) {
        Fx.run(s, "ride " + p.getStringUUID() + " mount @e[type=minecraft:armor_stand,tag=contek_seat_" + seat + ",limit=1]");
    }

    static void dismount(MinecraftServer s, ServerPlayer p) {
        Fx.run(s, "ride " + p.getStringUUID() + " dismount");
    }
}
