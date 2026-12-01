package com.ruletka;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.minecraft.server.network.ServerPlayerEntity;

/** Все записи рулетки: судьбы и задания. Порядок = id, на сервере и клиенте одинаковый. */
public final class Entries {
    public enum Kind { FATE, QUEST }

    public record Entry(int id, Kind kind, String name, String desc, Tier tier, boolean needsPartner,
                        Consumer<ServerPlayerEntity> action) {}

    public static final List<Entry> ALL = new ArrayList<>();
    private static boolean inited;

    private Entries() {}

    public static void init() {
        if (inited) return;
        inited = true;
        Fates.register();
        Quests.register();
    }

    public static void add(Kind k, Tier t, String name, String desc, boolean needsPartner, Consumer<ServerPlayerEntity> a) {
        ALL.add(new Entry(ALL.size(), k, name, desc, t, needsPartner, a));
    }
}
