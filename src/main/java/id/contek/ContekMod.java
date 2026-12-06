package id.contek;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ContekMod implements ModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("contek");

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            dispatcher.register(Commands.literal("contek")
                .then(Commands.literal("buat").executes(c -> Game.cmdCreate(c.getSource())))
                .then(Commands.literal("gabung").executes(c -> Game.cmdJoin(c.getSource())))
                .then(Commands.literal("mulai").executes(c -> Game.cmdStart(c.getSource())))
                .then(Commands.literal("batal").executes(c -> Game.cmdCancel(c.getSource())))
                .then(Commands.literal("posisi").executes(c -> Game.cmdPos(c.getSource())))
                .then(Commands.literal("atur")
                    .then(Commands.argument("nama", StringArgumentType.word())
                        .then(Commands.argument("nilai", DoubleArgumentType.doubleArg())
                            .executes(c -> Game.cmdTune(c.getSource(),
                                StringArgumentType.getString(c, "nama"),
                                DoubleArgumentType.getDouble(c, "nilai"))))))
                .then(Commands.literal("bantuan").executes(c -> Game.cmdHelp(c.getSource())))
                .executes(c -> Game.cmdHelp(c.getSource()))));

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            Game g = Game.INSTANCE;
            if (g == null) return;
            g.tick();
            if (g.dead) Game.INSTANCE = null;
        });

        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (world.isClientSide() || hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
            Game g = Game.INSTANCE;
            if (g == null) return InteractionResult.PASS;
            ItemStack st = sp.getItemInHand(hand);
            return g.onUse(sp, st) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        });

        LOG.info("Jangan Ketahuan Mencontek dimuat.");
    }
}
