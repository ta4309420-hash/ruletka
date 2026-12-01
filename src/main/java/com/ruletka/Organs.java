package com.ruletka;

import static net.minecraft.entity.effect.StatusEffects.*;

import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;

/** Органы: чем ценнее орган, тем ценнее предмет для его возврата и тем дороже он продаётся. */
public final class Organs {
    public record Eff(RegistryEntry<StatusEffect> effect, int amp) {}

    public record Organ(String name, Item costItem, int costCount, String penalty, Eff... effects) {}

    public static final Organ[] ALL = {
            new Organ("Сердце", Items.NETHERITE_INGOT, 2, "слабость и тяжёлые ноги", new Eff(WEAKNESS, 1), new Eff(SLOWNESS, 1)),
            new Organ("Левая почка", Items.DIAMOND, 5, "слабость", new Eff(WEAKNESS, 0)),
            new Organ("Правая почка", Items.DIAMOND, 5, "усталость рук", new Eff(MINING_FATIGUE, 0)),
            new Organ("Печень", Items.DIAMOND, 8, "голод", new Eff(HUNGER, 1)),
            new Organ("Левое лёгкое", Items.DIAMOND, 3, "одышка (медленнее)", new Eff(SLOWNESS, 0)),
            new Organ("Правое лёгкое", Items.DIAMOND, 3, "темнеет в глазах", new Eff(DARKNESS, 0)),
            new Organ("Глаз", Items.EMERALD, 20, "двоится в глазах", new Eff(NAUSEA, 0)),
            new Organ("Селезёнка", Items.GOLD_INGOT, 8, "ты светишься", new Eff(GLOWING, 0)),
            new Organ("Мизинец", Items.IRON_INGOT, 16, "не везёт", new Eff(UNLUCK, 0)),
    };

    private Organs() {}

    /** Цена продажи — половина стоимости возврата (чтобы нельзя было бесконечно зарабатывать). */
    public static int sellValue(int i) {
        return Values.of(ALL[i].costItem()) * ALL[i].costCount() / 2;
    }

    public static boolean missing(int mask, int i) {
        return (mask & (1 << i)) != 0;
    }

    public static void applyPenalties(ServerPlayerEntity p, int mask) {
        for (int i = 0; i < ALL.length; i++) {
            if (!missing(mask, i)) continue;
            for (Eff e : ALL[i].effects()) {
                p.addStatusEffect(new StatusEffectInstance(e.effect(), 80, e.amp(), true, false, true));
            }
        }
    }
}
