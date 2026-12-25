package pl.kranmc.core.modules.sety;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import pl.kranmc.core.KranMCCore;

/** Odczyt i zapis poziomu (gwiazdek) na itemach oraz generowanie opisu. */
final class SetItems {

    private final NamespacedKey levelKey;
    private final NamespacedKey genKey;
    private final SetyModule module;

    SetItems(KranMCCore core, SetyModule module) {
        this.levelKey = new NamespacedKey(core, "set_level");
        this.genKey = new NamespacedKey(core, "set_gen_lines");
        this.module = module;
    }

    private FileConfiguration cfg() {
        return module.getConfig();
    }

    int maxLevel() {
        return Math.max(2, cfg().getInt("max-poziom", 15));
    }

    /** Poziom itemu: 1 gdy item jest ulepszalny, ale jeszcze nieoznaczony. */
    int level(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return 1;
        }
        Integer v = item.getItemMeta().getPersistentDataContainer().get(levelKey, PersistentDataType.INTEGER);
        return v == null ? 1 : v;
    }

    boolean isTagged(ItemStack item) {
        return item != null && item.hasItemMeta()
            && item.getItemMeta().getPersistentDataContainer().has(levelKey, PersistentDataType.INTEGER);
    }

    double price(int fromLevel) {
        return cfg().getDouble("ceny." + fromLevel, 0.0);
    }

    // ---- statystyki ----

    int armorPoints(int level) {
        return level * cfg().getInt("statystyki.ochrona-na-poziom", 2);
    }

    int unbreakingPoints(int level) {
        return level * cfg().getInt("statystyki.niezniszczalnosc-na-poziom", 2);
    }

    double swordBonusPercent(int level) {
        return level * cfg().getDouble("statystyki.miecz-obrazenia-procent-na-poziom", 4.0);
    }

    double dropMultiplier(int level) {
        return 1.0 + level * cfg().getDouble("statystyki.mnoznik-dropu-na-poziom", 0.2);
    }

    // ---- zmiana poziomu ----

    /** Zwraca kopie itemu z ustawionym poziomem i odswiezonym opisem. */
    ItemStack withLevel(ItemStack base, int level) {
        ItemStack out = base.clone();
        ItemMeta meta = out.getItemMeta();
        if (meta == null) {
            return out;
        }
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        List<Component> lore = meta.lore() == null ? new ArrayList<Component>() : new ArrayList<Component>(meta.lore());
        Integer old = pdc.get(genKey, PersistentDataType.INTEGER);
        if (old != null) {
            for (int i = 0; i < old && !lore.isEmpty(); i++) {
                lore.remove(lore.size() - 1);
            }
        }
        List<Component> gen = lines(Part.of(out.getType()), level);
        lore.addAll(gen);
        meta.lore(lore);
        pdc.set(levelKey, PersistentDataType.INTEGER, level);
        pdc.set(genKey, PersistentDataType.INTEGER, gen.size());
        out.setItemMeta(meta);
        return out;
    }

    /** Usuwa nasze tagi i wygenerowany opis (do zapisu wzorca max setu). */
    ItemStack stripped(ItemStack item) {
        ItemStack out = item.clone();
        ItemMeta meta = out.getItemMeta();
        if (meta == null) {
            return out;
        }
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        Integer gen = pdc.get(genKey, PersistentDataType.INTEGER);
        if (gen != null && meta.lore() != null) {
            List<Component> lore = new ArrayList<Component>(meta.lore());
            for (int i = 0; i < gen && !lore.isEmpty(); i++) {
                lore.remove(lore.size() - 1);
            }
            meta.lore(lore.isEmpty() ? null : lore);
        }
        pdc.remove(levelKey);
        pdc.remove(genKey);
        out.setItemMeta(meta);
        return out;
    }

    private static Component line(String legacy) {
        return LegacyComponentSerializer.legacySection().deserialize(legacy)
            .decoration(TextDecoration.ITALIC, false);
    }

    private List<Component> lines(Part part, int level) {
        List<Component> l = new ArrayList<Component>();
        int stars = (level - 1) / 5 + 1;
        l.add(line("\u00a7e" + "\u2605".repeat(stars) + " \u00a76" + level));
        if (part == null) {
            return l;
        }
        l.add(line(""));
        Locale pl = Locale.forLanguageTag("pl-PL");
        if (part.isArmor()) {
            l.add(line("\u00a7d[\u2665] Ochrona \u00a7f" + armorPoints(level)));
            l.add(line("\u00a7b[\u2666] Niezniszczalno\u015b\u0107 \u00a7f" + unbreakingPoints(level)));
            if (level >= maxLevel()) {
                int sila = cfg().getInt("bonus-pelnego-setu.sila", 1);
                int serca = cfg().getInt("bonus-pelnego-setu.dodatkowe-serca", 2);
                l.add(line(""));
                l.add(line("\u00a78\u00bb \u00a77Zak\u0142adaj\u0105c wszystkie \u00a7e4 cz\u0119\u015bci \u00a77zbroi"));
                l.add(line("\u00a78\u00bb \u00a77na \u00a7fmaksymalnym \u00a77poziomie otrzymasz:"));
                if (sila > 0) {
                    l.add(line("\u00a78  \u2022 \u00a77Sta\u0142y efekt \u00a7csi\u0142a " + roman(sila)));
                }
                if (serca > 0) {
                    l.add(line("\u00a78  \u2022 \u00a77+" + serca + " serca \u00a7c\u2665"));
                }
            }
        } else if (part == Part.SWORD) {
            l.add(line("\u00a7c[\u2694] Obra\u017cenia \u00a7f+" + String.format(pl, "%.0f", swordBonusPercent(level)) + "%"));
        } else {
            l.add(line("\u00a7a[\u2197] Mno\u017cnik dropu \u00a7fx" + String.format(pl, "%.1f", dropMultiplier(level))));
        }
        return l;
    }

    private static String roman(int n) {
        String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return n >= 0 && n < r.length ? r[n] : String.valueOf(n);
    }
}
