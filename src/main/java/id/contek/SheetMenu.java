package id.contek;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.ChatFormatting;
import net.minecraft.world.item.Items;

/** Kertas jawaban = GUI peti vanilla (6 baris) murni di server. Satu slot = satu soal. */
final class SheetMenu extends ChestMenu {
    private final Game game;
    private final PlayerState owner;
    private final PlayerState viewer;
    private final boolean ownerView;
    private final SimpleContainer box;

    private SheetMenu(int id, Inventory inv, SimpleContainer box, Game game, PlayerState owner, PlayerState viewer) {
        super(MenuType.GENERIC_9x6, id, inv, box, 6);
        this.box = box;
        this.game = game;
        this.owner = owner;
        this.viewer = viewer;
        this.ownerView = owner == viewer;
        for (int i = 0; i < 54; i++) box.setItem(i, slotItem(i));
    }

    static void open(ServerPlayer sp, Game game, PlayerState owner, PlayerState viewer) {
        SimpleContainer box = new SimpleContainer(54);
        boolean own = owner == viewer;
        Component title = Component.literal(own ? "Kertas Jawabanmu" : "Kertas milik " + owner.name);
        sp.openMenu(new SimpleMenuProvider((id, inv, p) -> new SheetMenu(id, inv, box, game, owner, viewer), title));
    }

    private boolean editable() {
        return ownerView && !owner.submitted && !owner.expelled;
    }

    private net.minecraft.world.item.ItemStack slotItem(int i) {
        int n = game.questions.size();
        if (i < n) {
            return ExamItems.questionItem(game.questions.get(i), i, owner.answers[i], ownerView && owner.hinted[i], editable());
        }
        if (i == 53 && editable()) {
            return ExamItems.button(Items.EMERALD, "KUMPULKAN KERTAS", ChatFormatting.GREEN,
                "Klik untuk mengumpulkan.", "Tidak bisa dibatalkan!");
        }
        if (i == 52 && !ownerView) {
            return ExamItems.button(Items.HOPPER, "Salin semua jawaban ini ke kertasmu", ChatFormatting.GOLD,
                "Hanya soal yang sudah terisi.");
        }
        return ExamItems.filler();
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        // Semua klik dibatalkan kecuali klik biasa pada slot GUI.
        if (clickType != ClickType.PICKUP) return;
        if (slotId < 0 || slotId >= 54) return;
        if (!(player instanceof ServerPlayer sp)) return;
        if (Game.INSTANCE != game || game.phase != Game.Phase.EXAM) {
            sp.closeContainer();
            return;
        }
        int n = game.questions.size();
        if (slotId < n && editable()) {
            int cur = owner.answers[slotId];
            if (button == 0) cur = (cur + 1) > 3 ? -1 : cur + 1;
            else cur = (cur - 1) < -1 ? 3 : cur - 1;
            owner.answers[slotId] = cur;
            box.setItem(slotId, slotItem(slotId));
        } else if (slotId == 53 && editable()) {
            game.submit(owner);
            sp.closeContainer();
            return;
        } else if (slotId == 52 && !ownerView && !viewer.submitted && !viewer.expelled) {
            int copied = 0;
            for (int i = 0; i < n; i++) {
                if (owner.answers[i] != -1 && viewer.answers[i] != owner.answers[i]) {
                    viewer.answers[i] = owner.answers[i];
                    copied++;
                }
            }
            sp.sendSystemMessage(Component.literal("[Ujian] " + copied + " jawaban disalin ke kertasmu."));
        }
        broadcastChanges();
    }
}
