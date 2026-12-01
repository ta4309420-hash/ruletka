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
import net.minecraft.util.Rarity;

/**
 * Ценность предметов. У КАЖДОГО предмета своя уникальная ценность: сначала считается «сложность добычи»
 * (таблица + правила по названию + редкость), потом предметы сортируются по ней и значения делаются
 * строго разными. Всё считается одинаково на сервере и на клиенте.
 */
public final class Values {
    /** Множитель шкалы: чтобы у ~1500 предметов хватило разных целых чисел. */
    public static final int K = 500;

    private static final Map<String, Double> E = new HashMap<>();
    private static Map<Item, Integer> FINAL;

    private static void e(String id, double v) {
        E.put(id, v);
    }

    static {
        e("dirt", 1);
        e("cobblestone", 1);
        e("stone", 1);
        e("sand", 1);
        e("gravel", 1);
        e("oak_log", 2);
        e("oak_planks", 1);
        e("stick", 1);
        e("glass", 2);
        e("coal", 3);
        e("charcoal", 3);
        e("copper_ingot", 6);
        e("iron_ingot", 10);
        e("iron_block", 90);
        e("iron_ore", 10);
        e("gold_ingot", 20);
        e("gold_block", 180);
        e("gold_ore", 20);
        e("redstone", 2);
        e("lapis_lazuli", 3);
        e("quartz", 4);
        e("emerald", 40);
        e("emerald_block", 360);
        e("diamond", 100);
        e("diamond_block", 900);
        e("diamond_ore", 100);
        e("netherite_scrap", 250);
        e("ancient_debris", 300);
        e("netherite_ingot", 1000);
        e("netherite_block", 9000);
        e("obsidian", 8);
        e("ender_pearl", 30);
        e("blaze_rod", 25);
        e("ghast_tear", 80);
        e("slime_ball", 5);
        e("gunpowder", 4);
        e("bone", 2);
        e("string", 2);
        e("leather", 3);
        e("feather", 2);
        e("egg", 2);
        e("apple", 3);
        e("bread", 2);
        e("cooked_beef", 4);
        e("cooked_porkchop", 4);
        e("golden_apple", 120);
        e("enchanted_golden_apple", 1500);
        e("totem_of_undying", 800);
        e("nether_star", 3000);
        e("dragon_egg", 20000);
        e("elytra", 2500);
        e("beacon", 3500);
        e("trident", 600);
        e("shulker_shell", 70);
        e("experience_bottle", 15);
        e("tnt", 12);
        e("ender_eye", 45);
        e("diamond_sword", 300);
        e("diamond_pickaxe", 300);
        e("diamond_axe", 300);
        e("netherite_sword", 1400);
        e("netherite_pickaxe", 1400);
        e("poppy", 1);
        e("dandelion", 1);
        // еда и растения
        e("wheat", 1); e("wheat_seeds", 0.6); e("beetroot_seeds", 0.8); e("melon_seeds", 1.6); e("pumpkin_seeds", 1.4);
        e("carrot", 1.5); e("potato", 1.4); e("baked_potato", 2.2); e("poisonous_potato", 2.1); e("beetroot", 1.6);
        e("cookie", 1.7); e("cake", 9); e("pumpkin_pie", 7); e("melon_slice", 1.2); e("melon", 5); e("pumpkin", 3.2);
        e("carved_pumpkin", 3.6); e("jack_o_lantern", 4); e("sweet_berries", 2.2); e("glow_berries", 4.4);
        e("golden_carrot", 45); e("glistering_melon_slice", 28); e("beef", 3.1); e("porkchop", 3.2); e("chicken", 2.6);
        e("cooked_chicken", 3.6); e("mutton", 3.3); e("cooked_mutton", 4.3); e("rabbit", 3.4); e("cooked_rabbit", 4.4);
        e("cod", 3.5); e("salmon", 3.6); e("tropical_fish", 4.6); e("pufferfish", 5.4); e("cooked_cod", 4.6);
        e("cooked_salmon", 4.8); e("rotten_flesh", 1.3); e("spider_eye", 4.2); e("fermented_spider_eye", 8);
        e("mushroom_stew", 5.4); e("rabbit_stew", 10); e("beetroot_soup", 5.6); e("suspicious_stew", 16);
        e("honey_bottle", 8.4); e("honeycomb", 6.2); e("honey_block", 32); e("honeycomb_block", 26);
        e("sugar", 2.3); e("sugar_cane", 2.1); e("milk_bucket", 36); e("water_bucket", 32); e("lava_bucket", 46);
        e("bucket", 30); e("powder_snow_bucket", 48); e("dried_kelp", 2.4); e("kelp", 1.2); e("seagrass", 1.3);
        e("cactus", 1.6); e("bamboo", 1.1); e("vine", 2); e("lily_pad", 3.3); e("moss_block", 4.5); e("moss_carpet", 2.2);
        e("mycelium", 40); e("podzol", 12); e("grass_block", 6); e("dirt_path", 3); e("coarse_dirt", 2); e("rooted_dirt", 6);
        e("mud", 2.5); e("clay_ball", 1.8); e("clay", 7.2); e("flint", 1.7); e("brick", 2.6); e("bricks", 11);
        e("snowball", 0.7); e("snow_block", 3); e("snow", 0.9); e("ice", 3.4); e("packed_ice", 8); e("blue_ice", 48);
        e("wither_rose", 160); e("torchflower", 24); e("pitcher_plant", 26); e("blue_orchid", 3.4); e("allium", 3.2);
        e("lily_of_the_valley", 3.6); e("spore_blossom", 32); e("azalea", 11); e("flowering_azalea", 13);
        e("big_dripleaf", 9); e("small_dripleaf", 9); e("glow_lichen", 6.5); e("hanging_roots", 5.5); e("mangrove_roots", 4.4);
        e("pink_petals", 4.5); e("sunflower", 2.4); e("lilac", 2.4); e("rose_bush", 2.4); e("peony", 2.4);
        e("chorus_fruit", 12); e("popped_chorus_fruit", 14); e("chorus_flower", 34); e("chorus_plant", 3);
        e("nether_wart", 6.5); e("crimson_fungus", 6); e("warped_fungus", 6); e("crimson_roots", 3); e("warped_roots", 3);
        e("weeping_vines", 4); e("twisting_vines", 4); e("cocoa_beans", 3.4); e("brown_mushroom", 2.8); e("red_mushroom", 2.9);
        e("sea_pickle", 5.4); e("scaffolding", 4);
        // добыча и блоки
        e("netherrack", 1.2); e("nether_bricks", 3.6); e("red_nether_bricks", 5.5); e("soul_sand", 3.4); e("soul_soil", 3.5);
        e("glowstone", 14); e("glowstone_dust", 3.6); e("shroomlight", 11); e("crimson_nylium", 4.4); e("warped_nylium", 4.5);
        e("nether_wart_block", 5.2); e("warped_wart_block", 5.4); e("crying_obsidian", 44); e("blackstone", 1.7); e("basalt", 1.3);
        e("magma_block", 9); e("nether_quartz_ore", 5); e("nether_gold_ore", 12); e("quartz_block", 17); e("quartz_pillar", 17.5);
        e("chiseled_quartz_block", 18); e("smooth_quartz", 17.2); e("end_stone", 3.5); e("end_stone_bricks", 4.6);
        e("purpur_block", 8.4); e("purpur_pillar", 8.8); e("end_rod", 16); e("dragon_breath", 160); e("end_crystal", 160);
        e("tuff", 1.1); e("calcite", 3.4); e("deepslate", 1.5); e("cobbled_deepslate", 1.6); e("dripstone_block", 3); e("pointed_dripstone", 3.3);
        e("amethyst_shard", 32); e("amethyst_block", 128); e("raw_iron", 9); e("raw_copper", 5); e("raw_gold", 18);
        e("raw_iron_block", 81); e("raw_copper_block", 45); e("raw_gold_block", 162); e("copper_block", 54); e("lapis_block", 27);
        e("redstone_block", 18); e("coal_block", 27); e("quartz_bricks", 17.6); e("iron_nugget", 1.2); e("gold_nugget", 2.4);
        e("copper_ore", 6.5); e("coal_ore", 3.5); e("lapis_ore", 4); e("redstone_ore", 3); e("emerald_ore", 45);
        e("deepslate_coal_ore", 3.8); e("deepslate_iron_ore", 10.5); e("deepslate_copper_ore", 6.8); e("deepslate_gold_ore", 21);
        e("deepslate_diamond_ore", 105); e("deepslate_emerald_ore", 47); e("deepslate_lapis_ore", 4.4); e("deepslate_redstone_ore", 3.4);
        e("prismarine", 4.4); e("prismarine_shard", 4.2); e("prismarine_crystals", 8.5); e("sea_lantern", 36);
        e("heart_of_the_sea", 900); e("nautilus_shell", 160); e("scute", 42); e("turtle_helmet", 215); e("turtle_egg", 130);
        e("sniffer_egg", 380); e("sponge", 30); e("wet_sponge", 33); e("armadillo_scute", 16); e("wolf_armor", 42);
        // механизмы и прочее
        e("piston", 12); e("sticky_piston", 22); e("hopper", 42); e("dropper", 13); e("dispenser", 15); e("observer", 22);
        e("repeater", 16); e("comparator", 32); e("lever", 3.3); e("redstone_torch", 3.6); e("daylight_detector", 28);
        e("target", 26); e("lightning_rod", 24); e("tripwire_hook", 5); e("rail", 6); e("powered_rail", 38);
        e("detector_rail", 14); e("activator_rail", 15); e("minecart", 36); e("chest_minecart", 43); e("furnace_minecart", 38);
        e("hopper_minecart", 80); e("tnt_minecart", 50); e("slime_block", 46); e("glass_bottle", 2.6);
        e("crafting_table", 4.4); e("chest", 6.5); e("trapped_chest", 12); e("barrel", 6.8); e("ender_chest", 58); e("furnace", 1.8);
        e("blast_furnace", 88); e("smoker", 8.8); e("anvil", 330); e("chipped_anvil", 320); e("damaged_anvil", 310);
        e("cauldron", 72); e("brewing_stand", 27); e("enchanting_table", 170); e("bookshelf", 19); e("book", 8.4);
        e("paper", 1.8); e("writable_book", 14); e("lectern", 12); e("loom", 6.4); e("grindstone", 8.8); e("stonecutter", 12);
        e("smithing_table", 8); e("cartography_table", 6); e("fletching_table", 6); e("composter", 4.6); e("bell", 260);
        e("lantern", 22); e("soul_lantern", 27); e("campfire", 9); e("soul_campfire", 12); e("torch", 2.2); e("soul_torch", 4.4);
        e("jukebox", 112); e("note_block", 9); e("respawn_anchor", 88); e("lodestone", 1130); e("beacon", 3500);
        e("bow", 6.8); e("crossbow", 44); e("shield", 27); e("fishing_rod", 6.5); e("flint_and_steel", 13); e("shears", 21);
        e("compass", 46); e("recovery_compass", 480); e("clock", 90); e("spyglass", 62); e("brush", 16); e("lead", 8.6);
        e("name_tag", 58); e("saddle", 96); e("goat_horn", 125); e("carrot_on_a_stick", 11); e("warped_fungus_on_a_stick", 13);
        e("arrow", 2.4); e("spectral_arrow", 9); e("tipped_arrow", 14); e("firework_rocket", 11); e("firework_star", 13);
        e("fire_charge", 15); e("magma_cream", 16); e("blaze_powder", 13); e("phantom_membrane", 38); e("rabbit_foot", 44);
        e("rabbit_hide", 3.6); e("ink_sac", 6.4); e("glow_ink_sac", 15); e("wind_charge", 26); e("breeze_rod", 95);
        e("trial_key", 320); e("ominous_trial_key", 640); e("ominous_bottle", 210); e("heavy_core", 520); e("mace", 1500);
        e("crafter", 75); e("copper_bulb", 54); e("copper_grate", 15); e("chiseled_copper", 16); e("cut_copper", 15);
        e("copper_door", 42); e("copper_trapdoor", 36); e("tinted_glass", 22); e("potion", 10); e("splash_potion", 15);
        e("lingering_potion", 42); e("iron_horse_armor", 74); e("golden_horse_armor", 110); e("diamond_horse_armor", 260);
        e("leather_horse_armor", 32); e("bone_meal", 1.6); e("bone_block", 15); e("white_dye", 1.8); e("black_dye", 6.6);
        e("blue_dye", 3.8); e("brown_dye", 3.6); e("green_dye", 2.6); e("red_dye", 2.2); e("yellow_dye", 1.9);
        e("netherite_upgrade_smithing_template", 420); e("silence_armor_trim_smithing_template", 820);
        e("vex_armor_trim_smithing_template", 720); e("spire_armor_trim_smithing_template", 520);
        e("ward_armor_trim_smithing_template", 470); e("eye_armor_trim_smithing_template", 410);
        e("snout_armor_trim_smithing_template", 360); e("rib_armor_trim_smithing_template", 350);
        e("bolt_armor_trim_smithing_template", 620); e("flow_armor_trim_smithing_template", 640);
        e("wither_skeleton_skull", 1250); e("dragon_head", 2600); e("creeper_head", 520); e("zombie_head", 480);
        e("skeleton_skull", 460); e("player_head", 430); e("piglin_head", 560); e("music_disc_pigstep", 320);
        e("music_disc_5", 420); e("music_disc_otherside", 260); e("music_disc_relic", 280); e("music_disc_creator", 300);
        e("music_disc_precipice", 310); e("disc_fragment_5", 70); e("echo_shard", 130); e("recovery_compass", 480);
        e("netherite_ingot", 1000); e("netherite_scrap", 250);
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

    /** Уникальная ценность предмета. */
    public static int of(Item i) {
        if (FINAL == null) build();
        Integer v = FINAL.get(i);
        return v != null ? v : K;
    }

    private record Sc(Item item, String path, double score) {}

    private static synchronized void build() {
        if (FINAL != null) return;
        List<Sc> list = new ArrayList<>();
        for (Item it : Registries.ITEM) {
            if (it == Items.AIR) continue;
            String p = Registries.ITEM.getId(it).getPath();
            double b = base(p, it);
            b += p.length() * 0.0004; // чем длиннее название (сложнее крафт), тем чуть дороже
            list.add(new Sc(it, p, b));
        }
        list.sort((a, b) -> {
            int c = Double.compare(a.score(), b.score());
            return c != 0 ? c : a.path().compareTo(b.path());
        });
        Map<Item, Integer> m = new HashMap<>();
        int prev = 0;
        for (Sc s : list) {
            int v = (int) Math.round(s.score() * K);
            if (v <= prev) v = prev + 1;
            prev = v;
            m.put(s.item(), v);
        }
        FINAL = m;
    }

    // ───────────── оценка сложности добычи (в «старых» единицах, 1 = булыжник) ─────────────

    private static double mat(String m) {
        return switch (m) {
            case "wooden" -> 1.2;
            case "stone" -> 1.5;
            case "leather" -> 3.2;
            case "chainmail" -> 8.5;
            case "iron" -> 10;
            case "golden" -> 20;
            case "diamond" -> 100;
            default -> -1;
        };
    }

    private static double units(String s) {
        return switch (s) {
            case "sword" -> 2;
            case "pickaxe", "axe" -> 3;
            case "shovel" -> 1;
            case "hoe" -> 2;
            case "helmet" -> 5;
            case "chestplate" -> 8;
            case "leggings" -> 7;
            case "boots" -> 4;
            default -> -1;
        };
    }

    private static double base(String p, Item it) {
        Double ex = E.get(p);
        if (ex != null) return ex;

        // инструменты и броня по материалу
        int us = p.indexOf('_');
        if (us > 0) {
            String m = p.substring(0, us);
            String tail = p.substring(us + 1);
            double u = units(tail);
            if (u > 0) {
                if (m.equals("netherite")) return 1000 + u * 100 + 20;
                double mv = mat(m);
                if (mv > 0) return u * mv + 0.5;
            }
        }

        // семейства: ступеньки, плиты, заборы... считаем от базового блока
        String[] fam = {"_stairs", "_slab", "_wall", "_fence_gate", "_fence", "_pressure_plate", "_button",
                "_hanging_sign", "_sign", "_trapdoor", "_door", "_chest_boat", "_boat"};
        double[] mul = {1.2, 0.6, 1.0, 2.2, 1.3, 2.0, 1.1, 4.5, 3.0, 3.4, 3.2, 6.0, 5.2};
        for (int k = 0; k < fam.length; k++) {
            if (p.endsWith(fam[k]) && !p.equals("iron_door") && !p.equals("iron_trapdoor")) {
                String root = p.substring(0, p.length() - fam[k].length());
                return blockRoot(root) * mul[k] + 0.3;
            }
        }
        if (p.equals("iron_door")) return 62;
        if (p.equals("iron_trapdoor")) return 41;
        if (p.equals("iron_bars")) return 11;
        if (p.equals("iron_golem_spawn_egg")) return 100;

        if (p.endsWith("_spawn_egg")) return 60;
        if (p.endsWith("_shulker_box") || p.equals("shulker_box")) return 600;
        if (p.endsWith("_wool")) return 3.2;
        if (p.endsWith("_carpet")) return 1.7;
        if (p.endsWith("_bed")) return 8.6;
        if (p.endsWith("_banner")) return 9.5;
        if (p.endsWith("_candle") || p.equals("candle")) return 5.6;
        if (p.endsWith("_dye")) return 2.0;
        if (p.endsWith("_concrete_powder")) return 3.4;
        if (p.endsWith("_concrete")) return 3.9;
        if (p.endsWith("_glazed_terracotta")) return 6.5;
        if (p.endsWith("_terracotta") || p.equals("terracotta")) return 2.8;
        if (p.endsWith("_stained_glass_pane")) return 2.0;
        if (p.endsWith("_stained_glass")) return 3.4;
        if (p.endsWith("glass_pane")) return 1.3;
        if (p.endsWith("glass")) return 2.1;
        if (p.endsWith("_log") || p.endsWith("_wood") || p.endsWith("_stem") || p.endsWith("_hyphae")) {
            return p.startsWith("stripped_") ? 2.7 : 2.4;
        }
        if (p.endsWith("_planks")) return 1.1;
        if (p.endsWith("_leaves")) return 0.9;
        if (p.endsWith("_sapling") || p.equals("mangrove_propagule")) return 3.4;
        if (p.endsWith("_ore")) return 25;
        if (p.endsWith("_sherd")) return 85;
        if (p.endsWith("_smithing_template")) return 165;
        if (p.startsWith("music_disc")) return 150;
        if (p.contains("banner_pattern")) return 55;
        if (p.endsWith("_head") || p.endsWith("_skull")) return 430;
        if (p.endsWith("_bucket")) return 62;
        if (p.endsWith("_coral") || p.endsWith("_coral_fan") || p.endsWith("_coral_block")) return p.startsWith("dead_") ? 1.6 : 4.2;
        if (p.startsWith("waxed_") && p.contains("copper")) return base(p.substring(6), it) + 1.2;
        if (p.contains("copper") && (p.startsWith("exposed_") || p.startsWith("weathered_") || p.startsWith("oxidized_"))) {
            return base(p.substring(p.indexOf('_') + 1), it) + 0.6;
        }
        if (p.startsWith("cut_copper")) return 15;
        if (p.startsWith("polished_")) return blockRoot(p.substring(9)) + 0.6;
        if (p.startsWith("smooth_")) return blockRoot(p.substring(7)) + 0.8;
        if (p.startsWith("chiseled_")) return blockRoot(p.substring(9)) + 1.4;
        if (p.startsWith("cracked_") || p.startsWith("mossy_")) return blockRoot(p.substring(p.indexOf('_') + 1)) + 0.9;
        if (p.endsWith("_nugget")) return 2.2;
        if (p.startsWith("raw_")) return 8.5;
        if (p.equals("enchanted_book")) return 310;
        if (p.endsWith("_potion") || p.equals("potion")) return 12;
        if (p.endsWith("_pottery")) return 12;
        if (p.endsWith("_sapling")) return 3.4;
        if (p.endsWith("_flower") || p.endsWith("_tulip") || p.endsWith("_daisy") || p.endsWith("_bluet")) return 2.2;

        // общая оценка: по редкости и тому, что вещь не стакается
        double b = 3;
        Rarity r = it.getDefaultStack().getRarity();
        if (r == Rarity.UNCOMMON) b = 14;
        else if (r == Rarity.RARE) b = 90;
        else if (r == Rarity.EPIC) b = 700;
        if (it.getMaxCount() == 1) b *= 1.5;
        else if (it.getMaxCount() == 16) b *= 1.25;
        return b;
    }

    /** Цена «материала» для семейств блоков: oak -> oak_planks, stone_brick -> stone_bricks и т. д. */
    private static double blockRoot(String root) {
        String[] tries = {root, root + "s", root + "_planks", root + "_block", root + "_bricks"};
        for (String t : tries) {
            Double d = E.get(t);
            if (d != null) return d;
        }
        if (root.endsWith("planks")) return 1.1;
        if (root.contains("copper")) return 15;
        if (root.contains("quartz")) return 17;
        if (root.contains("prismarine")) return 4.4;
        if (root.contains("purpur")) return 8.4;
        if (root.contains("nether_brick")) return 3.8;
        if (root.contains("deepslate")) return 1.8;
        if (root.contains("blackstone")) return 2;
        if (root.contains("brick")) return 2.4;
        if (root.contains("sandstone")) return 2.2;
        if (root.contains("stone")) return 1.4;
        if (root.contains("cobble")) return 1.2;
        if (root.contains("bamboo")) return 1.6;
        if (root.contains("tuff")) return 1.3;
        if (root.contains("mud")) return 2.6;
        if (root.contains("cut_")) return 3;
        return 2.0;
    }

    private record Pay(Item item, int cap) {}

    /** Награда выдаётся «жадно»: от самых дорогих предметов к дешёвым. Значения берутся из of(). */
    private static final Pay[] PAY = {
            new Pay(Items.DRAGON_EGG, 2),
            new Pay(Items.NETHERITE_BLOCK, 10),
            new Pay(Items.BEACON, 3),
            new Pay(Items.NETHER_STAR, 5),
            new Pay(Items.ELYTRA, 2),
            new Pay(Items.ENCHANTED_GOLDEN_APPLE, 8),
            new Pay(Items.NETHERITE_INGOT, 64),
            new Pay(Items.DIAMOND_BLOCK, 64),
            new Pay(Items.TOTEM_OF_UNDYING, 8),
            new Pay(Items.EMERALD_BLOCK, 32),
            new Pay(Items.GOLD_BLOCK, 32),
            new Pay(Items.DIAMOND, 64),
            new Pay(Items.EMERALD, 64),
            new Pay(Items.GOLD_INGOT, 64),
            new Pay(Items.IRON_INGOT, 64),
            new Pay(Items.COAL, 64),
            new Pay(Items.COBBLESTONE, 64),
    };

    public static List<ItemStack> payout(long value) {
        List<ItemStack> out = new ArrayList<>();
        long rem = value;
        for (Pay p : PAY) {
            long pv = of(p.item());
            if (rem < pv) continue;
            int n = (int) Math.min(p.cap(), rem / pv);
            rem -= n * pv;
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
