package com.ruletka;

import java.util.Random;

import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.network.packet.s2c.play.UpdateSelectedSlotS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/**
 * Органы. Чем ценнее орган, тем ценнее предмет для его возврата и тем дороже он продаётся.
 * Без органа с тобой случаются приколы (звуки, сообщения, мелкие пакости), а не обычные эффекты.
 */
public final class Organs {
    private static final Random RNG = new Random();

    @FunctionalInterface
    public interface Prank {
        void run(ServerPlayerEntity p);
    }

    public record Organ(String name, Item costItem, int costCount, String penalty, Prank prank) {}

    // ───────────── помощники для приколов ─────────────

    /** Звук слышит только этот игрок, и идёт он откуда-то рядом (как будто за спиной). */
    private static void hear(ServerPlayerEntity p, SoundEvent s, float vol, float pitch) {
        double a = RNG.nextDouble() * Math.PI * 2;
        double d = 3 + RNG.nextDouble() * 5;
        p.networkHandler.sendPacket(new PlaySoundS2CPacket(Registries.SOUND_EVENT.getEntry(s), SoundCategory.HOSTILE,
                p.getX() + Math.cos(a) * d, p.getY(), p.getZ() + Math.sin(a) * d, vol, pitch, RNG.nextLong()));
    }

    private static void hearSelf(ServerPlayerEntity p, SoundEvent s, float vol, float pitch) {
        p.networkHandler.sendPacket(new PlaySoundS2CPacket(Registries.SOUND_EVENT.getEntry(s), SoundCategory.PLAYERS,
                p.getX(), p.getY(), p.getZ(), vol, pitch, RNG.nextLong()));
    }

    private static void bar(ServerPlayerEntity p, String msg) {
        p.sendMessage(Text.literal(msg).formatted(Formatting.YELLOW, Formatting.ITALIC), true);
    }

    private static void chat(ServerPlayerEntity p, String msg) {
        p.sendMessage(Text.literal(msg).formatted(Formatting.GRAY, Formatting.ITALIC), false);
    }

    private static <T> T any(T[] arr) {
        return arr[RNG.nextInt(arr.length)];
    }

    private static void later(int ticks, Runnable r) {
        Manager.later(ticks, r);
    }

    private static void spinHead(ServerPlayerEntity p) {
        p.networkHandler.requestTeleport(p.getX(), p.getY(), p.getZ(), p.getYaw() + 90 + RNG.nextInt(180), p.getPitch());
    }

    private static void shove(ServerPlayerEntity p, double power) {
        double a = RNG.nextDouble() * Math.PI * 2;
        p.addVelocity(Math.cos(a) * power, 0.25, Math.sin(a) * power);
        p.velocityModified = true;
    }

    // ───────────── приколы ─────────────

    private static void creeper(ServerPlayerEntity p) {
        hear(p, SoundEvents.ENTITY_CREEPER_PRIMED, 1.2f, 1f);
        later(30, () -> hear(p, SoundEvents.ENTITY_DRAGON_FIREBALL_EXPLODE, 1.3f, 0.8f));
        bar(p, "Ты слышишь шипение... за спиной?");
    }

    private static void earSounds(ServerPlayerEntity p) {
        int k = RNG.nextInt(7);
        switch (k) {
            case 0 -> creeper(p);
            case 1 -> { hear(p, SoundEvents.ENTITY_TNT_PRIMED, 1.2f, 1f); bar(p, "Тик-тик-тик..."); }
            case 2 -> hear(p, SoundEvents.ENTITY_ZOMBIE_AMBIENT, 1f, 0.9f);
            case 3 -> hear(p, SoundEvents.ENTITY_SKELETON_AMBIENT, 1f, 1f);
            case 4 -> hear(p, SoundEvents.ENTITY_GHAST_SCREAM, 1f, 1f);
            case 5 -> hear(p, SoundEvents.ENTITY_ENDERMAN_STARE, 1f, 1f);
            default -> hear(p, SoundEvents.ENTITY_SPIDER_AMBIENT, 1f, 1f);
        }
    }

    private static final String[] SMELLS = {"Пахнет жареной курицей...", "Пахнет порохом. Криппер рядом?",
            "Пахнет тухлыми яйцами.", "Пахнет свежим хлебом из ниоткуда.", "Пахнет палёным. Это ты горишь?",
            "Пахнет чьими-то носками.", "Ты чувствуешь запах алмазов (их не бывает)."};

    private static final String[] JOKES = {"— Почему крипер грустный? — Потому что с ним никто не обнимается.",
            "— Сколько нужно шахтёров, чтобы вкрутить лампочку? — Ноль, они всё взорвали.",
            "— Заходит зомби в бар... и ломает дверь.",
            "— Эндермен зашёл в магазин и ничего не купил. Просто посмотрел.",
            "Ты не понял шутку. Совсем. Даже пытался."};

    private static final String[] FAKE_PLAYERS = {"Herobrine присоединился к игре", "Steve был взорван Creeper'ом",
            "Notch вошёл в игру", "<Herobrine> я за тобой", "Alex упала с большой высоты"};

    private static final String[] BRAIN = {"Куда ты шёл? Ты забыл.", "Что ты вообще делал?", "Где я? Кто я?",
            "Это был плохой день для памяти."};

    // ───────────── органы ─────────────

    public static final Organ[] ALL = {
            new Organ("Сердце", Items.NETHERITE_INGOT, 2, "слышишь свой пульс и иногда «отключаешься»", p -> {
                hearSelf(p, SoundEvents.ENTITY_WARDEN_HEARTBEAT, 1.5f, 1f);
                later(12, () -> hearSelf(p, SoundEvents.ENTITY_WARDEN_HEARTBEAT, 1.5f, 1f));
                bar(p, "ТУК... ТУК... ТУК...");
                if (RNG.nextInt(3) == 0) {
                    spinHead(p);
                    chat(p, "У тебя на секунду потемнело в глазах.");
                }
            }),
            new Organ("Левая почка", Items.DIAMOND, 5, "внезапно хочется в туалет", p -> {
                hearSelf(p, SoundEvents.ENTITY_GENERIC_SPLASH, 0.6f, 1.2f);
                bar(p, "Срочно нужно в туалет!");
            }),
            new Organ("Правая почка", Items.DIAMOND, 5, "внезапно хочется в туалет", p -> {
                hearSelf(p, SoundEvents.ENTITY_GENERIC_SPLASH, 0.6f, 0.9f);
                bar(p, "Очень-очень хочется в туалет...");
            }),
            new Organ("Печень", Items.DIAMOND, 8, "случайно икаешь и рыгаешь", p -> {
                hearSelf(p, SoundEvents.ENTITY_PLAYER_BURP, 1f, 0.9f);
                bar(p, "*рыгнул*");
            }),
            new Organ("Левое лёгкое", Items.DIAMOND, 3, "кашляешь на весь мир", p -> {
                hearSelf(p, SoundEvents.ENTITY_PLAYER_BREATH, 1.2f, 0.8f);
                bar(p, "*кхе-кхе-кхе*");
            }),
            new Organ("Правое лёгкое", Items.DIAMOND, 3, "чихаешь и задыхаешься", p -> {
                hearSelf(p, SoundEvents.ENTITY_PLAYER_BREATH, 1.2f, 1.2f);
                bar(p, "*апчхи!*");
                shove(p, 0.15);
            }),
            new Organ("Глаз", Items.EMERALD, 20, "мерещится всякое", p -> {
                if (RNG.nextBoolean()) {
                    p.sendMessage(Text.literal(any(FAKE_PLAYERS)).formatted(Formatting.YELLOW), false);
                } else {
                    hear(p, SoundEvents.ENTITY_ENDERMAN_STARE, 1f, 1f);
                    bar(p, "Тебе показалось, что за спиной кто-то стоит.");
                }
            }),
            new Organ("Селезёнка", Items.GOLD_INGOT, 8, "накатывает хандра", p -> {
                hearSelf(p, SoundEvents.ENTITY_VILLAGER_NO, 1f, 0.8f);
                bar(p, "Ничего не хочется... Всё бессмысленно...");
            }),
            new Organ("Мизинец", Items.IRON_INGOT, 16, "дрожит рука и роняешь вещи", p -> {
                p.dropSelectedItem(false);
                bar(p, "Рука дрогнула, и ты уронил предмет!");
            }),
            new Organ("Мозг", Items.NETHERITE_INGOT, 3, "амнезия: забываешь куда смотрел", p -> {
                spinHead(p);
                int slot = RNG.nextInt(9);
                p.getInventory().selectedSlot = slot;
                p.networkHandler.sendPacket(new UpdateSelectedSlotS2CPacket(slot));
                bar(p, any(BRAIN));
            }),
            new Organ("Желудок", Items.DIAMOND, 4, "живот громко урчит", p -> {
                hearSelf(p, SoundEvents.ENTITY_WOLF_GROWL, 1f, 0.6f);
                bar(p, "Живот: «УРРРРР». Хочется съесть всё.");
            }),
            new Organ("Поджелудочная", Items.GOLD_INGOT, 6, "дико тянет на сладкое", p -> {
                hearSelf(p, SoundEvents.ENTITY_VILLAGER_AMBIENT, 1f, 1.3f);
                bar(p, "Хочу торт. Прямо сейчас. Любой.");
            }),
            new Organ("Кишечник", Items.IRON_INGOT, 20, "случаются неловкие звуки", p -> {
                p.getServerWorld().playSound(null, p.getBlockPos(), SoundEvents.ENTITY_PUFFER_FISH_BLOW_OUT,
                        SoundCategory.PLAYERS, 1f, 0.5f);
                bar(p, "*пффффт*");
            }),
            new Organ("Жёлчный пузырь", Items.GOLD_INGOT, 5, "во рту горько, хочется плеваться", p -> {
                hearSelf(p, SoundEvents.ENTITY_LLAMA_SPIT, 1f, 1f);
                bar(p, "Тьфу! Во рту так горько...");
            }),
            new Organ("Левое ухо", Items.EMERALD, 8, "слышишь крипера, зомби и взрывы, которых нет", Organs::earSounds),
            new Organ("Правое ухо", Items.EMERALD, 8, "слышишь крипера, зомби и взрывы, которых нет", Organs::earSounds),
            new Organ("Нос", Items.IRON_INGOT, 10, "чувствуешь странные запахи", p -> bar(p, any(SMELLS))),
            new Organ("Язык", Items.GOLD_INGOT, 6, "не можешь связно говорить", p -> {
                hearSelf(p, SoundEvents.ENTITY_VILLAGER_AMBIENT, 1f, 0.7f);
                bar(p, "Бэээ мэээ ыыы... (ты хотел сказать что-то умное)");
            }),
            new Organ("Аппендикс", Items.IRON_INGOT, 8, "внезапно «простреливает» бок", p -> {
                hearSelf(p, SoundEvents.ENTITY_PLAYER_HURT, 1f, 1f);
                bar(p, "АЙ! Что-то кольнуло в боку!");
            }),
            new Organ("Зуб мудрости", Items.IRON_INGOT, 6, "зуб... которого нет, ноет", p -> {
                hearSelf(p, SoundEvents.ENTITY_SKELETON_AMBIENT, 0.8f, 1.4f);
                bar(p, "Зуб ноет. Но ты его уже продал.");
            }),
            new Organ("Щитовидка", Items.EMERALD, 10, "бросает то в жар, то в холод", p -> {
                hearSelf(p, SoundEvents.BLOCK_FIRE_AMBIENT, 1f, 1f);
                bar(p, "Жарко-жарко-жарко! Ой, теперь холодно.");
            }),
            new Organ("Ребро", Items.DIAMOND, 2, "хрустит при каждом шаге", p -> {
                hearSelf(p, SoundEvents.ENTITY_SKELETON_HURT, 1f, 1.2f);
                bar(p, "ХРУСЬ! Это было ребро? Ах да.");
            }),
            new Organ("Позвонок", Items.DIAMOND, 6, "спина хрустит и подкашивается", p -> {
                hearSelf(p, SoundEvents.ENTITY_ZOMBIE_ATTACK_WOODEN_DOOR, 0.9f, 1.3f);
                bar(p, "Спина: «КРРРЯК».");
                shove(p, 0.2);
            }),
            new Organ("Копчик", Items.GOLD_INGOT, 4, "внезапно спотыкаешься", p -> {
                bar(p, "Ты поскользнулся на ровном месте!");
                shove(p, 0.4);
            }),
            new Organ("Палец ноги", Items.IRON_INGOT, 12, "бьёшься мизинцем об невидимую мебель", p -> {
                hearSelf(p, SoundEvents.ENTITY_PLAYER_HURT, 1f, 0.8f);
                bar(p, "ОЙ! МИЗИНЕЦ! Об тумбочку!");
                p.setVelocity(p.getVelocity().x, 0.45, p.getVelocity().z);
                p.velocityModified = true;
            }),
            new Organ("Чувство юмора", Items.GOLD_INGOT, 3, "слышишь ужасные анекдоты", p -> {
                p.sendMessage(Text.literal(any(JOKES)).formatted(Formatting.YELLOW), false);
                hearSelf(p, SoundEvents.ENTITY_VILLAGER_NO, 1f, 1.1f);
            }),
    };

    private Organs() {}

    /** Цена продажи — половина стоимости возврата (чтобы нельзя было бесконечно зарабатывать). */
    public static int sellValue(int i) {
        return Values.of(ALL[i].costItem()) * ALL[i].costCount() / 2;
    }

    public static boolean missing(int mask, int i) {
        return (mask & (1 << i)) != 0;
    }

    /** Раз в секунду: у каждого проданного органа небольшой шанс устроить прикол. Не больше одного за секунду. */
    public static void tickPranks(ServerPlayerEntity p, int mask) {
        for (int i = 0; i < ALL.length; i++) {
            if (!missing(mask, i)) continue;
            if (RNG.nextInt(75) == 0) {
                try {
                    ALL[i].prank().run(p);
                } catch (Exception e) {
                    Ruletka.LOGGER.error("Ошибка прикола органа " + ALL[i].name(), e);
                }
                return;
            }
        }
    }
}
