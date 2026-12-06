package id.contek;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Lembar Jawaban Pilihan Ganda (LJK) sebagai GUI peti vanilla di server.
 * Satu baris = satu nomor: [nomor] (a) (b) (c) (d) (e). 6 nomor per halaman,
 * kolom kanan berisi Nama / Studi / Tanda Tangan dan tombol halaman + kumpul.
 */
final class SheetMenu extends ChestMenu {
    static final int PER_PAGE = 6;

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
        clampPage();
        fill();
    }

    static void open(ServerPlayer sp, Game game, PlayerState owner, PlayerState viewer) {
        SimpleContainer box = new SimpleContainer(54);
        boolean own = owner == viewer;
        Component title = Component.literal(own ? "LEMBAR JAWABAN PILIHAN GANDA" : "LJK milik " + owner.name)
            .withStyle(ChatFormatting.BOLD);
        Fx.soundTo(game.server, sp, "minecraft:item.book.page_turn", 0.8f, 1.0f);
        sp.openMenu(new SimpleMenuProvider((id, inv, p) -> new SheetMenu(id, inv, box, game, owner, viewer), title));
    }

    private int pages() { return Math.max(1, (game.total + PER_PAGE - 1) / PER_PAGE); }

    private void clampPage() { viewer.page = Math.max(0, Math.min(pages() - 1, viewer.page)); }

    private boolean editable() { return ownerView && !owner.submitted && !owner.expelled; }

    private int answered() {
        int c = 0;
        for (int a : owner.answers) if (a >= 0) c++;
        return c;
    }

    private void fill() {
        for (int i = 0; i < 54; i++) box.setItem(i, slotItem(i));
    }

    private ItemStack slotItem(int i) {
        int row = i / 9, col = i % 9;
        int q = viewer.page * PER_PAGE + row;

        if (col <= 5) {
            if (q >= game.total) return ExamItems.filler();
            boolean hinted = ownerView && owner.hinted[q];
            if (col == 0) return ExamItems.numTile(q + 1, owner.answers[q], hinted, game.key[q]);
            int k = col - 1;
            boolean glint = hinted && game.key[q] == k;
            return ExamItems.bubble(k, owner.answers[q] == k, q + 1, glint, editable());
        }
        if (col == 6) return ExamItems.darkFiller();

        // kolom kanan: kepala LJK + tombol
        if (col == 7) {
            switch (row) {
                case 0: return ExamItems.info(Items.NAME_TAG, 1, "Nama: " + owner.name, ChatFormatting.WHITE);
                case 1: return ExamItems.info(Items.PAPER, viewer.page + 1, "Halaman " + (viewer.page + 1) + "/" + pages(), ChatFormatting.YELLOW);
                case 2: return ExamItems.info(Items.ARROW, 1, "< Halaman sebelumnya", ChatFormatting.AQUA, "Klik kiri: -1  |  Klik kanan: -3");
                case 3: return ExamItems.info(Items.WRITABLE_BOOK, 1, "Terjawab: " + answered() + "/" + game.total, ChatFormatting.GREEN);
                default: return ExamItems.filler();
            }
        }
        switch (row) {
            case 0: return ExamItems.info(Items.BOOK, 1, "Studi: " + game.subject, ChatFormatting.WHITE);
            case 1: return ExamItems.info(Items.FEATHER, 1, "Tanda Tangan", ChatFormatting.WHITE,
                owner.name, "Ditandatangani saat dikumpulkan.");
            case 2: return ExamItems.info(Items.ARROW, 1, "Halaman berikutnya >", ChatFormatting.AQUA, "Klik kiri: +1  |  Klik kanan: +3");
            case 3:
                if (editable()) return ExamItems.info(Items.EMERALD, 1, "KUMPULKAN KERTAS", ChatFormatting.GREEN,
                    "Klik untuk mengumpulkan.", "Tidak bisa dibatalkan!");
                if (!ownerView) return ExamItems.info(Items.HOPPER, 1, "Salin SEMUA jawaban ke kertasmu", ChatFormatting.GOLD,
                    "Hanya nomor yang sudah terisi.");
                return ExamItems.filler();
            case 4:
                if (!ownerView) return ExamItems.info(Items.HOPPER, 1, "Salin halaman ini saja", ChatFormatting.GOLD);
                return ExamItems.filler();
            default: return ExamItems.filler();
        }
    }

    private void scratch(ServerPlayer sp) {
        Fx.soundTo(game.server, sp, "minecraft:block.sand.step", 0.7f, 1.7f);
    }

    private void turn(ServerPlayer sp, int delta) {
        int old = viewer.page;
        viewer.page += delta;
        clampPage();
        if (viewer.page != old) Fx.soundTo(game.server, sp, "minecraft:item.book.page_turn", 0.8f, 1.1f);
    }

    private void copy(ServerPlayer sp, int from, int to) {
        int copied = 0;
        for (int i = from; i < Math.min(to, game.total); i++) {
            if (owner.answers[i] != -1 && viewer.answers[i] != owner.answers[i]) {
                viewer.answers[i] = owner.answers[i];
                copied++;
            }
        }
        scratch(sp);
        sp.sendSystemMessage(Component.literal("[Ujian] " + copied + " jawaban disalin ke kertasmu."));
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (slotId < 0 || slotId >= 54) return;
        if (!(player instanceof ServerPlayer sp)) return;
        if (Game.INSTANCE != game || game.phase != Game.Phase.EXAM) {
            sp.closeContainer();
            return;
        }
        int row = slotId / 9, col = slotId % 9;
        int q = viewer.page * PER_PAGE + row;

        if (col <= 5 && row < PER_PAGE) {
            if (q >= game.total || !editable()) return;
            if (clickType == ClickType.SWAP) {
                // arahkan kursor ke baris lalu tekan 1-5 = a-e, tombol lain = hapus
                owner.answers[q] = (button >= 0 && button <= 4) ? button : -1;
                scratch(sp);
            } else if (clickType == ClickType.PICKUP && col >= 1) {
                int k = col - 1;
                owner.answers[q] = owner.answers[q] == k ? -1 : k;
                scratch(sp);
            } else {
                return;
            }
        } else if (clickType == ClickType.PICKUP && col >= 7) {
            if (col == 7 && row == 2) turn(sp, button == 1 ? -3 : -1);
            else if (col == 8 && row == 2) turn(sp, button == 1 ? 3 : 1);
            else if (col == 8 && row == 3 && editable()) {
                game.submit(owner);
                sp.closeContainer();
                return;
            } else if (col == 8 && row == 3 && !ownerView && !viewer.submitted && !viewer.expelled) {
                copy(sp, 0, game.total);
            } else if (col == 8 && row == 4 && !ownerView && !viewer.submitted && !viewer.expelled) {
                copy(sp, viewer.page * PER_PAGE, (viewer.page + 1) * PER_PAGE);
            } else {
                return;
            }
        } else {
            return;
        }
        fill();
        broadcastChanges();
    }
}
