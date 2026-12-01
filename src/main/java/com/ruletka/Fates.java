package com.ruletka;

import static com.ruletka.Tier.*;
import static net.minecraft.entity.effect.StatusEffects.*;

import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

/** Рофловые судьбы. */
public final class Fates {
    private static final Random RNG = new Random();

    private Fates() {}

    // ───────────────────────── помощники ─────────────────────────

    private static void add(Tier t, String name, String desc, Consumer<ServerPlayerEntity> a) {
        Entries.add(Entries.Kind.FATE, t, name, desc, false, a);
    }

    /** Судьба с участием друга: если друга нет, достаётся тебе. */
    private static void addP(Tier t, String name, String desc, Consumer<ServerPlayerEntity> onFriend) {
        Entries.add(Entries.Kind.FATE, t, name, desc, true, p -> {
            ServerPlayerEntity f = Manager.partner(p);
            onFriend.accept(f != null ? f : p);
        });
    }

    private static ServerWorld w(ServerPlayerEntity p) {
        return p.getServerWorld();
    }

    private static void eff(ServerPlayerEntity p, RegistryEntry<StatusEffect> e, int sec, int amp) {
        p.addStatusEffect(new StatusEffectInstance(e, sec * 20, amp));
    }

    private static void fx(Tier t, String name, RegistryEntry<StatusEffect> e, int sec, int amp) {
        String lvl = amp > 0 ? " (ур. " + (amp + 1) + ")" : "";
        add(t, name, "Эффект на " + sec + " сек." + lvl, p -> eff(p, e, sec, amp));
    }

    private static void item(Tier t, String name, Item it, int n) {
        add(t, name, "Ты получаешь предметы: x" + n, p -> give(p, new ItemStack(it, n)));
    }

    private static void mob(Tier t, String name, EntityType<?> type, int n) {
        add(t, name, "Рядом с тобой появляются существа: x" + n, p -> spawn(p, type, n));
    }

    private static void give(ServerPlayerEntity p, ItemStack s) {
        p.getInventory().offerOrDrop(s);
    }

    private static ItemStack named(Item it, int n, String name) {
        ItemStack s = new ItemStack(it, n);
        s.set(DataComponentTypes.CUSTOM_NAME, Text.literal(name));
        s.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        return s;
    }

    private static void ench(ServerPlayerEntity p, ItemStack s, RegistryKey<Enchantment> key, int lvl) {
        s.addEnchantment(w(p).getRegistryManager().get(RegistryKeys.ENCHANTMENT).entryOf(key), lvl);
    }

    private static void spawn(ServerPlayerEntity p, EntityType<?> type, int n) {
        ServerWorld w = w(p);
        for (int i = 0; i < n; i++) {
            double a = RNG.nextDouble() * Math.PI * 2;
            double d = 3 + RNG.nextDouble() * 3;
            Entity e = type.create(w);
            if (e == null) continue;
            e.refreshPositionAndAngles(p.getX() + Math.cos(a) * d, p.getY() + 0.5, p.getZ() + Math.sin(a) * d,
                    RNG.nextFloat() * 360f, 0f);
            if (e instanceof MobEntity m) {
                m.initialize(w, w.getLocalDifficulty(m.getBlockPos()), SpawnReason.COMMAND, null);
            }
            w.spawnEntity(e);
        }
    }

    private static void strike(ServerPlayerEntity p, double dx, double dz) {
        ServerWorld w = w(p);
        LightningEntity b = EntityType.LIGHTNING_BOLT.create(w);
        if (b == null) return;
        b.refreshPositionAndAngles(p.getX() + dx, p.getY(), p.getZ() + dz, 0f, 0f);
        w.spawnEntity(b);
    }

    private static void boom(ServerPlayerEntity p, double dx, double dz, float power) {
        w(p).createExplosion(null, p.getX() + dx, p.getY(), p.getZ() + dz, power, World.ExplosionSourceType.NONE);
    }

    private static void tnt(ServerPlayerEntity p, int n, int fuse) {
        ServerWorld w = w(p);
        for (int i = 0; i < n; i++) {
            TntEntity t = new TntEntity(w, p.getX() + RNG.nextInt(11) - 5, p.getY() + 12 + RNG.nextInt(5),
                    p.getZ() + RNG.nextInt(11) - 5, null);
            t.setFuse(fuse + RNG.nextInt(20));
            w.spawnEntity(t);
        }
    }

    private static void teleportRandom(ServerPlayerEntity p, int radius) {
        ServerWorld w = w(p);
        if (!w.getRegistryKey().equals(World.OVERWORLD)) {
            p.sendMessage(Text.literal("Судьба не смогла сработать в этом измерении."), false);
            return;
        }
        double a = RNG.nextDouble() * Math.PI * 2;
        int x = (int) (p.getX() + Math.cos(a) * radius);
        int z = (int) (p.getZ() + Math.sin(a) * radius);
        int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z);
        p.requestTeleport(x + 0.5, y, z + 0.5);
    }

    private static void spark(ServerPlayerEntity p) {
        ServerWorld w = w(p);
        BlockPos b = p.getBlockPos();
        if (w.getBlockState(b).isAir()) w.setBlockState(b, Blocks.FIRE.getDefaultState());
        p.setOnFireFor(3);
    }

    private static void flowers(ServerPlayerEntity p) {
        ServerWorld w = w(p);
        Block[] bl = {Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.AZURE_BLUET};
        BlockPos c = p.getBlockPos();
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                BlockPos b = c.add(dx, 0, dz);
                if (RNG.nextInt(3) == 0 && w.getBlockState(b).isAir()
                        && w.getBlockState(b.down()).isOf(Blocks.GRASS_BLOCK)) {
                    w.setBlockState(b, bl[RNG.nextInt(bl.length)].getDefaultState());
                }
            }
        }
    }

    private static void cage(ServerPlayerEntity p) {
        ServerWorld w = w(p);
        BlockPos c = p.getBlockPos();
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
                for (int dy = 0; dy <= 2; dy++) {
                    if (dx == 0 && dz == 0 && dy <= 1) continue;
                    BlockPos b = c.add(dx, dy, dz);
                    if (w.getBlockState(b).isAir()) w.setBlockState(b, Blocks.STONE_BRICKS.getDefaultState());
                }
    }

    private static void webs(ServerPlayerEntity p) {
        ServerWorld w = w(p);
        BlockPos c = p.getBlockPos();
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
                for (int dy = 0; dy <= 1; dy++) {
                    BlockPos b = c.add(dx, dy, dz);
                    if (w.getBlockState(b).isAir()) w.setBlockState(b, Blocks.COBWEB.getDefaultState());
                }
    }

    private static void treasureChest(ServerPlayerEntity p) {
        ServerWorld w = w(p);
        Direction f = p.getHorizontalFacing();
        BlockPos pos = p.getBlockPos().offset(f, 2);
        if (!w.getBlockState(pos).isAir()) pos = p.getBlockPos().up(2);
        w.setBlockState(pos, Blocks.CHEST.getDefaultState());
        BlockEntity be = w.getBlockEntity(pos);
        if (be instanceof Inventory inv) {
            Item[] loot = {Items.DIAMOND, Items.GOLD_INGOT, Items.EMERALD, Items.IRON_INGOT, Items.EXPERIENCE_BOTTLE,
                    Items.GOLDEN_APPLE, Items.ENDER_PEARL, Items.COOKED_BEEF};
            for (int i = 0; i < 9; i++) {
                inv.setStack(RNG.nextInt(inv.size()), new ItemStack(loot[RNG.nextInt(loot.length)], 1 + RNG.nextInt(4)));
            }
        }
    }

    private static void camp(ServerPlayerEntity p) {
        ServerWorld w = w(p);
        BlockPos b = p.getBlockPos();
        if (w.getBlockState(b).isAir()) w.setBlockState(b, Blocks.CAMPFIRE.getDefaultState());
        eff(p, REGENERATION, 15, 0);
    }

    private static void swapPositions(ServerPlayerEntity a, ServerPlayerEntity b) {
        double ax = a.getX(), ay = a.getY(), az = a.getZ();
        a.requestTeleport(b.getX(), b.getY(), b.getZ());
        b.requestTeleport(ax, ay, az);
    }

    private static void swapInventories(ServerPlayerEntity a, ServerPlayerEntity b) {
        int n = Math.min(a.getInventory().size(), b.getInventory().size());
        for (int i = 0; i < n; i++) {
            ItemStack sa = a.getInventory().getStack(i).copy();
            ItemStack sb = b.getInventory().getStack(i).copy();
            a.getInventory().setStack(i, sb);
            b.getInventory().setStack(i, sa);
        }
    }

    /** Наказание за проваленное задание. */
    public static void punish(ServerPlayerEntity p) {
        switch (RNG.nextInt(10)) {
            case 0 -> { strike(p, 3, 3); p.damage(w(p).getDamageSources().magic(), 4f); }
            case 1 -> tnt(p, 3, 60);
            case 2 -> spawn(p, EntityType.ZOMBIE, 3);
            case 3 -> eff(p, NAUSEA, 15, 0);
            case 4 -> p.dropSelectedItem(true);
            case 5 -> teleportRandom(p, 40);
            case 6 -> p.setOnFireFor(5);
            case 7 -> eff(p, LEVITATION, 3, 5);
            case 8 -> spawn(p, EntityType.CREEPER, 1);
            default -> { p.damage(w(p).getDamageSources().magic(), 4f); eff(p, BLINDNESS, 6, 0); }
        }
    }

    // ───────────────────────── СУДЬБЫ ─────────────────────────

    public static void register() {
        // ══════════ ОБЫЧНЫЕ ══════════
        add(COMMON, "Искра", "Под тобой появляется огонь!", Fates::spark);
        add(COMMON, "Пустышка", "Ничего не произошло. Рулетка пожала плечами.", p -> {});
        add(COMMON, "Судьба временно недоступна", "Перезвоните позже.", p -> {});
        add(COMMON, "Подскочил", "Тебя подбросило на секунду.", p -> eff(p, LEVITATION, 1, 9));
        add(COMMON, "Куриный дождь", "Вокруг внезапно оказались куры.", p -> spawn(p, EntityType.CHICKEN, 8));
        add(COMMON, "Волшебная палка", "Ты получаешь самую обычную палку. Но волшебную.",
                p -> give(p, named(Items.STICK, 1, "Волшебная палка")));
        add(COMMON, "Споткнулся о ногу", "Ай! Немного урона и тошнота.", p -> {
            p.damage(w(p).getDamageSources().magic(), 1f);
            eff(p, NAUSEA, 4, 0);
        });
        add(COMMON, "Оборот на 180°", "Тебя резко развернуло.", p -> p.networkHandler.requestTeleport(p.getX(), p.getY(),
                p.getZ(), p.getYaw() + 180f, p.getPitch()));
        add(COMMON, "Руки-крюки", "Ты выронил предмет из руки.", p -> p.dropSelectedItem(true));
        add(COMMON, "Перекус", "Голод восстановлен.", p -> {
            p.getHungerManager().setFoodLevel(20);
            p.getHungerManager().setSaturationLevel(10f);
        });
        add(COMMON, "Цветочная поляна", "Вокруг расцветают цветы.", Fates::flowers);
        add(COMMON, "Привал", "Под тобой костёр, он греет и лечит.", Fates::camp);
        add(COMMON, "Ясное небо", "Погода проясняется.", p -> w(p).setWeather(6000, 0, false, false));
        add(COMMON, "Дождик", "Начинается дождь.", p -> w(p).setWeather(0, 3000, true, false));
        add(COMMON, "Тык-тык", "Тебя кто-то ткнул (2 урона).", p -> p.damage(w(p).getDamageSources().magic(), 2f));
        add(COMMON, "Мини-метеорит", "Рядом бахнуло.", p -> boom(p, 3, 3, 1.5f));
        add(COMMON, "Лёгкая прогулка", "Тебя переносит на 15 блоков.", p -> teleportRandom(p, 15));
        add(COMMON, "Лягушачий дождь", "Лягушки! Откуда?!", p -> spawn(p, EntityType.FROG, 4));
        add(COMMON, "Мяу", "Рядом появляются два кота.", p -> spawn(p, EntityType.CAT, 2));
        addP(COMMON, "Друг светится", "Друг светится 60 секунд, его видно за версту.", f -> eff(f, GLOWING, 60, 0));
        addP(COMMON, "Друг получает хлеб", "Друг получает хлеб. Ты — нет.", f -> give(f, new ItemStack(Items.BREAD, 6)));
        addP(COMMON, "Друг подскочил", "Друга подбросило.", f -> eff(f, LEVITATION, 2, 5));

        fx(COMMON, "Спринтер", SPEED, 30, 2);
        fx(COMMON, "Прыг-скок", JUMP_BOOST, 30, 3);
        fx(COMMON, "Светлячок", GLOWING, 60, 0);
        fx(COMMON, "Тяжёлый день", SLOWNESS, 20, 1);
        fx(COMMON, "Ёжик в тумане", BLINDNESS, 5, 0);
        fx(COMMON, "Пузырёк", WATER_BREATHING, 90, 0);
        fx(COMMON, "Невезуха", UNLUCK, 180, 0);
        fx(COMMON, "Лотерейщик", LUCK, 180, 0);
        fx(COMMON, "Ночное зрение", NIGHT_VISION, 90, 0);
        fx(COMMON, "Слабак", WEAKNESS, 20, 0);
        fx(COMMON, "Тошнит", NAUSEA, 10, 0);
        fx(COMMON, "Пёрышко", SLOW_FALLING, 40, 0);

        item(COMMON, "Хлебушек", Items.BREAD, 6);
        item(COMMON, "Мясной день", Items.COOKED_PORKCHOP, 8);
        item(COMMON, "Уголёк от Деда Мороза", Items.COAL, 3);
        item(COMMON, "Ведро воды", Items.WATER_BUCKET, 1);
        item(COMMON, "Печёная картошка", Items.BAKED_POTATO, 8);
        item(COMMON, "Булыжники", Items.COBBLESTONE, 32);
        item(COMMON, "Факелы", Items.TORCH, 32);

        mob(COMMON, "Свинопас", EntityType.PIG, 4);
        mob(COMMON, "Овечки", EntityType.SHEEP, 3);
        mob(COMMON, "Одинокий зомби", EntityType.ZOMBIE, 1);

        // ══════════ НЕОБЫЧНЫЕ ══════════
        add(UNCOMMON, "Паутина", "Тебя окутывает паутина.", Fates::webs);
        add(UNCOMMON, "Молния рядом", "Молния бьёт рядом с тобой.", p -> strike(p, 4, 4));
        add(UNCOMMON, "Гроза", "Начинается гроза.", p -> w(p).setWeather(0, 6000, true, true));
        add(UNCOMMON, "Время летит", "Мгновенно наступает ночь.", p -> w(p).setTimeOfDay(18000));
        add(UNCOMMON, "Опыт +5", "Ты получаешь 5 уровней.", p -> p.addExperienceLevels(5));
        add(UNCOMMON, "Исцеление", "Здоровье и голод восстановлены.", p -> {
            p.setHealth(p.getMaxHealth());
            p.getHungerManager().setFoodLevel(20);
        });
        add(UNCOMMON, "Удар судьбы", "Ты получаешь 6 урона.", p -> p.damage(w(p).getDamageSources().magic(), 6f));
        add(UNCOMMON, "Бросок вперёд", "Тебя переносит на 30 блоков.", p -> teleportRandom(p, 30));
        add(UNCOMMON, "Домой, на спавн", "Тебя переносит на мировой спавн.", p -> {
            ServerWorld w = w(p);
            if (!w.getRegistryKey().equals(World.OVERWORLD)) return;
            BlockPos s = w.getSpawnPos();
            p.requestTeleport(s.getX() + 0.5, w.getTopY(Heightmap.Type.MOTION_BLOCKING, s.getX(), s.getZ()), s.getZ() + 0.5);
        });
        add(UNCOMMON, "Сундук-подарок", "Рядом появляется сундук с припасами.", Fates::treasureChest);
        add(UNCOMMON, "Бабах!", "Рядом взрывается (без разрушений).", p -> boom(p, 2, 2, 2.5f));
        add(UNCOMMON, "Небесный лифт", "Взлетаешь вверх и падаешь мягко.", p -> {
            eff(p, LEVITATION, 4, 3);
            eff(p, SLOW_FALLING, 20, 0);
        });
        add(UNCOMMON, "Конь с седлом", "Тебе достаётся лошадка и седло.", p -> {
            spawn(p, EntityType.HORSE, 1);
            give(p, new ItemStack(Items.SADDLE));
        });
        addP(UNCOMMON, "Друг получает алмаз", "Друг получает алмаз. Ты — нет. Несправедливо!", f -> give(f, new ItemStack(Items.DIAMOND)));
        addP(UNCOMMON, "Молния другу", "Молния бьёт рядом с другом.", f -> strike(f, 2, 2));
        addP(UNCOMMON, "Друг слепнет", "Друг слепнет на 10 секунд.", f -> eff(f, BLINDNESS, 10, 0));
        addP(UNCOMMON, "Друг взлетает", "Друг взлетает на 5 секунд.", f -> eff(f, LEVITATION, 5, 2));
        add(UNCOMMON, "К другу!", "Тебя телепортирует к другу.", p -> {
            ServerPlayerEntity f = Manager.partner(p);
            if (f != null) p.requestTeleport(f.getX(), f.getY(), f.getZ());
            else teleportRandom(p, 20);
        });
        add(UNCOMMON, "Друг ко мне!", "Друга телепортирует к тебе.", p -> {
            ServerPlayerEntity f = Manager.partner(p);
            if (f != null) f.requestTeleport(p.getX(), p.getY(), p.getZ());
            else teleportRandom(p, 20);
        });
        add(UNCOMMON, "Подарок другу", "Ты отдаёшь другу предмет из руки.", p -> {
            ServerPlayerEntity f = Manager.partner(p);
            ItemStack s = p.getMainHandStack();
            if (f == null || s.isEmpty()) {
                p.sendMessage(Text.literal("Дарить некому или нечего."), false);
                return;
            }
            give(f, s.copy());
            s.setCount(0);
        });
        add(UNCOMMON, "Обнимашки", "Вы оба получаете регенерацию.", p -> {
            eff(p, REGENERATION, 15, 1);
            ServerPlayerEntity f = Manager.partner(p);
            if (f != null) eff(f, REGENERATION, 15, 1);
        });
        add(UNCOMMON, "Дружба — это скорость", "Вы оба получаете скорость.", p -> {
            eff(p, SPEED, 60, 2);
            ServerPlayerEntity f = Manager.partner(p);
            if (f != null) eff(f, SPEED, 60, 2);
        });
        add(UNCOMMON, "Монетка", "Орёл — алмаз тебе, решка — алмаз другу.", p -> {
            ServerPlayerEntity f = Manager.partner(p);
            ServerPlayerEntity to = (RNG.nextBoolean() || f == null) ? p : f;
            give(to, new ItemStack(Items.DIAMOND));
            p.sendMessage(Text.literal("Монетка выбрала: " + to.getName().getString()), false);
        });

        fx(UNCOMMON, "Рывок", SPEED, 60, 2);
        fx(UNCOMMON, "Кузнечик", JUMP_BOOST, 30, 4);
        fx(UNCOMMON, "Живучесть", REGENERATION, 20, 1);
        fx(UNCOMMON, "Крепкий кулак", STRENGTH, 40, 1);
        fx(UNCOMMON, "Призрак", INVISIBILITY, 60, 0);
        fx(UNCOMMON, "Золотое сердце", ABSORPTION, 60, 2);
        fx(UNCOMMON, "Яд", POISON, 10, 1);
        fx(UNCOMMON, "Кандалы", SLOWNESS, 20, 2);
        fx(UNCOMMON, "Морская болезнь", NAUSEA, 20, 0);
        fx(UNCOMMON, "Зверский голод", HUNGER, 30, 3);
        fx(UNCOMMON, "Ночной кошмар", DARKNESS, 30, 0);

        item(UNCOMMON, "Золото", Items.GOLD_INGOT, 8);
        item(UNCOMMON, "Алмазы", Items.DIAMOND, 2);
        item(UNCOMMON, "Изумруды", Items.EMERALD, 6);
        item(UNCOMMON, "Жемчуг Эндера", Items.ENDER_PEARL, 4);
        item(UNCOMMON, "Пузырьки опыта", Items.EXPERIENCE_BOTTLE, 8);
        item(UNCOMMON, "Золотое яблоко", Items.GOLDEN_APPLE, 1);
        item(UNCOMMON, "Динамит «подарочек»", Items.TNT, 4);
        item(UNCOMMON, "Ведро лавы (осторожно!)", Items.LAVA_BUCKET, 1);
        item(UNCOMMON, "Фейерверки", Items.FIREWORK_ROCKET, 8);
        item(UNCOMMON, "Щит", Items.SHIELD, 1);
        item(UNCOMMON, "Лук", Items.BOW, 1);

        mob(UNCOMMON, "Скелеты-танцоры", EntityType.SKELETON, 3);
        mob(UNCOMMON, "Крипер в гости", EntityType.CREEPER, 1);
        mob(UNCOMMON, "Эндермен-незнакомец", EntityType.ENDERMAN, 1);
        mob(UNCOMMON, "Попугаи", EntityType.PARROT, 3);
        mob(UNCOMMON, "Волчья стая", EntityType.WOLF, 3);
        mob(UNCOMMON, "Житель-торгаш", EntityType.VILLAGER, 1);

        // ══════════ РЕДКИЕ ══════════
        add(RARE, "Каменная клетка", "Ты заперт в каменной клетке. Выбирайся!", Fates::cage);
        add(RARE, "Удар молнии", "Молния бьёт прямо в тебя.", p -> strike(p, 0, 0));
        add(RARE, "Небесный десант", "Тебя подбрасывает на 80 блоков, падать мягко.", p -> {
            p.requestTeleport(p.getX(), p.getY() + 80, p.getZ());
            eff(p, SLOW_FALLING, 25, 0);
        });
        add(RARE, "Взрыв под ногами", "Взрыв прямо под тобой.", p -> boom(p, 0, 0, 3f));
        add(RARE, "Далёкий край", "Тебя уносит на 80 блоков.", p -> teleportRandom(p, 80));
        add(RARE, "Мини-апокалипсис", "Сверху падает динамит.", p -> tnt(p, 3, 60));
        add(RARE, "Опыт +15", "Ты получаешь 15 уровней.", p -> p.addExperienceLevels(15));
        add(RARE, "На волоске", "Здоровье падает до 2 сердец.", p -> p.setHealth(4f));
        add(RARE, "Всё прахом", "Ты роняешь весь инвентарь.", p -> p.getInventory().dropAll());
        add(RARE, "Сундук богача", "Рядом появляются два сундука с добром.", p -> {
            treasureChest(p);
            treasureChest(p);
        });
        add(RARE, "Меч судьбы", "Алмазный меч с острой заточкой.", p -> {
            ItemStack s = named(Items.DIAMOND_SWORD, 1, "Меч судьбы");
            ench(p, s, Enchantments.SHARPNESS, 3);
            give(p, s);
        });
        addP(RARE, "Друг в клетке", "Друг заперт в каменной клетке.", Fates::cage);
        addP(RARE, "Дождь из динамита для друга", "Над другом падает динамит.", f -> tnt(f, 4, 60));
        addP(RARE, "Крипер для друга", "К другу в гости заходит крипер.", f -> spawn(f, EntityType.CREEPER, 2));
        add(RARE, "Поменяйтесь местами", "Вы с другом меняетесь местами.", p -> {
            ServerPlayerEntity f = Manager.partner(p);
            if (f != null) swapPositions(p, f);
            else teleportRandom(p, 25);
        });
        add(RARE, "Поменяйтесь инвентарями", "Вы с другом полностью меняетесь инвентарями!", p -> {
            ServerPlayerEntity f = Manager.partner(p);
            if (f != null) swapInventories(p, f);
            else p.getInventory().dropAll();
        });
        add(RARE, "Принудительная донорская акция", "Ты теряешь случайный орган, но получаешь предметы взамен.",
                Manager::forceSellRandomOrgan);
        add(UNCOMMON, "Лёгкая ампутация", "Случайный орган удаляется, взамен случайный лут.", Manager::forceSellRandomOrgan);
        add(COMMON, "Анализы не помогли", "Врачи без спроса забирают случайный орган.", Manager::forceSellRandomOrgan);
        add(RARE, "Двойная операция", "Сразу два случайных органа удаляются!", p -> Manager.removeRandomOrgans(p, 2));
        add(EPIC, "Органный шторм", "Три случайных органа улетают, лут тоже случайный.", p -> Manager.removeRandomOrgans(p, 3));
        add(LEGENDARY, "Разбор на запчасти", "Пять случайных органов удаляются разом!", p -> Manager.removeRandomOrgans(p, 5));

        fx(RARE, "Скорость ветра", SPEED, 120, 3);
        fx(RARE, "Сила воина", STRENGTH, 90, 2);
        fx(RARE, "Железная кожа", RESISTANCE, 90, 2);
        fx(RARE, "Золотой щит", ABSORPTION, 120, 4);
        fx(RARE, "Иссушение", WITHER, 8, 1);
        fx(RARE, "Дурное знамение", BAD_OMEN, 300, 1);
        fx(RARE, "Невидимка", INVISIBILITY, 180, 0);
        fx(RARE, "Вознесение", LEVITATION, 8, 2);

        item(RARE, "Мешок алмазов", Items.DIAMOND, 8);
        item(RARE, "Алмазный меч", Items.DIAMOND_SWORD, 1);
        item(RARE, "Алмазная кирка", Items.DIAMOND_PICKAXE, 1);
        item(RARE, "Тотем бессмертия", Items.TOTEM_OF_UNDYING, 1);
        item(RARE, "Обломки незерита", Items.NETHERITE_SCRAP, 4);
        item(RARE, "Жемчужная связка", Items.ENDER_PEARL, 12);
        item(RARE, "Золотые яблоки", Items.GOLDEN_APPLE, 4);
        item(RARE, "Изумрудные блоки", Items.EMERALD_BLOCK, 2);

        mob(RARE, "Орда зомби", EntityType.ZOMBIE, 8);
        mob(RARE, "Стая скелетов", EntityType.SKELETON, 6);
        mob(RARE, "Минное поле", EntityType.CREEPER, 4);
        mob(RARE, "Шабаш ведьм", EntityType.WITCH, 3);
        mob(RARE, "Разбойники", EntityType.PILLAGER, 3);
        mob(RARE, "Серебрянки", EntityType.SILVERFISH, 8);

        // ══════════ ЭПИЧЕСКИЕ ══════════
        add(EPIC, "Дождь из TNT", "С неба падает динамит!", p -> tnt(p, 10, 70));
        add(EPIC, "Гроза и ночь", "Наступает полночь с грозой, рядом бьют молнии.", p -> {
            w(p).setTimeOfDay(18000);
            w(p).setWeather(0, 9000, true, true);
            strike(p, 6, 0);
            strike(p, -6, 3);
        });
        add(EPIC, "Опыт +30", "Ты получаешь 30 уровней.", p -> p.addExperienceLevels(30));
        add(EPIC, "Острый как бритва", "Меч: заточка V, огонь, добыча.", p -> {
            ItemStack s = named(Items.DIAMOND_SWORD, 1, "Клинок рулетки");
            ench(p, s, Enchantments.SHARPNESS, 5);
            ench(p, s, Enchantments.FIRE_ASPECT, 2);
            ench(p, s, Enchantments.LOOTING, 3);
            give(p, s);
        });
        add(EPIC, "Кирка шахтёра", "Эффективность V, прочность III, удача III.", p -> {
            ItemStack s = named(Items.DIAMOND_PICKAXE, 1, "Кирка рулетки");
            ench(p, s, Enchantments.EFFICIENCY, 5);
            ench(p, s, Enchantments.UNBREAKING, 3);
            ench(p, s, Enchantments.FORTUNE, 3);
            give(p, s);
        });
        add(EPIC, "Алмазный комплект", "Полный комплект алмазной брони с защитой.", p -> {
            Item[] arm = {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS};
            for (Item it : arm) {
                ItemStack s = new ItemStack(it);
                ench(p, s, Enchantments.PROTECTION, 3);
                give(p, s);
            }
        });
        add(EPIC, "Крылья и ракеты", "Элитры и стак фейерверков.", p -> {
            give(p, new ItemStack(Items.ELYTRA));
            give(p, new ItemStack(Items.FIREWORK_ROCKET, 32));
        });
        add(EPIC, "На волосок от смерти", "Остаётся 1 сердце.", p -> p.setHealth(2f));
        add(EPIC, "Поменяйтесь здоровьем", "Вы с другом меняетесь здоровьем.", p -> {
            ServerPlayerEntity f = Manager.partner(p);
            if (f == null) {
                p.setHealth(Math.max(2f, p.getHealth() / 2f));
                return;
            }
            float a = p.getHealth(), b = f.getHealth();
            p.setHealth(Math.min(b, p.getMaxHealth()));
            f.setHealth(Math.min(a, f.getMaxHealth()));
        });

        fx(EPIC, "Неуязвимость", RESISTANCE, 60, 4);
        fx(EPIC, "Бог скорости", SPEED, 120, 5);
        fx(EPIC, "Сила титана", STRENGTH, 120, 4);
        fx(EPIC, "Бешеный шахтёр", HASTE, 180, 4);
        fx(EPIC, "Космический прыжок", JUMP_BOOST, 60, 9);
        fx(EPIC, "Кровавая луна", WITHER, 12, 2);

        item(EPIC, "Незеритовый слиток", Items.NETHERITE_INGOT, 3);
        item(EPIC, "Алмазные блоки", Items.DIAMOND_BLOCK, 3);
        item(EPIC, "Зачарованное яблоко", Items.ENCHANTED_GOLDEN_APPLE, 2);
        item(EPIC, "Два тотема", Items.TOTEM_OF_UNDYING, 2);
        item(EPIC, "Трезубец", Items.TRIDENT, 1);
        item(EPIC, "Булава", Items.MACE, 1);
        item(EPIC, "Незеритовая кирка", Items.NETHERITE_PICKAXE, 1);

        mob(EPIC, "Апокалипсис зомби", EntityType.ZOMBIE, 20);
        mob(EPIC, "Рой криперов", EntityType.CREEPER, 10);
        mob(EPIC, "Опустошитель", EntityType.RAVAGER, 1);
        mob(EPIC, "Заклинатель", EntityType.EVOKER, 1);
        mob(EPIC, "Железные стражи", EntityType.IRON_GOLEM, 3);

        // ══════════ ЛЕГЕНДАРНЫЕ ══════════
        add(LEGENDARY, "Конец света", "Молнии, взрывы и динамит — всё сразу.", p -> {
            for (int i = 0; i < 6; i++) strike(p, RNG.nextInt(17) - 8, RNG.nextInt(17) - 8);
            boom(p, 4, 4, 3f);
            boom(p, -4, -4, 3f);
            tnt(p, 15, 80);
        });
        add(LEGENDARY, "Воскрешение", "Полное исцеление, щит и тотем.", p -> {
            p.setHealth(p.getMaxHealth());
            p.getHungerManager().setFoodLevel(20);
            eff(p, ABSORPTION, 120, 4);
            eff(p, REGENERATION, 60, 2);
            give(p, new ItemStack(Items.TOTEM_OF_UNDYING));
        });
        add(LEGENDARY, "Бог на пять минут", "Сила, скорость, регенерация и неуязвимость.", p -> {
            eff(p, STRENGTH, 300, 3);
            eff(p, SPEED, 300, 3);
            eff(p, REGENERATION, 300, 2);
            eff(p, RESISTANCE, 300, 3);
            eff(p, HASTE, 300, 3);
            eff(p, JUMP_BOOST, 300, 3);
        });
        add(LEGENDARY, "Королевская милость", "Ты получаешь 50 уровней.", p -> p.addExperienceLevels(50));
        add(LEGENDARY, "Полный незерит", "Комплект незеритовой брони и меч.", p -> {
            Item[] it = {Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS,
                    Items.NETHERITE_BOOTS, Items.NETHERITE_SWORD};
            for (Item i : it) give(p, new ItemStack(i));
        });
        add(LEGENDARY, "Меч-легенда", "Незеритовый меч с лучшими зачарованиями.", p -> {
            ItemStack s = named(Items.NETHERITE_SWORD, 1, "Указ рулетки");
            ench(p, s, Enchantments.SHARPNESS, 5);
            ench(p, s, Enchantments.FIRE_ASPECT, 2);
            ench(p, s, Enchantments.LOOTING, 3);
            ench(p, s, Enchantments.UNBREAKING, 3);
            give(p, s);
        });
        add(LEGENDARY, "Чудо-исцеление", "Все твои органы мгновенно возвращаются бесплатно!", Manager::restoreAllOrgans);
        add(LEGENDARY, "Нашествие Хранителя", "ОПАСНО! Рядом появляется Страж (Warden).", p -> spawn(p, EntityType.WARDEN, 1));
        add(LEGENDARY, "Лотерея века", "Ты и друг получаете по 5 алмазных блоков!", p -> {
            give(p, new ItemStack(Items.DIAMOND_BLOCK, 5));
            ServerPlayerEntity f = Manager.partner(p);
            if (f != null) give(f, new ItemStack(Items.DIAMOND_BLOCK, 5));
        });

        item(LEGENDARY, "Маяк", Items.BEACON, 1);
        item(LEGENDARY, "Звезда Незера", Items.NETHER_STAR, 2);
        item(LEGENDARY, "Яйцо дракона", Items.DRAGON_EGG, 1);
        item(LEGENDARY, "Яблочный бог", Items.ENCHANTED_GOLDEN_APPLE, 8);
        item(LEGENDARY, "Четыре тотема", Items.TOTEM_OF_UNDYING, 4);
        item(LEGENDARY, "Алмазная гора", Items.DIAMOND_BLOCK, 16);
        item(LEGENDARY, "Незеритовый запас", Items.NETHERITE_INGOT, 8);
    }
}
