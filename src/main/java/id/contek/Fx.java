package id.contek;

import java.util.Locale;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Efek lewat command vanilla (suara, title, teleport) supaya tidak bergantung pada API yang sering berubah. */
final class Fx {
    private Fx() {}

    static void run(MinecraftServer s, String cmd) {
        try {
            s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), cmd);
        } catch (Exception e) {
            ContekMod.LOG.warn("Command gagal: {}", cmd, e);
        }
    }

    static String n(double d) {
        return String.format(Locale.ROOT, "%.2f", d);
    }

    static void tp(MinecraftServer s, ServerPlayer p, Vec3 v, float yaw, float pitch) {
        run(s, "execute as " + p.getStringUUID() + " at @s run tp @s "
            + n(v.x) + " " + n(v.y) + " " + n(v.z) + " " + n(yaw) + " " + n(pitch));
    }

    static void sound(MinecraftServer s, String id, Vec3 at, float vol, float pitch) {
        run(s, "playsound " + id + " master @a " + n(at.x) + " " + n(at.y) + " " + n(at.z) + " " + n(vol) + " " + n(pitch));
    }

    static void soundTo(MinecraftServer s, ServerPlayer p, String id, float vol, float pitch) {
        run(s, "playsound " + id + " master " + p.getStringUUID() + " ~ ~ ~ " + n(vol) + " " + n(pitch));
    }

    static void title(MinecraftServer s, ServerPlayer p, String title, String sub, String color) {
        String u = p.getStringUUID();
        run(s, "title " + u + " subtitle {\"text\":\"" + clean(sub) + "\",\"color\":\"yellow\"}");
        run(s, "title " + u + " title {\"text\":\"" + clean(title) + "\",\"color\":\"" + color + "\"}");
    }

    private static String clean(String t) {
        return t.replace("\"", "'").replace("\\", "");
    }
}
