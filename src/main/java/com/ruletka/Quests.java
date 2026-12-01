package com.ruletka;

import static com.ruletka.Tier.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.stat.Stats;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Задания: выполнил — получи награду, провалил — получи наказание. */
public final class Quests {
    /** 0 — идёт, 1 — выполнено, -1 — провалено. */
    @FunctionalInterface
    private interface Checker {
        int check(ServerPlayerEntity p);
    }

    private record Def(String name, String desc, int seconds, boolean surviveWins, int reward,
                       Function<ServerPlayerEntity, Checker> make) {}

    public static final class Active {
        final Def def;
        final Checker checker;
        int ticksLeft;

        Active(Def def, Checker checker) {
            this.def = def;
            this.checker = checker;
            this.ticksLeft = def.seconds() * 20;
        }

        public String name() {
            return def.name();
        }

        public int secondsLeft() {
            return Math.max(0, ticksLeft / 20);
        }
    }

    private static final Map<UUID, Active> ACTIVE = new HashMap<>();

    private Quests() {}

    public static Active get(ServerPlayerEntity p) {
        return ACTIVE.get(p.getUuid());
    }

    public static void clear() {
        ACTIVE.clear();
    }

    // ───────────── статистика и счётчики ─────────────

    private static int jumps(ServerPlayerEntity p) {
        return p.getStatHandler().getStat(Stats.CUSTOM.getOrCreateStat(Stats.JUMP));
    }

    private static int kills(ServerPlayerEntity p) {
        return p.getStatHandler().getStat(Stats.CUSTOM.getOrCreateStat(Stats.MOB_KILLS));
    }

    private static int damageTaken(ServerPlayerEntity p) {
        return p.getStatHandler().getStat(Stats.CUSTOM.getOrCreateStat(Stats.DAMAGE_TAKEN));
    }

    private static int stat(ServerPlayerEntity p, net.minecraft.util.Identifier id) {
        return p.getStatHandler().getStat(Stats.CUSTOM.getOrCreateStat(id));
    }

    private static int countTag(ServerPlayerEntity p, TagKey<Item> tag) {
        int n = 0;
        for (int i = 0; i < p.getInventory().size(); i++) {
            ItemStack s = p.getInventory().getStack(i);
            if (s.isIn(tag)) n += s.getCount();
        }
        return n;
    }

    // ───────────── регистрация заданий ─────────────

    private static void q(Tier t, String name, String desc, int sec, boolean surviveWins, boolean partner, int reward,
                          Function<ServerPlayerEntity, Checker> make) {
        Def d = new Def(name, desc, sec, surviveWins, reward, make);
        Entries.add(Entries.Kind.QUEST, t, name, desc + " (" + sec + " сек)", partner, p -> begin(p, d));
    }

    private static void qItem(Tier t, String name, String desc, Item item, int n, int sec, int reward) {
        q(t, name, desc, sec, false, false, reward, p -> pl -> pl.getInventory().count(item) >= n ? 1 : 0);
    }

    public static void register() {
        // ── «не делай» (выживи — получи награду)
        q(COMMON, "Не прыгай!", "Не прыгай ни разу.", 40, true, false, 150, p -> {
            int base = jumps(p);
            return pl -> jumps(pl) > base ? -1 : 0;
        });
        q(COMMON, "Не бегай!", "Не бегай (спринт запрещён).", 40, true, false, 150, p -> pl -> pl.isSprinting() ? -1 : 0);
        q(UNCOMMON, "Замри!", "Не двигайся с места.", 12, true, false, 250, p -> {
            Vec3d s = p.getPos();
            return pl -> pl.getPos().distanceTo(s) > 1.3 ? -1 : 0;
        });
        q(UNCOMMON, "Не смотри на небо", "Не поднимай взгляд вверх.", 30, true, false, 250,
                p -> pl -> pl.getPitch() < -30f ? -1 : 0);
        q(UNCOMMON, "Железная выдержка", "Не получай урон.", 60, true, false, 400, p -> {
            int base = damageTaken(p);
            return pl -> damageTaken(pl) > base ? -1 : 0;
        });

        // ── «сделай»
        q(COMMON, "Прыгай как кролик", "Подпрыгни 20 раз.", 25, false, false, 150, p -> {
            int base = jumps(p);
            return pl -> jumps(pl) - base >= 20 ? 1 : 0;
        });
        q(UNCOMMON, "Приседай!", "Просиди в приседе 15 секунд суммарно.", 30, false, false, 250, p -> {
            int[] t = {0};
            return pl -> {
                if (pl.isSneaking()) t[0]++;
                return t[0] >= 300 ? 1 : 0;
            };
        });
        q(UNCOMMON, "Танцуй!", "Покрутись на 5 оборотов.", 25, false, false, 250, p -> {
            float[] last = {p.getYaw()};
            double[] sum = {0};
            return pl -> {
                float y = pl.getYaw();
                sum[0] += Math.abs(MathHelper.wrapDegrees(y - last[0]));
                last[0] = y;
                return sum[0] >= 1800 ? 1 : 0;
            };
        });
        q(RARE, "Охота на мобов", "Убей 3 моба.", 90, false, false, 500, p -> {
            int base = kills(p);
            return pl -> kills(pl) - base >= 3 ? 1 : 0;
        });
        q(UNCOMMON, "Покоритель вершин", "Поднимись на 10 блоков вверх.", 45, false, false, 300, p -> {
            double y0 = p.getY();
            return pl -> pl.getY() >= y0 + 10 ? 1 : 0;
        });
        q(UNCOMMON, "Копатель", "Спустись на 8 блоков вниз.", 60, false, false, 300, p -> {
            double y0 = p.getY();
            return pl -> pl.getY() <= y0 - 8 ? 1 : 0;
        });
        q(UNCOMMON, "Марафон", "Отойди на 80 блоков от места старта.", 60, false, false, 350, p -> {
            Vec3d s = p.getPos();
            return pl -> Math.hypot(pl.getX() - s.x, pl.getZ() - s.z) >= 80 ? 1 : 0;
        });

        // ── принеси предмет
        qItem(COMMON, "Булыжный бизнес", "Принеси 16 булыжника.", Items.COBBLESTONE, 16, 90, 150);
        qItem(COMMON, "Яичница", "Собери 3 яйца.", Items.EGG, 3, 120, 200);
        qItem(COMMON, "Перья для подушки", "Собери 5 перьев.", Items.FEATHER, 5, 120, 200);
        qItem(UNCOMMON, "Железная дорога", "Принеси 3 железных слитка.", Items.IRON_INGOT, 3, 120, 300);
        qItem(UNCOMMON, "Золотая лихорадка", "Принеси 3 золотых слитка.", Items.GOLD_INGOT, 3, 150, 400);
        qItem(RARE, "Алмаз или смерть", "Принеси 1 алмаз.", Items.DIAMOND, 1, 240, 900);
        qItem(COMMON, "Водохлёб", "Принеси ведро воды.", Items.WATER_BUCKET, 1, 90, 150);
        q(COMMON, "Дровосек", "Собери 8 брёвен любого дерева.", 90, false, false, 200,
                p -> pl -> countTag(pl, ItemTags.LOGS) >= 8 ? 1 : 0);
        q(COMMON, "Цветы для мамы", "Собери 3 цветка.", 90, false, false, 200,
                p -> pl -> countTag(pl, ItemTags.FLOWERS) >= 3 ? 1 : 0);

        // ── с другом
        q(UNCOMMON, "Беги к другу!", "Подойди к другу ближе чем на 3 блока.", 60, false, true, 300, p -> pl -> {
            ServerPlayerEntity f = Manager.partner(pl);
            return f != null && f.distanceTo(pl) <= 3 ? 1 : 0;
        });
        q(RARE, "Обнимашки", "Простой рядом с другом 10 секунд подряд.", 90, false, true, 600, p -> {
            int[] t = {0};
            return pl -> {
                ServerPlayerEntity f = Manager.partner(pl);
                if (f != null && f.distanceTo(pl) <= 3) t[0]++;
                else t[0] = 0;
                return t[0] >= 200 ? 1 : 0;
            };
        });

        // ── ещё «не делай»
        q(COMMON, "Не приседай!", "Не приседай ни разу.", 40, true, false, 150, p -> pl -> pl.isSneaking() ? -1 : 0);
        q(COMMON, "Не смотри вниз", "Не опускай взгляд вниз.", 30, true, false, 150, p -> pl -> pl.getPitch() > 35f ? -1 : 0);
        q(UNCOMMON, "Не ешь!", "Не ешь ничего.", 60, true, false, 250, p -> {
            int base = p.getHungerManager().getFoodLevel();
            return pl -> pl.getHungerManager().getFoodLevel() > base ? -1 : 0;
        });
        q(UNCOMMON, "Не плавай", "Не заходи в воду.", 45, true, false, 250, p -> pl -> pl.isTouchingWater() ? -1 : 0);
        q(UNCOMMON, "Статуя", "Не двигай мышкой и не ходи.", 15, true, false, 250, p -> {
            Vec3d s = p.getPos();
            float yaw = p.getYaw();
            return pl -> pl.getPos().distanceTo(s) > 1.0 || Math.abs(MathHelper.wrapDegrees(pl.getYaw() - yaw)) > 25f ? -1 : 0;
        });

        // ── ещё «сделай»
        q(COMMON, "Ходок", "Пройди 30 блоков пешком.", 60, false, false, 150, p -> {
            int base = stat(p, Stats.WALK_ONE_CM);
            return pl -> stat(pl, Stats.WALK_ONE_CM) - base >= 3000 ? 1 : 0;
        });
        q(UNCOMMON, "Спринтер", "Пробеги 60 блоков в спринте.", 60, false, false, 300, p -> {
            int base = stat(p, Stats.SPRINT_ONE_CM);
            return pl -> stat(pl, Stats.SPRINT_ONE_CM) - base >= 6000 ? 1 : 0;
        });
        q(UNCOMMON, "Супер-кролик", "Подпрыгни 40 раз.", 45, false, false, 300, p -> {
            int base = jumps(p);
            return pl -> jumps(pl) - base >= 40 ? 1 : 0;
        });
        q(UNCOMMON, "Карусель", "Покрутись на 10 оборотов.", 40, false, false, 300, p -> {
            float[] last = {p.getYaw()};
            double[] sum = {0};
            return pl -> {
                float y = pl.getYaw();
                sum[0] += Math.abs(MathHelper.wrapDegrees(y - last[0]));
                last[0] = y;
                return sum[0] >= 3600 ? 1 : 0;
            };
        });
        q(UNCOMMON, "Купание", "Побудь в воде 10 секунд суммарно.", 90, false, false, 300, p -> {
            int[] t = {0};
            return pl -> {
                if (pl.isTouchingWater()) t[0]++;
                return t[0] >= 200 ? 1 : 0;
            };
        });
        q(UNCOMMON, "Бездна", "Спустись на 15 блоков вниз.", 90, false, false, 400, p -> {
            double y0 = p.getY();
            return pl -> pl.getY() <= y0 - 15 ? 1 : 0;
        });
        q(RARE, "Небоскрёб", "Поднимись на 20 блоков вверх.", 90, false, false, 600, p -> {
            double y0 = p.getY();
            return pl -> pl.getY() >= y0 + 20 ? 1 : 0;
        });
        q(RARE, "Дальний поход", "Отойди на 150 блоков от старта.", 120, false, false, 700, p -> {
            Vec3d s = p.getPos();
            return pl -> Math.hypot(pl.getX() - s.x, pl.getZ() - s.z) >= 150 ? 1 : 0;
        });
        q(RARE, "Зачистка", "Убей 6 мобов.", 150, false, false, 800, p -> {
            int base = kills(p);
            return pl -> kills(pl) - base >= 6 ? 1 : 0;
        });
        q(EPIC, "Резня", "Убей 12 мобов.", 240, false, false, 1500, p -> {
            int base = kills(p);
            return pl -> kills(pl) - base >= 12 ? 1 : 0;
        });

        // ── ещё «принеси предмет»
        qItem(COMMON, "Палочки-выручалочки", "Собери 16 палок.", Items.STICK, 16, 90, 150);
        qItem(COMMON, "Угольщик", "Принеси 8 угля.", Items.COAL, 8, 120, 200);
        qItem(COMMON, "Хлеб насущный", "Принеси 3 хлеба.", Items.BREAD, 3, 120, 200);
        qItem(COMMON, "Пляжный отдых", "Собери 16 песка.", Items.SAND, 16, 90, 150);
        qItem(COMMON, "Земляной червь", "Собери 32 земли.", Items.DIRT, 32, 90, 150);
        qItem(COMMON, "Нитки", "Собери 4 нитки.", Items.STRING, 4, 150, 200);
        qItem(COMMON, "Костяной склад", "Собери 4 кости.", Items.BONE, 4, 150, 200);
        qItem(COMMON, "Факелы", "Принеси 8 факелов.", Items.TORCH, 8, 120, 200);
        qItem(UNCOMMON, "Красная пыль", "Принеси 8 красной пыли.", Items.REDSTONE, 8, 150, 300);
        qItem(UNCOMMON, "Синий камень", "Принеси 8 лазурита.", Items.LAPIS_LAZULI, 8, 180, 300);
        qItem(UNCOMMON, "Медный монолог", "Принеси 6 медных слитков.", Items.COPPER_INGOT, 6, 150, 300);
        qItem(UNCOMMON, "Порох", "Принеси 3 пороха.", Items.GUNPOWDER, 3, 180, 350);
        qItem(UNCOMMON, "Железная рука", "Принеси 8 железных слитков.", Items.IRON_INGOT, 8, 180, 450);
        qItem(RARE, "Изумрудная мечта", "Принеси 1 изумруд.", Items.EMERALD, 1, 240, 800);
        qItem(RARE, "Три алмаза", "Принеси 3 алмаза.", Items.DIAMOND, 3, 300, 1200);
        qItem(RARE, "Обсидиановый вызов", "Принеси 1 обсидиан.", Items.OBSIDIAN, 1, 240, 600);
        qItem(EPIC, "Жемчужина", "Принеси жемчуг Края.", Items.ENDER_PEARL, 1, 300, 1500);
        qItem(EPIC, "Золотое яблоко", "Принеси золотое яблоко.", Items.GOLDEN_APPLE, 1, 300, 1500);
        qItem(LEGENDARY, "Незерит или смерть", "Принеси 1 незеритовый обломок.", Items.NETHERITE_SCRAP, 1, 420, 3000);
        q(COMMON, "Доски!", "Собери 16 досок любого дерева.", 90, false, false, 200,
                p -> pl -> countTag(pl, ItemTags.PLANKS) >= 16 ? 1 : 0);
        q(COMMON, "Овечья шерсть", "Собери 3 шерсти любого цвета.", 120, false, false, 200,
                p -> pl -> countTag(pl, ItemTags.WOOL) >= 3 ? 1 : 0);
        q(COMMON, "Озеленитель", "Собери 3 саженца.", 120, false, false, 200,
                p -> pl -> countTag(pl, ItemTags.SAPLINGS) >= 3 ? 1 : 0);

        // ── ещё с другом
        q(UNCOMMON, "Держись рядом", "Будь рядом с другом (до 5 блоков) 15 секунд подряд.", 90, false, true, 400, p -> {
            int[] t = {0};
            return pl -> {
                ServerPlayerEntity f = Manager.partner(pl);
                if (f != null && f.distanceTo(pl) <= 5) t[0]++;
                else t[0] = 0;
                return t[0] >= 300 ? 1 : 0;
            };
        });
        q(RARE, "Разбежались", "Разойдитесь с другом на 40 блоков.", 90, false, true, 600, p -> pl -> {
            ServerPlayerEntity f = Manager.partner(pl);
            return f != null && f.distanceTo(pl) >= 40 ? 1 : 0;
        });
        q(RARE, "Не отходи от друга", "Не отходи от друга дальше 10 блоков.", 45, true, true, 600, p -> pl -> {
            ServerPlayerEntity f = Manager.partner(pl);
            return f != null && f.distanceTo(pl) > 10 ? -1 : 0;
        });
    }

    // ───────────── ход задания ─────────────

    private static void begin(ServerPlayerEntity p, Def d) {
        if (ACTIVE.containsKey(p.getUuid())) {
            p.sendMessage(Text.literal("Старое задание отменено.").formatted(Formatting.GRAY), false);
        }
        ACTIVE.put(p.getUuid(), new Active(d, d.make().apply(p)));
        p.sendMessage(Text.literal("★ ЗАДАНИЕ: ").formatted(Formatting.GOLD, Formatting.BOLD)
                .append(Text.literal(d.name() + " — " + d.desc() + " (" + d.seconds() + " сек). ").formatted(Formatting.YELLOW))
                .append(Text.literal("Провал = наказание!").formatted(Formatting.RED)), false);
    }

    public static void tick(MinecraftServer server) {
        if (ACTIVE.isEmpty()) return;
        List<ServerPlayerEntity> players = server.getPlayerManager().getPlayerList();
        for (ServerPlayerEntity p : players) {
            Active a = ACTIVE.get(p.getUuid());
            if (a == null || !p.isAlive()) continue;
            a.ticksLeft--;
            int r = a.checker.check(p);
            if (r == 0 && a.ticksLeft <= 0) r = a.def.surviveWins() ? 1 : -1;
            if (r == 1) {
                ACTIVE.remove(p.getUuid());
                success(p, a.def);
            } else if (r == -1) {
                ACTIVE.remove(p.getUuid());
                fail(p, a.def);
            }
        }
        ACTIVE.keySet().removeIf(id -> server.getPlayerManager().getPlayer(id) == null);
    }

    private static void success(ServerPlayerEntity p, Def d) {
        for (ItemStack s : Values.payout((long) d.reward() * Values.K)) p.getInventory().offerOrDrop(s);
        p.sendMessage(Text.literal("✔ Задание выполнено: " + d.name() + "! Награда получена.")
                .formatted(Formatting.GREEN, Formatting.BOLD), false);
        p.getServerWorld().playSound(null, p.getBlockPos(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,
                SoundCategory.PLAYERS, 1f, 1f);
    }

    private static void fail(ServerPlayerEntity p, Def d) {
        p.sendMessage(Text.literal("✘ Задание провалено: " + d.name() + ". Получай наказание!")
                .formatted(Formatting.RED, Formatting.BOLD), false);
        Fates.punish(p);
    }
}
