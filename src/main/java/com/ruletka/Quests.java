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
        for (ItemStack s : Values.payout(d.reward())) p.getInventory().offerOrDrop(s);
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
