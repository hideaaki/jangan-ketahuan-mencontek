package id.contek;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.ItemLore;

/**
 * Item ujian dikenali dari jenis + nama (tanpa NBT). Tampilan 3D-nya datang dari
 * komponen item_model yang diberikan lewat command give.
 */
final class ExamItems {
    private ExamItems() {}

    static final String SHEET_PREFIX = "Kertas Jawaban: ";
    static final String PHONE_NAME = "HP";
    static final String WHISTLE_NAME = "Peluit";

    static Component txt(String s, ChatFormatting color) {
        return Component.literal(s).setStyle(Style.EMPTY.withItalic(false).withColor(color));
    }

    private static ItemStack named(Item item, String name, ChatFormatting color, String... lore) {
        ItemStack st = new ItemStack(item);
        st.set(DataComponents.CUSTOM_NAME, txt(name, color));
        if (lore.length > 0) {
            List<Component> l = new ArrayList<>();
            for (String s : lore) l.add(txt(s, ChatFormatting.GRAY));
            st.set(DataComponents.LORE, new ItemLore(l));
        }
        return st;
    }

    // ---- item yang dibagikan (model 3D lewat custom_model_data + pack) ----
    // 12 = kertas LJK, 13 = HP, 14 = peluit. Tanpa pack tampil sebagai kertas / pecahan kristal / nugget biasa.

    static ItemStack sheet(String owner) {
        ItemStack st = named(Items.PAPER, SHEET_PREFIX + owner, ChatFormatting.WHITE,
            "Klik kanan untuk membuka.", "Tekan Q untuk melempar ke teman.");
        return withModel(st, 12);
    }

    static ItemStack phone() {
        ItemStack st = named(Items.AMETHYST_SHARD, PHONE_NAME, ChatFormatting.AQUA,
            "Klik kanan: foto soal lalu cari jawaban (~5 detik).",
            "Tiap foto membuka 2 jawaban.", "Jangan dipakai di depan guru!");
        return withModel(st, 13);
    }

    static ItemStack whistle() {
        ItemStack st = named(Items.GOLD_NUGGET, WHISTLE_NAME, ChatFormatting.YELLOW,
            "Klik kanan: bersiul memancing guru.", "Hati-hati, kamu yang jadi sasaran curiga.");
        return withModel(st, 14);
    }

    static void giveSheet(MinecraftServer s, ServerPlayer p, String owner) { p.getInventory().add(sheet(owner)); }
    static void givePhone(MinecraftServer s, ServerPlayer p) { p.getInventory().add(phone()); }
    static void giveWhistle(MinecraftServer s, ServerPlayer p) { p.getInventory().add(whistle()); }

    // ---- item GUI ----

    static ItemStack filler() {
        return named(Items.GRAY_STAINED_GLASS_PANE, " ", ChatFormatting.GRAY);
    }

    static ItemStack button(Item item, String name, ChatFormatting color, String... lore) {
        return named(item, name, color, lore);
    }

    // ---- pengenal ----

    private static String nameOf(ItemStack s) {
        return s.getHoverName().getString();
    }

    static boolean isPhone(ItemStack s) {
        return !s.isEmpty() && s.is(Items.AMETHYST_SHARD) && nameOf(s).equals(PHONE_NAME);
    }

    static boolean isWhistle(ItemStack s) {
        return !s.isEmpty() && s.is(Items.GOLD_NUGGET) && nameOf(s).equals(WHISTLE_NAME);
    }

    /** Nama pemilik kertas, atau null kalau bukan kertas jawaban. */
    static String sheetOwner(ItemStack s) {
        if (s.isEmpty() || !s.is(Items.PAPER)) return null;
        String n = nameOf(s);
        return n.startsWith(SHEET_PREFIX) ? n.substring(SHEET_PREFIX.length()) : null;
    }

    static boolean isExamItem(ItemStack s) {
        return isPhone(s) || isWhistle(s) || sheetOwner(s) != null;
    }

    // ---- item LJK (butuh pack/mod untuk gambar gelembung; tanpa itu tampil sebagai kertas biasa) ----

    static final String LETTERS = "ABCDE";

    private static ItemStack withModel(ItemStack st, int value) {
        st.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of((float) value), List.of(), List.of(), List.of()));
        return st;
    }

    /** Satu gelembung jawaban (a-e). filled = sudah diarsir. glint = jawaban benar yang dibocorkan HP. */
    static ItemStack bubble(int letter, boolean filled, int number, boolean glint, boolean editable) {
        ItemStack st = new ItemStack(Items.PAPER);
        withModel(st, (filled ? 6 : 1) + letter);
        char L = LETTERS.charAt(letter);
        st.set(DataComponents.CUSTOM_NAME, txt("No. " + number + "  -  " + L, filled ? ChatFormatting.WHITE : ChatFormatting.GRAY));
        List<Component> lore = new ArrayList<>();
        if (glint) lore.add(txt("HP: ini jawabannya!", ChatFormatting.GREEN));
        lore.add(txt(editable ? (filled ? "Klik lagi untuk menghapus arsiran." : "Klik untuk mengarsir.") : "Hanya bisa dilihat.", ChatFormatting.DARK_GRAY));
        if (editable) lore.add(txt("Atau arahkan kursor lalu tekan angka 1-5 (a-e).", ChatFormatting.DARK_GRAY));
        st.set(DataComponents.LORE, new ItemLore(lore));
        if (glint) st.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return st;
    }

    /** Kotak nomor di kiri tiap baris (angka = jumlah item). */
    static ItemStack numTile(int number, int answer, boolean hinted, int hintLetter) {
        ItemStack st = new ItemStack(Items.PAPER, number);
        withModel(st, 11);
        st.set(DataComponents.CUSTOM_NAME, txt("Nomor " + number, ChatFormatting.YELLOW));
        List<Component> lore = new ArrayList<>();
        lore.add(txt("Jawaban: " + (answer >= 0 ? String.valueOf(LETTERS.charAt(answer)) : "(kosong)"),
            answer >= 0 ? ChatFormatting.GREEN : ChatFormatting.RED));
        if (hinted) lore.add(txt("HP: jawabannya " + LETTERS.charAt(hintLetter), ChatFormatting.GREEN));
        st.set(DataComponents.LORE, new ItemLore(lore));
        return st;
    }

    static ItemStack darkFiller() {
        return named(Items.BLACK_STAINED_GLASS_PANE, " ", ChatFormatting.GRAY);
    }

    static ItemStack info(Item item, int count, String name, ChatFormatting color, String... lore) {
        ItemStack st = named(item, name, color, lore);
        st.setCount(Math.max(1, Math.min(64, count)));
        return st;
    }
}
