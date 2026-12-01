package com.ruletka.client;

import com.ruletka.OrganActionPayload;
import com.ruletka.Organs;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Чёрный рынок органов: продать орган за случайный лут или вернуть за плату. Две колонки. */
public class OrganScreen extends Screen {
    private static final int ROW = 20;
    private static final int COL_W = 270;
    private static final int NAME_W = 100;
    private static final int BTN_W = 165;

    private static OrganScreen current;
    private int mask;

    public OrganScreen(int mask) {
        super(Text.literal("Чёрный рынок органов"));
        this.mask = mask;
    }

    public static OrganScreen current() {
        return current;
    }

    public void update(int newMask) {
        mask = newMask;
        clearChildren();
        init();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void removed() {
        if (current == this) current = null;
    }

    private int perCol() {
        return (Organs.ALL.length + 1) / 2;
    }

    private int top() {
        return Math.max(30, height / 2 - (perCol() * ROW) / 2 - 6);
    }

    private int left() {
        return width / 2 - COL_W;
    }

    @Override
    protected void init() {
        current = this;
        int top = top();
        int left = left();
        for (int i = 0; i < Organs.ALL.length; i++) {
            final int idx = i;
            Organs.Organ o = Organs.ALL[i];
            boolean miss = Organs.missing(mask, i);
            Text label;
            if (!miss) {
                label = Text.literal("Продать → случайный лут").formatted(Formatting.YELLOW);
            } else {
                label = Text.literal("Вернуть: " + o.costCount() + "× ").formatted(Formatting.GREEN)
                        .append(new ItemStack(o.costItem()).getName());
            }
            int col = i / perCol();
            int row = i % perCol();
            int x = left + col * COL_W + NAME_W;
            ButtonWidget b = ButtonWidget.builder(label,
                    btn -> ClientPlayNetworking.send(new OrganActionPayload(idx, !Organs.missing(mask, idx))))
                    .dimensions(x, top + row * ROW, BTN_W, ROW - 2).build();
            addDrawableChild(b);
        }
        ButtonWidget rnd = ButtonWidget.builder(
                Text.literal("Удалить СЛУЧАЙНЫЙ орган (случайный лут)").formatted(Formatting.RED),
                btn -> ClientPlayNetworking.send(new OrganActionPayload(Organs.ALL.length, true)))
                .dimensions(width / 2 - 130, top + perCol() * ROW + 6, 260, 20).build();
        addDrawableChild(rnd);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int top = top();
        int left = left();
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("ЧЁРНЫЙ РЫНОК ОРГАНОВ"), width / 2, top - 22, 0xFFFFD34D);
        ctx.drawCenteredTextWithShadow(textRenderer,
                Text.literal("Продал орган — получил случайный лут. Вернуть можно только за плату."),
                width / 2, top - 11, 0xFFAAAAAA);
        for (int i = 0; i < Organs.ALL.length; i++) {
            Organs.Organ o = Organs.ALL[i];
            boolean miss = Organs.missing(mask, i);
            int col = i / perCol();
            int row = i % perCol();
            int x = left + col * COL_W;
            int y = top + row * ROW + 5;
            ctx.drawTextWithShadow(textRenderer, Text.literal(o.name()), x, y, miss ? 0xFFFF7777 : 0xFFFFFFFF);
        }
    }
}
