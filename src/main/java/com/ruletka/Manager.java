package com.ruletka;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.WorldSavePath;

/** Серверная логика: таймер рулетки, режимы, органы, апгрейдер, сохранение. */
public final class Manager {
    private static final int APPLY_DELAY = 105;   // тиков до применения судьбы (рулетка крутится ~5 сек)
    private static final int UPGRADE_DELAY = 105; // тиков до выдачи результата апгрейдера
    private static final Random RNG = new Random();

    private static MinecraftServer server;
    private static Path file;

    private static boolean solo = false;
    private static int intervalSec = 20;
    private static int ticks = 0;

    private static final Map<UUID, Integer> MISSING = new HashMap<>();
    private static final Set<UUID> GIVEN = new HashSet<>();
    private static final Map<UUID, Integer> UPGRADE_BUSY = new HashMap<>();
    private static final List<Task> TASKS = new ArrayList<>();

    private static final class Task {
        int left;
        final Runnable run;

        Task(int left, Runnable run) {
            this.left = left;
            this.run = run;
        }
    }

    private Manager() {}

    // ───────────── жизненный цикл ─────────────

    public static void onStart(MinecraftServer s) {
        server = s;
        MISSING.clear();
        GIVEN.clear();
        TASKS.clear();
        UPGRADE_BUSY.clear();
        Quests.clear();
        solo = false;
        ticks = 0;
        file = s.getSavePath(WorldSavePath.ROOT).resolve("ruletka.json");
        load();
    }

    public static void onStop(MinecraftServer s) {
        save();
        TASKS.clear();
        Quests.clear();
        server = null;
    }

    public static void onJoin(ServerPlayerEntity p) {
        if (solo && GIVEN.add(p.getUuid())) {
            p.getInventory().offerOrDrop(new ItemStack(Ruletka.MARKET_ITEM));
            p.sendMessage(Text.literal("Ты получил Чёрный рынок органов. Поставь его и нажми ПКМ.")
                    .formatted(Formatting.GOLD), false);
            save();
        }
        sendOrganState(p, false);
    }

    public static void later(int ticks, Runnable r) {
        TASKS.add(new Task(ticks, r));
    }

    // ───────────── режимы ─────────────

    public static boolean isSolo() {
        return solo;
    }

    public static void setSolo(boolean v, ServerPlayerEntity who) {
        solo = v;
        if (v && who != null && GIVEN.add(who.getUuid())) {
            who.getInventory().offerOrDrop(new ItemStack(Ruletka.MARKET_ITEM));
        }
        ticks = 0;
        save();
    }

    public static void setInterval(int sec) {
        intervalSec = sec;
        ticks = 0;
    }

    public static List<ServerPlayerEntity> players() {
        List<ServerPlayerEntity> out = new ArrayList<>();
        if (server == null) return out;
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (!p.isSpectator()) out.add(p);
        }
        return out;
    }

    private static boolean enabled() {
        int n = players().size();
        return solo ? n >= 1 : n >= 2;
    }

    public static ServerPlayerEntity partner(ServerPlayerEntity p) {
        List<ServerPlayerEntity> others = new ArrayList<>();
        for (ServerPlayerEntity q : players()) {
            if (q != p) others.add(q);
        }
        return others.isEmpty() ? null : others.get(RNG.nextInt(others.size()));
    }

    // ───────────── тик ─────────────

    public static void tick(MinecraftServer s) {
        if (!TASKS.isEmpty()) {
            List<Task> due = new ArrayList<>();
            for (Task t : TASKS) {
                if (--t.left <= 0) due.add(t);
            }
            TASKS.removeAll(due);
            for (Task t : due) {
                try {
                    t.run.run();
                } catch (Exception e) {
                    Ruletka.LOGGER.error("Ошибка отложенной задачи", e);
                }
            }
        }

        boolean on = enabled();
        if (on) {
            ticks++;
            if (ticks >= intervalSec * 20) {
                ticks = 0;
                roll();
            }
        } else {
            ticks = 0;
        }

        Quests.tick(s);

        boolean sec = s.getTicks() % 20 == 0;
        if (sec) {
            for (ServerPlayerEntity p : s.getPlayerManager().getPlayerList()) {
                int mask = MISSING.getOrDefault(p.getUuid(), 0);
                if (mask != 0 && p.isAlive()) Organs.tickPranks(p, mask);
                Quests.Active a = Quests.get(p);
                int left = Math.max(0, intervalSec - ticks / 20);
                ServerPlayNetworking.send(p, new SyncPayload(left, intervalSec, !on,
                        a == null ? "" : a.name(), a == null ? 0 : a.secondsLeft()));
            }
        }
    }

    // ───────────── рулетка ─────────────

    private static Entries.Entry pick(boolean partnerOk) {
        Map<Tier, List<Entries.Entry>> pools = new EnumMap<>(Tier.class);
        // 50% судьба / 50% задание
        Entries.Kind kind = RNG.nextBoolean() ? Entries.Kind.FATE : Entries.Kind.QUEST;
        for (Entries.Entry e : Entries.ALL) {
            if (e.kind() != kind) continue;
            if (e.needsPartner() && !partnerOk) continue;
            pools.computeIfAbsent(e.tier(), k -> new ArrayList<>()).add(e);
        }
        int total = 0;
        for (Tier t : pools.keySet()) total += t.chance;
        int roll = RNG.nextInt(total);
        for (Map.Entry<Tier, List<Entries.Entry>> en : pools.entrySet()) {
            roll -= en.getKey().chance;
            if (roll < 0) {
                List<Entries.Entry> l = en.getValue();
                return l.get(RNG.nextInt(l.size()));
            }
        }
        return Entries.ALL.get(0);
    }

    public static void roll() {
        List<ServerPlayerEntity> pl = players();
        if (pl.isEmpty()) return;
        Entries.Entry e = pick(pl.size() >= 2);
        ServerPlayerEntity victim = pl.get(RNG.nextInt(pl.size()));
        int seed = RNG.nextInt();
        String vn = victim.getName().getString();
        for (ServerPlayerEntity q : pl) {
            ServerPlayNetworking.send(q, new RoulettePayload(e.id(), seed, vn));
        }
        UUID id = victim.getUuid();
        later(APPLY_DELAY, () -> {
            if (server == null) return;
            ServerPlayerEntity v = server.getPlayerManager().getPlayer(id);
            if (v != null && v.isAlive()) apply(v, e);
        });
    }

    private static void apply(ServerPlayerEntity p, Entries.Entry e) {
        try {
            e.action().accept(p);
        } catch (Exception ex) {
            Ruletka.LOGGER.error("Ошибка записи " + e.name(), ex);
        }
        String kind = e.kind() == Entries.Kind.QUEST ? "ЗАДАНИЕ" : "СУДЬБА";
        Text msg = Text.literal("★ " + kind + " для " + p.getName().getString() + ": ").formatted(Formatting.GOLD)
                .append(Text.literal(e.name()).formatted(e.tier().fmt, Formatting.BOLD))
                .append(Text.literal(" — " + e.desc()).formatted(Formatting.GRAY));
        for (ServerPlayerEntity q : players()) q.sendMessage(msg, false);
        p.getServerWorld().playSound(null, p.getBlockPos(), SoundEvents.ENTITY_PLAYER_LEVELUP,
                SoundCategory.PLAYERS, 0.8f, 0.8f + e.tier().ordinal() * 0.15f);
    }

    // ───────────── органы ─────────────

    public static void sendOrganState(ServerPlayerEntity p, boolean open) {
        ServerPlayNetworking.send(p, new OrganStatePayload(MISSING.getOrDefault(p.getUuid(), 0), open));
    }

    private static void giveValue(ServerPlayerEntity p, long value) {
        for (ItemStack s : Values.payout(value)) p.getInventory().offerOrDrop(s);
    }

    public static void forceSellRandomOrgan(ServerPlayerEntity p) {
        removeRandomOrgans(p, 1);
    }

    /** Случайно удаляет n органов, выдаёт случайный лут и пишет на экран, что удалилось. */
    public static void removeRandomOrgans(ServerPlayerEntity p, int n) {
        int mask = MISSING.getOrDefault(p.getUuid(), 0);
        List<Integer> have = new ArrayList<>();
        for (int i = 0; i < Organs.ALL.length; i++) {
            if (!Organs.missing(mask, i)) have.add(i);
        }
        if (have.isEmpty()) {
            p.sendMessage(Text.literal("Органов больше нет. Забирать нечего.").formatted(Formatting.GRAY), false);
            return;
        }
        List<String> names = new ArrayList<>();
        long value = 0;
        for (int k = 0; k < n && !have.isEmpty(); k++) {
            int i = have.remove(RNG.nextInt(have.size()));
            mask |= 1 << i;
            names.add(Organs.ALL[i].name());
            value += Organs.sellValue(i);
        }
        MISSING.put(p.getUuid(), mask);
        List<ItemStack> loot = Values.randomLoot(value);
        for (ItemStack s : loot) p.getInventory().offerOrDrop(s.copy());
        announceRemoval(p, names, loot);
        save();
        sendOrganState(p, false);
    }

    private static void announceRemoval(ServerPlayerEntity p, List<String> names, List<ItemStack> loot) {
        String joined = String.join(", ", names);
        p.networkHandler.sendPacket(new TitleFadeS2CPacket(5, 60, 15));
        p.networkHandler.sendPacket(new SubtitleS2CPacket(Text.literal(joined).formatted(Formatting.YELLOW)));
        p.networkHandler.sendPacket(new TitleS2CPacket(Text.literal("УДАЛЁН ОРГАН!").formatted(Formatting.RED, Formatting.BOLD)));
        MutableText lt = Text.literal("");
        for (int i = 0; i < loot.size(); i++) {
            if (i > 0) lt.append(Text.literal(", "));
            lt.append(Text.literal(loot.get(i).getCount() + "× ")).append(loot.get(i).getName());
        }
        MutableText msg = Text.literal("✂ У " + p.getName().getString() + " удалено: " + joined + ". ")
                .formatted(Formatting.RED)
                .append(Text.literal("Случайный лут: ").formatted(Formatting.GOLD))
                .append(lt.formatted(Formatting.YELLOW));
        for (ServerPlayerEntity q : players()) q.sendMessage(msg, false);
        p.getServerWorld().playSound(null, p.getBlockPos(), SoundEvents.ENTITY_PLAYER_HURT,
                SoundCategory.PLAYERS, 1f, 0.6f);
    }

    public static void restoreAllOrgans(ServerPlayerEntity p) {
        MISSING.put(p.getUuid(), 0);
        p.sendMessage(Text.literal("Все органы на месте!").formatted(Formatting.GREEN), false);
        save();
        sendOrganState(p, false);
    }

    public static void restoreAllEveryone() {
        MISSING.clear();
        save();
        for (ServerPlayerEntity p : players()) sendOrganState(p, false);
    }

    public static void organAction(ServerPlayerEntity p, int organ, boolean sell) {
        if (sell && organ == Organs.ALL.length) {
            removeRandomOrgans(p, 1);
            return;
        }
        if (organ < 0 || organ >= Organs.ALL.length) return;
        int mask = MISSING.getOrDefault(p.getUuid(), 0);
        Organs.Organ o = Organs.ALL[organ];
        boolean miss = Organs.missing(mask, organ);

        if (sell) {
            if (miss) return;
            List<String> one = new ArrayList<>();
            one.add(o.name());
            MISSING.put(p.getUuid(), mask | (1 << organ));
            List<ItemStack> loot = Values.randomLoot(Organs.sellValue(organ));
            for (ItemStack st : loot) p.getInventory().offerOrDrop(st.copy());
            announceRemoval(p, one, loot);
            p.sendMessage(Text.literal("Теперь: " + o.penalty() + ".").formatted(Formatting.RED), false);
        } else {
            if (!miss) return;
            if (!takeItems(p, o.costItem(), o.costCount())) {
                p.sendMessage(Text.literal("Не хватает предметов для возврата органа «" + o.name() + "».")
                        .formatted(Formatting.RED), true);
                return;
            }
            MISSING.put(p.getUuid(), mask & ~(1 << organ));
            p.sendMessage(Text.literal("Орган «" + o.name() + "» возвращён!").formatted(Formatting.GREEN), false);
        }
        save();
        sendOrganState(p, false);
    }

    private static boolean takeItems(ServerPlayerEntity p, Item item, int count) {
        if (p.getInventory().count(item) < count) return false;
        int need = count;
        for (int i = 0; i < p.getInventory().size() && need > 0; i++) {
            ItemStack s = p.getInventory().getStack(i);
            if (s.isOf(item)) {
                int take = Math.min(s.getCount(), need);
                s.decrement(take);
                need -= take;
            }
        }
        return true;
    }

    // ───────────── апгрейдер ─────────────

    // ───────────── страйки ─────────────

    public static final int STRIKE_MIN = 20000;   // минимальная ценность предмета для страйков
    public static final int STRIKE_STEP = 28;     // тиков на одно кручение (клиент показывает так же)

    /** Бонус за серию выигрышей подряд: 1-й x1, 2-й x1.25, ... максимум x3. */
    public static double strikeWeight(int streak) {
        return Math.min(3.0, 1.0 + 0.25 * (streak - 1));
    }

    /** Матожидание суммы весов выигрышей (чтобы награда в среднем равнялась ставке). */
    private static double expectedWeight(int n, double q) {
        double[] dist = new double[n + 2];
        dist[0] = 1;
        double a = 0;
        for (int i = 0; i < n; i++) {
            double[] next = new double[n + 2];
            for (int s = 0; s <= i; s++) {
                if (dist[s] == 0) continue;
                a += dist[s] * q * strikeWeight(s + 1);
                next[s + 1] += dist[s] * q;
                next[0] += dist[s] * (1 - q);
            }
            dist = next;
        }
        return a;
    }

    public static void strike(ServerPlayerEntity p, int tenths, boolean whole, int slot, int strikes) {
        int now = server.getTicks();
        if (UPGRADE_BUSY.getOrDefault(p.getUuid(), 0) > now) return;
        if (slot < 0 || slot >= 36) return;
        strikes = Math.max(2, Math.min(20, strikes));
        tenths = Math.max(1, Math.min(950, tenths));

        ItemStack st = p.getInventory().getStack(slot);
        if (st.isEmpty()) {
            p.sendMessage(Text.literal("Положи предмет в апгрейдер!").formatted(Formatting.RED), true);
            return;
        }
        int n = whole ? st.getCount() : 1;
        long inValue = (long) Values.of(st.getItem()) * n;
        long need = STRIKE_MIN;
        if (inValue < need) {
            p.sendMessage(Text.literal("Для страйков нужен предмет минимум на " + need
                    + " (у тебя " + inValue + ").").formatted(Formatting.RED), true);
            return;
        }

        double q = tenths / 1000.0;
        double a = expectedWeight(strikes, q);
        List<Integer> rolls = new ArrayList<>();
        double sumW = 0;
        int streak = 0;
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < strikes; i++) {
            int r = RNG.nextInt(10000);
            rolls.add(r);
            if (r < tenths * 10) {
                streak++;
                sumW += strikeWeight(streak);
                line.append('✔');
            } else {
                streak = 0;
                line.append('✘');
            }
        }
        long bank = Math.min(1_500_000_000L, Math.round(inValue * sumW / a));

        st.decrement(n);
        int delay = strikes * STRIKE_STEP + 10;
        UPGRADE_BUSY.put(p.getUuid(), now + delay + 10);
        ServerPlayNetworking.send(p, new StrikeResultPayload(tenths, rolls, (int) bank));

        UUID uid = p.getUuid();
        String res = line.toString();
        int fStrikes = strikes;
        later(delay, () -> {
            if (server == null) return;
            ServerPlayerEntity q2 = server.getPlayerManager().getPlayer(uid);
            if (q2 == null) return;
            List<ItemStack> loot = Values.payout(bank);
            for (ItemStack s : loot) q2.getInventory().offerOrDrop(s.copy());
            MutableText lt = Text.literal("");
            for (int i = 0; i < loot.size(); i++) {
                if (i > 0) lt.append(Text.literal(", "));
                lt.append(Text.literal(loot.get(i).getCount() + "× ")).append(loot.get(i).getName());
            }
            if (loot.isEmpty()) lt.append(Text.literal("ничего"));
            q2.sendMessage(Text.literal("⚡ Страйки (" + fStrikes + "): " + res + "  Банк: " + bank + ". ")
                    .formatted(Formatting.GOLD).append(lt.formatted(Formatting.YELLOW)), false);
            q2.getServerWorld().playSound(null, q2.getBlockPos(),
                    bank > 0 ? SoundEvents.ENTITY_PLAYER_LEVELUP : SoundEvents.ENTITY_VILLAGER_NO,
                    SoundCategory.PLAYERS, 1f, 1f);
        });
    }

    public static void upgrade(ServerPlayerEntity p, int tenths, boolean whole, int slot, String targetId, int count) {
        int now = server.getTicks();
        if (UPGRADE_BUSY.getOrDefault(p.getUuid(), 0) > now) return;
        if (slot < 0 || slot >= 36) return;

        ItemStack st = p.getInventory().getStack(slot);
        if (st.isEmpty()) {
            p.sendMessage(Text.literal("Положи предмет в апгрейдер!").formatted(Formatting.RED), true);
            return;
        }
        int n = whole ? st.getCount() : 1;
        long inValue = (long) Values.of(st.getItem()) * n;

        int cnt = Math.max(1, Math.min(256, count));
        Item tgt = null;
        if (!targetId.isEmpty()) {
            Identifier id = Identifier.tryParse(targetId);
            if (id == null || !Registries.ITEM.containsId(id)) return;
            tgt = Registries.ITEM.get(id);
            if (tgt == Items.AIR || Values.forbidden(tgt)) {
                p.sendMessage(Text.literal("Этот предмет нельзя получить апгрейдом!").formatted(Formatting.RED), true);
                return;
            }
            long raw = inValue * 1000L / ((long) Math.max(1, Values.of(tgt)) * cnt);
            if (raw < 1) {
                p.sendMessage(Text.literal("Цель слишком дорогая для этого предмета.").formatted(Formatting.RED), true);
                return;
            }
            tenths = (int) Math.min(950, raw);
        } else {
            tenths = Math.max(1, Math.min(950, tenths));
        }

        int roll100 = RNG.nextInt(10000);
        boolean win = roll100 < tenths * 10;
        long target = tgt != null ? (long) Values.of(tgt) * cnt : Math.min(1_500_000_000L, inValue * 1000L / tenths);

        st.decrement(n);
        UPGRADE_BUSY.put(p.getUuid(), now + UPGRADE_DELAY + 10);
        String rewardId = tgt != null ? Registries.ITEM.getId(tgt).toString() : "";
        ServerPlayNetworking.send(p, new UpgradeResultPayload(roll100, win, tenths, (int) Math.min(Integer.MAX_VALUE, target), rewardId));

        UUID uid = p.getUuid();
        long fTarget = target;
        Item fTgt = tgt;
        int fCnt = cnt;
        later(UPGRADE_DELAY, () -> {
            if (server == null) return;
            ServerPlayerEntity q = server.getPlayerManager().getPlayer(uid);
            if (q == null) return;
            if (win) {
                if (fTgt != null) {
                    int left = fCnt;
                    while (left > 0) {
                        int c = Math.min(left, fTgt.getMaxCount());
                        q.getInventory().offerOrDrop(new ItemStack(fTgt, c));
                        left -= c;
                    }
                }
                else giveValue(q, fTarget);
                q.sendMessage(Text.literal("✔ Апгрейд удался!").formatted(Formatting.GREEN), false);
                q.getServerWorld().playSound(null, q.getBlockPos(), SoundEvents.ENTITY_PLAYER_LEVELUP,
                        SoundCategory.PLAYERS, 1f, 1f);
            } else {
                q.sendMessage(Text.literal("✘ Апгрейд не удался. Предмет сгорел.").formatted(Formatting.RED), false);
            }
        });
    }

    // ───────────── сохранение ─────────────

    private static void save() {
        if (file == null) return;
        try {
            JsonObject root = new JsonObject();
            root.addProperty("solo", solo);
            JsonArray given = new JsonArray();
            for (UUID id : GIVEN) given.add(id.toString());
            root.add("given", given);
            JsonObject organs = new JsonObject();
            for (Map.Entry<UUID, Integer> e : MISSING.entrySet()) organs.addProperty(e.getKey().toString(), e.getValue());
            root.add("organs", organs);
            try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                w.write(root.toString());
            }
        } catch (Exception e) {
            Ruletka.LOGGER.error("Не удалось сохранить", e);
        }
    }

    private static void load() {
        if (file == null || !Files.exists(file)) return;
        try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(r).getAsJsonObject();
            if (root.has("solo")) solo = root.get("solo").getAsBoolean();
            if (root.has("given")) {
                for (JsonElement el : root.getAsJsonArray("given")) GIVEN.add(UUID.fromString(el.getAsString()));
            }
            if (root.has("organs")) {
                for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("organs").entrySet()) {
                    MISSING.put(UUID.fromString(e.getKey()), e.getValue().getAsInt());
                }
            }
        } catch (Exception e) {
            Ruletka.LOGGER.error("Не удалось загрузить", e);
        }
    }
}
