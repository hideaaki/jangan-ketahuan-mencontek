package id.contek;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Properti kelas (meja, kursi, papan tulis) dibuat dari entity display lewat command,
 * dan kursi punya "tempat duduk" tak terlihat supaya pemain terpaksa duduk.
 * Semua posisi bisa disetel langsung di game dengan /contek atur <nama> <nilai>.
 */
final class Props {
    private Props() {}

    // ---- nilai yang bisa disetel (lihat /contek posisi) ----
    static double seatY = 0.6;      // tinggi tempat duduk dari lantai
    static double standYaw = 180;   // arah hadap tempat duduk (180 = menghadap meja/utara)
    static double chairYaw = 0;     // arah kursi (kalau sandaran salah sisi, coba 180)
    static double chairDx = 0;      // geser kursi ke samping (x)
    static double chairDz = 0;      // geser kursi maju/mundur (z)
    static double deskDx = 0;       // geser meja ke samping (x)
    static double deskDz = -0.35;   // geser meja maju/mundur (negatif = menjauh dari murid)
    static double deskYaw = 0;      // arah meja

    static boolean set(String name, double v) {
        switch (name) {
            case "tinggi_duduk" -> seatY = v;
            case "arah_duduk" -> standYaw = v;
            case "arah_kursi" -> chairYaw = v;
            case "kursi_x" -> chairDx = v;
            case "kursi_z" -> chairDz = v;
            case "meja_x" -> deskDx = v;
            case "meja_z" -> deskDz = v;
            case "arah_meja" -> deskYaw = v;
            default -> { return false; }
        }
        return true;
    }

    static String dump() {
        return "tinggi_duduk=" + seatY + "  arah_duduk=" + standYaw + "  arah_kursi=" + chairYaw
            + "  kursi_x=" + chairDx + "  kursi_z=" + chairDz
            + "  meja_x=" + deskDx + "  meja_z=" + deskDz + "  arah_meja=" + deskYaw;
    }

    private static String modelItem(String kind) {
        if (Game.USE_CUSTOM_MODELS) {
            return "{id:\"minecraft:paper\",count:1,components:{\"minecraft:item_model\":\"contek:" + kind + "\"}}";
        }
        String vanilla = kind.equals("chair") ? "minecraft:oak_stairs" : "minecraft:crafting_table";
        return "{id:\"" + vanilla + "\",count:1}";
    }

    private static void displayItem(MinecraftServer s, String kind, double x, double y, double z, double yaw) {
        Fx.runLogged(s, "summon minecraft:item_display " + Fx.n(x) + " " + Fx.n(y) + " " + Fx.n(z)
            + " {Tags:[\"contek_prop\"],item_display:\"none\",Rotation:[" + Fx.n(yaw) + "f,0f],item:" + modelItem(kind) + "}");
    }

    static void spawn(MinecraftServer s, Room room, int seats) {
        clear(s);
        double floor = room.floorY();
        for (int seat = 0; seat < seats; seat++) {
            int c = seat % room.cols, r = seat / room.cols;
            double dx = room.ox + c * 3 + 0.5;
            double dz = room.oz + r * 3 + 0.5;
            displayItem(s, "desk", dx + deskDx, floor + 0.5, dz + deskDz, deskYaw);

            Vec3 sp = room.seatPos(seat);
            displayItem(s, "chair", sp.x + chairDx, floor + 0.5, sp.z + chairDz, chairYaw);
            Fx.runLogged(s, "summon minecraft:armor_stand " + Fx.n(sp.x) + " " + Fx.n(floor + seatY) + " " + Fx.n(sp.z)
                + " {Tags:[\"contek_prop\",\"contek_seat_" + seat + "\"],Invisible:1b,NoGravity:1b,Marker:1b,Silent:1b,"
                + "Invulnerable:1b,Rotation:[" + Fx.n(standYaw) + "f,0f]}");
        }
        // papan tulis di dinding depan
        double bx = (room.minX + room.maxX + 1) / 2.0;
        Fx.runLogged(s, "summon minecraft:text_display " + Fx.n(bx) + " " + Fx.n(room.oy + 3.3) + " " + Fx.n(room.minZ + 0.1)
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
