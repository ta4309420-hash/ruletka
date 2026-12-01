package com.ruletka.client;

import java.util.List;
import java.util.Random;

import com.ruletka.Entries;
import com.ruletka.RoulettePayload;
import com.ruletka.SyncPayload;
import com.ruletka.Tier;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

/** Компактная рулетка сверху по центру + маленькая панель статуса слева. */
public final class RouletteHud {
    private static final int W = 78;       // ширина карточки
    private static final int H = 34;       // высота карточки
    private static final int N = 44;       // карточек в ленте
    private static final int WIN = 36;     // индекс выигрышной
    private static final long SPIN_MS = 5000;
    private static final long HOLD_MS = 3500;
    private static final int GOLD = 0xFFD34D;

    private static boolean active;
    private static long startMs;
    private static int[] strip;
    private static Entries.Entry winner;
    private static String victim = "";
    private static float target;
    private static int lastIdx;
    private static boolean revealed;

    private static int secLeft;
    private static int intervalSec = 20;
    private static boolean waiting = true;
    private static String quest = "";
    private static int questSecs;
    private static boolean gotSync;

    private RouletteHud() {}

    public static void start(RoulettePayload p) {
        Random r = new Random(p.seed());
        strip = new int[N];
        for (int i = 0; i < N; i++) strip[i] = r.nextInt(Entries.ALL.size());
        strip[WIN] = p.winner();
        target = WIN * W + W / 2f + (r.nextFloat() - 0.5f) * (W * 0.6f);
        winner = Entries.ALL.get(p.winner());
        victim = p.victim();
        active = true;
        revealed = false;
        lastIdx = -1;
        startMs = System.currentTimeMillis();
    }

    public static void sync(SyncPayload p) {
        gotSync = true;
        secLeft = p.secondsLeft();
        intervalSec = Math.max(1, p.intervalSec());
        waiting = p.waiting();
        quest = p.quest();
        questSecs = p.questSecs();
    }

    private static int argb(int alpha, int rgb) {
        return (alpha << 24) | (rgb & 0xFFFFFF);
    }

    private static void box(DrawContext c, int x1, int y1, int x2, int y2, int rgb) {
        c.fill(x1, y1, x2, y1 + 1, argb(255, rgb));
        c.fill(x1, y2 - 1, x2, y2, argb(255, rgb));
        c.fill(x1, y1, x1 + 1, y2, argb(255, rgb));
        c.fill(x2 - 1, y1, x2, y2, argb(255, rgb));
    }

    public static void render(DrawContext ctx, RenderTickCounter tick) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;
        if (active) {
            long el = System.currentTimeMillis() - startMs;
            if (el > SPIN_MS + HOLD_MS) active = false;
            else drawRoulette(ctx, mc, el);
        }
        drawStatus(ctx, mc);
    }

    private static void drawRoulette(DrawContext ctx, MinecraftClient mc, long el) {
        TextRenderer tr = mc.textRenderer;
        int sw = ctx.getScaledWindowWidth();
        int cx = sw / 2;
        int viewW = Math.min(300, sw - 60);
        int x0 = cx - viewW / 2;
        int x1 = cx + viewW / 2;
        int y = 22;
        boolean done = el >= SPIN_MS;

        ctx.fill(x0 - 6, y - 15, x1 + 6, y + H + 33, argb(0xCC, 0x0C0C14));
        box(ctx, x0 - 6, y - 15, x1 + 6, y + H + 33, GOLD);

        float pulse = 0.7f + 0.3f * (float) Math.sin(el / 150.0);
        int tc = ((int) (0xFF * pulse) << 16) | ((int) (0xD3 * pulse) << 8) | (int) (0x4D * pulse);
        ctx.drawCenteredTextWithShadow(tr, Text.literal("✦ РУЛЕТКА ✦  жертва: " + victim), cx, y - 11, argb(255, tc));

        float t = Math.min(1f, (float) el / SPIN_MS);
        float e = 1f - (float) Math.pow(1f - t, 4);
        float off = e * target;

        ctx.enableScissor(x0, y, x1, y + H);
        for (int i = 0; i < N; i++) {
            int left = Math.round(cx - off + i * W);
            if (left > x1 || left + W < x0) continue;
            Entries.Entry f = Entries.ALL.get(strip[i]);
            int col = f.tier().rgb;
            ctx.fill(left + 1, y, left + W - 1, y + H, 0xFF14141E);
            ctx.fillGradient(left + 1, y, left + W - 1, y + H - 3, argb(0x66, col), 0xFF14141E);
            ctx.fill(left + 1, y + H - 3, left + W - 1, y + H, argb(255, col));
            if (f.kind() == Entries.Kind.QUEST) {
                ctx.drawText(tr, Text.literal("!"), left + 4, y + 3, argb(255, GOLD), true);
            }
            List<OrderedText> lines = tr.wrapLines(Text.literal(f.name()), W - 10);
            int n = Math.min(3, lines.size());
            int ly = y + (H - 3 - n * 9) / 2 + 1;
            for (int k = 0; k < n; k++) {
                OrderedText line = lines.get(k);
                ctx.drawText(tr, line, left + (W - tr.getWidth(line)) / 2, ly + k * 9, 0xFFFFFFFF, true);
            }
            if (done && i == WIN) box(ctx, left + 1, y, left + W - 1, y + H, 0xFFFFFF);
        }
        ctx.disableScissor();

        for (int k = 0; k < 20; k++) {
            int a = (int) (0xEE * (1f - k / 20f));
            ctx.fill(x0 + k, y, x0 + k + 1, y + H, argb(a, 0x0C0C14));
            ctx.fill(x1 - k - 1, y, x1 - k, y + H, argb(a, 0x0C0C14));
        }

        ctx.fill(cx - 1, y - 4, cx + 1, y + H + 4, argb(255, GOLD));
        for (int k = 0; k < 4; k++) {
            ctx.fill(cx - 4 + k, y - 8 + k, cx + 4 - k, y - 7 + k, argb(255, GOLD));
        }

        int idx = (int) (off / W);
        if (idx != lastIdx) {
            lastIdx = idx;
            if (!done) mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.6f));
        }

        int ry = y + H + 5;
        if (!done) {
            ctx.drawCenteredTextWithShadow(tr, Text.literal("Крутим..."), cx, ry + 6, 0xFFAAAAAA);
            return;
        }
        if (!revealed) {
            revealed = true;
            mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.ENTITY_PLAYER_LEVELUP,
                    0.8f + winner.tier().ordinal() * 0.15f));
        }
        Tier tier = winner.tier();
        int col = argb(255, tier.rgb);
        String kind = winner.kind() == Entries.Kind.QUEST ? "ЗАДАНИЕ" : tier.label.toUpperCase();
        ctx.drawCenteredTextWithShadow(tr, Text.literal("★ " + winner.name() + " ★  (" + kind + ", шанс " + tier.chance + "%)"),
                cx, ry, col);
        List<OrderedText> d = tr.wrapLines(Text.literal(winner.desc()), viewW);
        for (int k = 0; k < Math.min(2, d.size()); k++) {
            OrderedText line = d.get(k);
            ctx.drawText(tr, line, cx - tr.getWidth(line) / 2, ry + 11 + k * 9, 0xFFDDDDDD, true);
        }
    }

    private static void drawStatus(DrawContext ctx, MinecraftClient mc) {
        if (!gotSync) return;
        TextRenderer tr = mc.textRenderer;
        int x = 6, y = 6, w = 150;
        boolean hasQuest = !quest.isEmpty();
        int h = (waiting ? 34 : 30) + (hasQuest ? 22 : 0);
        ctx.fill(x, y, x + w, y + h, argb(0xAA, 0x0C0C14));
        box(ctx, x, y, x + w, y + h, GOLD);
        ctx.drawTextWithShadow(tr, Text.literal("✦ Рулетка"), x + 5, y + 4, argb(255, GOLD));
        if (waiting) {
            ctx.drawTextWithShadow(tr, Text.literal("Ждём 2-го игрока"), x + 5, y + 15, 0xFFFFFFFF);
            ctx.drawTextWithShadow(tr, Text.literal("или /ruletka one true"), x + 5, y + 24, 0xFFAAAAAA);
        } else {
            String time = (secLeft / 60) + ":" + String.format("%02d", secLeft % 60);
            ctx.drawTextWithShadow(tr, Text.literal("Следующая: " + time), x + 5, y + 15, 0xFFFFFFFF);
            float prog = 1f - (float) secLeft / intervalSec;
            ctx.fill(x + 5, y + 25, x + w - 5, y + 28, 0xFF2A2A36);
            ctx.fill(x + 5, y + 25, x + 5 + (int) ((w - 10) * Math.max(0f, Math.min(1f, prog))), y + 28, argb(255, GOLD));
        }
        if (hasQuest) {
            int qy = y + (waiting ? 34 : 30);
            ctx.drawTextWithShadow(tr, Text.literal("ЗАДАНИЕ: " + quest), x + 5, qy + 2, 0xFFFFE08A);
            ctx.drawTextWithShadow(tr, Text.literal("Осталось: " + questSecs + " сек"), x + 5, qy + 12, 0xFFAAAAAA);
        }
        ctx.drawTextWithShadow(tr, Text.literal("R — апгрейдер"), x, y + h + 3, 0xFF888888);
    }
}
