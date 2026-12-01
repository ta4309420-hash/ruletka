package com.ruletka;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;

import net.minecraft.item.ItemStack;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;

/**
 * /ruletka one true|false — рулетка работает и для одного игрока (и даётся блок органов)
 * /ruletka status | block | roll | interval <сек> | organs restore
 */
public final class Commands {
    private Commands() {}

    public static void register(CommandDispatcher<ServerCommandSource> d) {
        d.register(CommandManager.literal("ruletka")
                .then(CommandManager.literal("one")
                        .then(CommandManager.argument("value", BoolArgumentType.bool()).executes(c -> {
                            boolean v = BoolArgumentType.getBool(c, "value");
                            var p = c.getSource().getPlayerOrThrow();
                            Manager.setSolo(v, p);
                            c.getSource().sendFeedback(() -> Text.literal(v
                                    ? "Режим «один игрок» ВКЛ: рулетка работает и в одиночку, у тебя Чёрный рынок органов."
                                    : "Режим «один игрок» ВЫКЛ: рулетка работает, когда в мире двое."), true);
                            return 1;
                        })))
                .then(CommandManager.literal("status").executes(c -> {
                    c.getSource().sendFeedback(() -> Text.literal("Игроков: " + Manager.players().size()
                            + ", режим «один»: " + (Manager.isSolo() ? "ВКЛ" : "ВЫКЛ")
                            + ", записей рулетки: " + Entries.ALL.size()), false);
                    return 1;
                }))
                .then(CommandManager.literal("block").executes(c -> {
                    var p = c.getSource().getPlayerOrThrow();
                    p.getInventory().offerOrDrop(new ItemStack(Ruletka.MARKET_ITEM));
                    return 1;
                }))
                .then(CommandManager.literal("roll").requires(s -> s.hasPermissionLevel(2)).executes(c -> {
                    Manager.roll();
                    return 1;
                }))
                .then(CommandManager.literal("interval").requires(s -> s.hasPermissionLevel(2))
                        .then(CommandManager.argument("seconds", IntegerArgumentType.integer(5, 3600)).executes(c -> {
                            int sec = IntegerArgumentType.getInteger(c, "seconds");
                            Manager.setInterval(sec);
                            c.getSource().sendFeedback(() -> Text.literal("Рулетка теперь раз в " + sec + " сек."), true);
                            return 1;
                        })))
                .then(CommandManager.literal("organs").requires(s -> s.hasPermissionLevel(2))
                        .then(CommandManager.literal("restore").executes(c -> {
                            Manager.restoreAllEveryone();
                            c.getSource().sendFeedback(() -> Text.literal("Все органы у всех возвращены."), true);
                            return 1;
                        }))));
    }
}
