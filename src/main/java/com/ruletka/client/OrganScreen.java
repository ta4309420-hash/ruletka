package com.ruletka.client;

import java.util.List;

import com.ruletka.OrganActionPayload;
import com.ruletka.Organs;
import com.ruletka.Values;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Чёрный рынок органов: продать орган за предметы или вернуть за плату. */
public class OrganScreen extends Screen {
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

    @Override
    protected void init() {
        current = this;
        int cx = width / 2;
        int top = Math.max(24, height / 2 - (Organs.ALL.length * 22) / 2);
        for (int i = 0; i < Organs.ALL.length; i++) {
            final int idx = i;
            Organs.Organ o = Organs.ALL[i];
            boolean miss = Organs.missing(mask, i);
            Text label;
            if (!miss) {
                label = Text.literal("Продать → ").formatted(Formatting.YELLOW).append(payText(Organs.sellValue(i)));
            } else {
                label = Text.literal("Вернуть: " + o.costCount() + "× ").formatted(Formatting.GREEN)
                        .append(new ItemStack(o.costItem()).getName());
            }
            ButtonWidget b = ButtonWidget.builder(label,
                    btn -> ClientPlayNetworking.send(new OrganActionPayload(idx, !Organs.missing(mask, idx))))
                    .dimensions(cx + 20, top + i * 22, 190, 19).build();
            addDrawableChild(b);
        }
    }

    private static Text payText(int value) {
        List<ItemStack> pay = Values.payout(value);
        if (pay.isEmpty()) return Text.literal("ничего");
        Text t = Text.literal(pay.get(0).getCount() + "× ").append(pay.get(0).getName());
        if (pay.size() > 1) t = t.copy().append(Text.literal(", " + pay.get(1).getCount() + "× ").append(pay.get(1).getName()));
        return t;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int cx = width / 2;
        int top = Math.max(24, height / 2 - (Organs.ALL.length * 22) / 2);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("ЧЁРНЫЙ РЫНОК ОРГАНОВ"), cx, top - 18, 0xFFFFD34D);
        for (int i = 0; i < Organs.ALL.length; i++) {
            Organs.Organ o = Organs.ALL[i];
            boolean miss = Organs.missing(mask, i);
            int y = top + i * 22 + 5;
            ctx.drawTextWithShadow(textRenderer, Text.literal(o.name()), cx - 210, y, miss ? 0xFFFF7777 : 0xFFFFFFFF);
            ctx.drawTextWithShadow(textRenderer, Text.literal(miss ? "ПРОДАН (" + o.penalty() + ")" : "на месте"),
                    cx - 120, y, miss ? 0xFFFF7777 : 0xFF77FF77);
        }
    }
}
