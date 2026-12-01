package com.ruletka;

import net.minecraft.util.Formatting;

/** Редкость. chance — шанс (в %), что выпадет запись именно этой редкости. */
public enum Tier {
    COMMON("Обычная", 0xB8B8B8, Formatting.GRAY, 50),
    UNCOMMON("Необычная", 0x55E060, Formatting.GREEN, 28),
    RARE("Редкая", 0x4D8DFF, Formatting.AQUA, 14),
    EPIC("Эпическая", 0xB04DFF, Formatting.LIGHT_PURPLE, 6),
    LEGENDARY("Легендарная", 0xFFAA00, Formatting.GOLD, 2);

    public final String label;
    public final int rgb;
    public final Formatting fmt;
    public final int chance;

    Tier(String label, int rgb, Formatting fmt, int chance) {
        this.label = label;
        this.rgb = rgb;
        this.fmt = fmt;
        this.chance = chance;
    }
}
