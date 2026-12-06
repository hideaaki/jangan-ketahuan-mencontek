package id.contek;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

/** Semua item ujian dikenali dari nama (tanpa NBT), jadi aman lintas versi. */
final class ExamItems {
    private ExamItems() {}

    static final String SHEET_PREFIX = "Kertas Jawaban: ";
    static final String PHONE_NAME = "HP";
    static final String WHISTLE_NAME = "Peluit";
    private static final String LETTERS = "ABCD";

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

    static ItemStack sheet(String owner) {
        return named(Items.PAPER, SHEET_PREFIX + owner, ChatFormatting.WHITE,
            "Klik kanan untuk membuka.", "Tekan Q untuk melempar ke teman.");
    }

    static ItemStack phone() {
        return named(Items.CLOCK, PHONE_NAME, ChatFormatting.AQUA,
            "Klik kanan: foto soal, cari jawaban (~5 detik).", "Tiap foto membuka 2 jawaban.", "Jangan dipakai di depan guru!");
    }

    static ItemStack whistle() {
        return named(Items.GOLD_NUGGET, WHISTLE_NAME, ChatFormatting.YELLOW,
            "Klik kanan: bersiul memancing guru.", "Hati-hati, kamu yang jadi sasaran curiga.");
    }

    static ItemStack filler() {
        return named(Items.GRAY_STAINED_GLASS_PANE, " ", ChatFormatting.GRAY);
    }

    static ItemStack button(Item item, String name, ChatFormatting color, String... lore) {
        return named(item, name, color, lore);
    }

    private static String nameOf(ItemStack s) {
        return s.getHoverName().getString();
    }

    static boolean isPhone(ItemStack s) {
        return !s.isEmpty() && s.is(Items.CLOCK) && nameOf(s).equals(PHONE_NAME);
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

    static ItemStack questionItem(Question q, int idx, int ans, boolean hinted, boolean editable) {
        ItemStack st = new ItemStack(ans >= 0 ? Items.WRITABLE_BOOK : Items.PAPER);
        String mark = ans >= 0 ? LETTERS.substring(ans, ans + 1) : "-";
        Component name = txt("No. " + (idx + 1) + "   Jawaban: ", ChatFormatting.YELLOW).copy()
            .append(txt(mark, ans >= 0 ? ChatFormatting.GREEN : ChatFormatting.RED));
        st.set(DataComponents.CUSTOM_NAME, name);

        List<Component> lore = new ArrayList<>();
        lore.add(txt(q.text(), ChatFormatting.WHITE));
        lore.add(txt(" ", ChatFormatting.GRAY));
        for (int i = 0; i < q.options().length; i++) {
            lore.add(txt(LETTERS.charAt(i) + ". " + q.options()[i], i == ans ? ChatFormatting.AQUA : ChatFormatting.GRAY));
        }
        if (hinted) {
            lore.add(txt(" ", ChatFormatting.GRAY));
            lore.add(txt("HP: jawabannya " + LETTERS.charAt(q.answer()), ChatFormatting.GREEN));
        }
        if (editable) {
            lore.add(txt(" ", ChatFormatting.GRAY));
            lore.add(txt("Klik kiri: pilihan berikut | Klik kanan: sebelumnya", ChatFormatting.DARK_GRAY));
        }
        st.set(DataComponents.LORE, new ItemLore(lore));
        return st;
    }
}
