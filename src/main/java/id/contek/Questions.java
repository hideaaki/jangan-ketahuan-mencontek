package id.contek;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

record Question(String text, String[] options, int answer) {}

/** Pembuat soal. Tiap ujian 45-50 soal, dibuat acak dari tabel / rumus. */
final class Questions {
    private Questions() {}

    static final String[] SUBJECTS = {"Matematika", "Geografi Indonesia", "Kimia (Unsur)", "Bahasa Inggris"};

    static List<Question> generate(int subject, Random r) {
        int count = 45 + r.nextInt(6); // 45..50
        return switch (subject) {
            case 0 -> math(count, r);
            case 1 -> fromPairs(GEO, count, r, "Ibu kota %s adalah ...?");
            case 2 -> fromPairs(ELEMENTS, count, r, "Unsur dengan lambang %s adalah ...?");
            default -> fromPairs(ENGLISH, count, r, "Arti kata '%s' adalah ...?");
        };
    }

    private static List<Question> math(int count, Random r) {
        List<Question> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int type = r.nextInt(4);
            int a, b, ans;
            String text;
            switch (type) {
                case 0 -> { a = r.nextInt(90) + 10; b = r.nextInt(90) + 10; ans = a + b; text = a + " + " + b + " = ...?"; }
                case 1 -> { a = r.nextInt(90) + 30; b = r.nextInt(a - 5) + 1; ans = a - b; text = a + " - " + b + " = ...?"; }
                case 2 -> { a = r.nextInt(11) + 2; b = r.nextInt(11) + 2; ans = a * b; text = a + " x " + b + " = ...?"; }
                default -> { b = r.nextInt(11) + 2; ans = r.nextInt(12) + 2; a = b * ans; text = a + " : " + b + " = ...?"; }
            }
            Set<Integer> used = new LinkedHashSet<>();
            used.add(ans);
            while (used.size() < 4) {
                int off = r.nextInt(10) + 1;
                if (r.nextBoolean()) off = -off;
                int d = ans + off;
                if (d >= 0) used.add(d);
            }
            List<String> opts = new ArrayList<>();
            for (int v : used) opts.add(String.valueOf(v));
            out.add(build(text, String.valueOf(ans), opts, r));
        }
        return out;
    }

    private static List<Question> fromPairs(String[][] table, int count, Random r, String template) {
        List<String[]> all = new ArrayList<>(Arrays.asList(table));
        Collections.shuffle(all, r);
        int n = Math.min(count, all.size());
        List<Question> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            String[] p = all.get(i);
            Set<String> used = new LinkedHashSet<>();
            used.add(p[1]);
            while (used.size() < 4) used.add(table[r.nextInt(table.length)][1]);
            out.add(build(String.format(template, p[0]), p[1], new ArrayList<>(used), r));
        }
        return out;
    }

    private static Question build(String text, String correct, List<String> options, Random r) {
        List<String> opts = new ArrayList<>(options);
        Collections.shuffle(opts, r);
        return new Question(text, opts.toArray(new String[0]), opts.indexOf(correct));
    }

    private static final String[][] GEO = {
        {"Provinsi Aceh", "Banda Aceh"}, {"Provinsi Sumatera Utara", "Medan"}, {"Provinsi Sumatera Barat", "Padang"},
        {"Provinsi Riau", "Pekanbaru"}, {"Provinsi Kepulauan Riau", "Tanjungpinang"}, {"Provinsi Jambi", "Jambi"},
        {"Provinsi Sumatera Selatan", "Palembang"}, {"Provinsi Bangka Belitung", "Pangkalpinang"},
        {"Provinsi Bengkulu", "Bengkulu"}, {"Provinsi Lampung", "Bandar Lampung"}, {"Provinsi DKI Jakarta", "Jakarta"},
        {"Provinsi Banten", "Serang"}, {"Provinsi Jawa Barat", "Bandung"}, {"Provinsi Jawa Tengah", "Semarang"},
        {"Provinsi DI Yogyakarta", "Yogyakarta"}, {"Provinsi Jawa Timur", "Surabaya"}, {"Provinsi Bali", "Denpasar"},
        {"Provinsi Nusa Tenggara Barat", "Mataram"}, {"Provinsi Nusa Tenggara Timur", "Kupang"},
        {"Provinsi Kalimantan Barat", "Pontianak"}, {"Provinsi Kalimantan Tengah", "Palangka Raya"},
        {"Provinsi Kalimantan Selatan", "Banjarmasin"}, {"Provinsi Kalimantan Timur", "Samarinda"},
        {"Provinsi Kalimantan Utara", "Tanjung Selor"}, {"Provinsi Sulawesi Utara", "Manado"},
        {"Provinsi Gorontalo", "Gorontalo"}, {"Provinsi Sulawesi Tengah", "Palu"}, {"Provinsi Sulawesi Barat", "Mamuju"},
        {"Provinsi Sulawesi Selatan", "Makassar"}, {"Provinsi Sulawesi Tenggara", "Kendari"},
        {"Provinsi Maluku", "Ambon"}, {"Provinsi Maluku Utara", "Sofifi"}, {"Provinsi Papua", "Jayapura"},
        {"Provinsi Papua Barat", "Manokwari"}, {"Provinsi Papua Barat Daya", "Sorong"},
        {"Provinsi Papua Selatan", "Merauke"}, {"Provinsi Papua Tengah", "Nabire"},
        {"Provinsi Papua Pegunungan", "Wamena"},
        {"Jepang", "Tokyo"}, {"Prancis", "Paris"}, {"Jerman", "Berlin"}, {"Italia", "Roma"}, {"Mesir", "Kairo"},
        {"Australia", "Canberra"}, {"Kanada", "Ottawa"}, {"Brasil", "Brasilia"}, {"Thailand", "Bangkok"},
        {"Korea Selatan", "Seoul"}, {"Turki", "Ankara"}, {"Spanyol", "Madrid"}
    };

    private static final String[][] ELEMENTS = {
        {"H", "Hidrogen"}, {"He", "Helium"}, {"Li", "Litium"}, {"Be", "Berilium"}, {"B", "Boron"},
        {"C", "Karbon"}, {"N", "Nitrogen"}, {"O", "Oksigen"}, {"F", "Fluor"}, {"Ne", "Neon"},
        {"Na", "Natrium"}, {"Mg", "Magnesium"}, {"Al", "Aluminium"}, {"Si", "Silikon"}, {"P", "Fosfor"},
        {"S", "Belerang"}, {"Cl", "Klorin"}, {"Ar", "Argon"}, {"K", "Kalium"}, {"Ca", "Kalsium"},
        {"Sc", "Skandium"}, {"Ti", "Titanium"}, {"V", "Vanadium"}, {"Cr", "Kromium"}, {"Mn", "Mangan"},
        {"Fe", "Besi"}, {"Co", "Kobalt"}, {"Ni", "Nikel"}, {"Cu", "Tembaga"}, {"Zn", "Seng"},
        {"Ga", "Galium"}, {"Ge", "Germanium"}, {"As", "Arsen"}, {"Se", "Selenium"}, {"Br", "Brom"},
        {"Kr", "Kripton"}, {"Rb", "Rubidium"}, {"Sr", "Stronsium"}, {"Ag", "Perak"}, {"Sn", "Timah"},
        {"I", "Iodium"}, {"Xe", "Xenon"}, {"Cs", "Sesium"}, {"Ba", "Barium"}, {"W", "Tungsten"},
        {"Pt", "Platina"}, {"Au", "Emas"}, {"Hg", "Raksa"}, {"Pb", "Timbal"}, {"U", "Uranium"}
    };

    private static final String[][] ENGLISH = {
        {"apple", "apel"}, {"book", "buku"}, {"chair", "kursi"}, {"window", "jendela"}, {"teacher", "guru"},
        {"student", "murid"}, {"house", "rumah"}, {"water", "air"}, {"fire", "api"}, {"tree", "pohon"},
        {"river", "sungai"}, {"mountain", "gunung"}, {"sea", "laut"}, {"sun", "matahari"}, {"moon", "bulan"},
        {"star", "bintang"}, {"cat", "kucing"}, {"dog", "anjing"}, {"bird", "burung"}, {"fish", "ikan"},
        {"horse", "kuda"}, {"cow", "sapi"}, {"rice", "nasi"}, {"bread", "roti"}, {"milk", "susu"},
        {"egg", "telur"}, {"chicken", "ayam"}, {"friend", "teman"}, {"family", "keluarga"}, {"mother", "ibu"},
        {"father", "ayah"}, {"brother", "saudara laki-laki"}, {"sister", "saudara perempuan"}, {"school", "sekolah"},
        {"table", "meja"}, {"door", "pintu"}, {"shoes", "sepatu"}, {"hat", "topi"}, {"bag", "tas"},
        {"pencil", "pensil"}, {"clock", "jam"}, {"road", "jalan"}, {"car", "mobil"}, {"bicycle", "sepeda"},
        {"train", "kereta"}, {"plane", "pesawat"}, {"market", "pasar"}, {"hospital", "rumah sakit"},
        {"garden", "kebun"}, {"kitchen", "dapur"}
    };
}
