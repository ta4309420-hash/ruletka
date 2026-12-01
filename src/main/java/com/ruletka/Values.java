package com.ruletka;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;

/** Ценность предметов (для апгрейдера и органов) и выдача награды по ценности. */
public final class Values {
    private static final Map<Item, Integer> V = new HashMap<>();

    private static void v(Item i, int value) {
        V.put(i, value);
    }

    static {
        v(Items.DIRT, 1); v(Items.COBBLESTONE, 1); v(Items.STONE, 1); v(Items.SAND, 1); v(Items.GRAVEL, 1);
        v(Items.OAK_LOG, 2); v(Items.OAK_PLANKS, 1); v(Items.STICK, 1); v(Items.GLASS, 2);
        v(Items.COAL, 3); v(Items.CHARCOAL, 3); v(Items.COPPER_INGOT, 6);
        v(Items.IRON_INGOT, 10); v(Items.IRON_BLOCK, 90); v(Items.IRON_ORE, 10);
        v(Items.GOLD_INGOT, 20); v(Items.GOLD_BLOCK, 180); v(Items.GOLD_ORE, 20);
        v(Items.REDSTONE, 2); v(Items.LAPIS_LAZULI, 3); v(Items.QUARTZ, 4);
        v(Items.EMERALD, 40); v(Items.EMERALD_BLOCK, 360);
        v(Items.DIAMOND, 100); v(Items.DIAMOND_BLOCK, 900); v(Items.DIAMOND_ORE, 100);
        v(Items.NETHERITE_SCRAP, 250); v(Items.ANCIENT_DEBRIS, 300);
        v(Items.NETHERITE_INGOT, 1000); v(Items.NETHERITE_BLOCK, 9000);
        v(Items.OBSIDIAN, 8); v(Items.ENDER_PEARL, 30); v(Items.BLAZE_ROD, 25); v(Items.GHAST_TEAR, 80);
        v(Items.SLIME_BALL, 5); v(Items.GUNPOWDER, 4); v(Items.BONE, 2); v(Items.STRING, 2); v(Items.LEATHER, 3);
        v(Items.FEATHER, 2); v(Items.EGG, 2);
        v(Items.APPLE, 3); v(Items.BREAD, 2); v(Items.COOKED_BEEF, 4); v(Items.COOKED_PORKCHOP, 4);
        v(Items.GOLDEN_APPLE, 120); v(Items.ENCHANTED_GOLDEN_APPLE, 1500);
        v(Items.TOTEM_OF_UNDYING, 800); v(Items.NETHER_STAR, 3000); v(Items.DRAGON_EGG, 20000);
        v(Items.ELYTRA, 2500); v(Items.BEACON, 3500); v(Items.TRIDENT, 600); v(Items.SHULKER_SHELL, 70);
        v(Items.EXPERIENCE_BOTTLE, 15); v(Items.TNT, 12); v(Items.ENDER_EYE, 45);
        v(Items.DIAMOND_SWORD, 300); v(Items.DIAMOND_PICKAXE, 300); v(Items.DIAMOND_AXE, 300);
        v(Items.NETHERITE_SWORD, 1400); v(Items.NETHERITE_PICKAXE, 1400);
        v(Items.POPPY, 1); v(Items.DANDELION, 1);
    }

    private Values() {}

    /** Запрещённые предметы: их нельзя выбрать целью апгрейда. */
    private static final Set<String> BAN = Set.of("air", "light", "barrier", "bedrock", "jigsaw", "debug_stick",
            "knowledge_book", "spawner", "trial_spawner", "vault", "reinforced_deepslate", "end_portal_frame",
            "budding_amethyst", "chorus_plant", "structure_block", "structure_void", "command_block",
            "chain_command_block", "repeating_command_block", "command_block_minecart", "petrified_oak_slab",
            "test_block", "test_instance_block");

    public static boolean forbidden(Item i) {
        String p = Registries.ITEM.getId(i).getPath();
        return BAN.contains(p) || p.contains("spawn_egg");
    }

    public static int of(Item i) {
        Integer v = V.get(i);
        return v != null ? v : guess(Registries.ITEM.getId(i).getPath());
    }

    /** Ценность предметов, которых нет в таблице, оценивается по названию. */
    private static int guess(String p) {
        if (p.endsWith("_nugget")) return 2;
        if (p.startsWith("raw_")) return 8;
        if (p.contains("smithing_template")) return 150;
        if (p.startsWith("netherite_")) return 1400;
        if (p.startsWith("diamond_")) return 300;
        if (p.startsWith("golden_")) return 60;
        if (p.startsWith("iron_")) return 35;
        if (p.endsWith("shulker_box")) return 600;
        if (p.equals("enchanted_book")) return 300;
        if (p.startsWith("music_disc")) return 150;
        if (p.contains("banner_pattern")) return 50;
        if (p.endsWith("_head") || p.endsWith("_skull")) return 300;
        if (p.equals("heavy_core")) return 500;
        if (p.equals("mace")) return 1500;
        if (p.equals("conduit")) return 800;
        if (p.equals("sponge")) return 30;
        return 3;
    }

    private record Pay(Item item, int value, int cap) {}

    /** Награда выдаётся «жадно»: от самых дорогих предметов к дешёвым. */
    private static final Pay[] PAY = {
            new Pay(Items.DRAGON_EGG, 20000, 2),
            new Pay(Items.NETHERITE_BLOCK, 9000, 10),
            new Pay(Items.BEACON, 3500, 3),
            new Pay(Items.NETHER_STAR, 3000, 5),
            new Pay(Items.ELYTRA, 2500, 2),
            new Pay(Items.ENCHANTED_GOLDEN_APPLE, 1500, 8),
            new Pay(Items.NETHERITE_INGOT, 1000, 64),
            new Pay(Items.DIAMOND_BLOCK, 900, 64),
            new Pay(Items.TOTEM_OF_UNDYING, 800, 8),
            new Pay(Items.EMERALD_BLOCK, 360, 32),
            new Pay(Items.GOLD_BLOCK, 180, 32),
            new Pay(Items.DIAMOND, 100, 64),
            new Pay(Items.EMERALD, 40, 64),
            new Pay(Items.GOLD_INGOT, 20, 64),
            new Pay(Items.IRON_INGOT, 10, 64),
            new Pay(Items.COAL, 3, 64),
            new Pay(Items.COBBLESTONE, 1, 64),
    };

    public static List<ItemStack> payout(long value) {
        List<ItemStack> out = new ArrayList<>();
        long rem = value;
        for (Pay p : PAY) {
            if (rem < p.value()) continue;
            int n = (int) Math.min(p.cap(), rem / p.value());
            rem -= (long) n * p.value();
            int max = p.item().getMaxCount();
            while (n > 0 && out.size() < 60) {
                int c = Math.min(n, max);
                out.add(new ItemStack(p.item(), c));
                n -= c;
            }
        }
        return out;
    }

    private static final Item[] LOOT = {
            Items.COBBLESTONE, Items.COAL, Items.COPPER_INGOT, Items.IRON_INGOT, Items.GOLD_INGOT, Items.REDSTONE,
            Items.LAPIS_LAZULI, Items.QUARTZ, Items.EMERALD, Items.DIAMOND, Items.NETHERITE_SCRAP, Items.ENDER_PEARL,
            Items.BLAZE_ROD, Items.GHAST_TEAR, Items.SLIME_BALL, Items.GUNPOWDER, Items.LEATHER, Items.STRING,
            Items.BONE, Items.FEATHER, Items.OBSIDIAN, Items.TNT, Items.EXPERIENCE_BOTTLE, Items.ENDER_EYE,
            Items.GOLDEN_APPLE, Items.COOKED_BEEF, Items.BREAD, Items.APPLE, Items.SHULKER_SHELL,
            Items.IRON_BLOCK, Items.GOLD_BLOCK, Items.EMERALD_BLOCK, Items.DIAMOND_BLOCK, Items.TOTEM_OF_UNDYING,
            Items.DIAMOND_SWORD, Items.DIAMOND_PICKAXE, Items.DIAMOND_AXE, Items.TRIDENT, Items.NETHERITE_INGOT,
            Items.ENCHANTED_GOLDEN_APPLE, Items.ELYTRA, Items.NETHER_STAR,
    };

    private static final java.util.Random RNG = new java.util.Random();

    /** Случайный лут на сумму примерно value: каждый раз разные предметы. */
    public static List<ItemStack> randomLoot(long value) {
        List<ItemStack> out = new ArrayList<>();
        long rem = value;
        for (int step = 0; step < 6 && rem > 0; step++) {
            List<Item> good = new ArrayList<>();
            List<Item> any = new ArrayList<>();
            for (Item it : LOOT) {
                int v = of(it);
                if (v > rem) continue;
                any.add(it);
                if (v * 6L >= rem) good.add(it);
            }
            if (any.isEmpty()) break;
            List<Item> src = good.isEmpty() ? any : good;
            Item it = src.get(RNG.nextInt(src.size()));
            int v = of(it);
            int maxN = (int) Math.max(1, Math.min(it.getMaxCount(), rem / v));
            int n = 1 + RNG.nextInt(maxN);
            if (step == 5) n = maxN;
            out.add(new ItemStack(it, n));
            rem -= (long) n * v;
        }
        if (rem > 0) out.addAll(payout(rem));
        return out;
    }
}
