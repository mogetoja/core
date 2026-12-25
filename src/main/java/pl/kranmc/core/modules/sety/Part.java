package pl.kranmc.core.modules.sety;

import org.bukkit.Material;

/** Czesci, ktore mozna ulepszac. */
enum Part {
    HELMET("Helm"), CHESTPLATE("Napiersnik"), LEGGINGS("Spodnie"), BOOTS("Buty"),
    SWORD("Miecz"), PICKAXE("Kilof"), AXE("Siekiera");

    final String label;

    Part(String label) {
        this.label = label;
    }

    boolean isArmor() {
        return ordinal() <= BOOTS.ordinal();
    }

    static Part of(Material m) {
        if (m == null) {
            return null;
        }
        String n = m.name();
        if (n.endsWith("_HELMET")) return HELMET;
        if (n.endsWith("_CHESTPLATE")) return CHESTPLATE;
        if (n.endsWith("_LEGGINGS")) return LEGGINGS;
        if (n.endsWith("_BOOTS")) return BOOTS;
        if (n.endsWith("_SWORD")) return SWORD;
        if (n.endsWith("_PICKAXE")) return PICKAXE;
        if (n.endsWith("_AXE")) return AXE;
        return null;
    }
}
