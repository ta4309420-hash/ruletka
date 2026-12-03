package com.ruletka.client;

import java.util.List;
import java.util.Random;

import org.lwjgl.glfw.GLFW;

import com.ruletka.Manager;
import com.ruletka.StrikePayload;
import com.ruletka.StrikeResultPayload;
import com.ruletka.Values;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

/**
 * Страйки: колесо крутится несколько раз подряд (2–20). Каждый выигрыш добавляет в банк,
 * серия выигрышей подряд даёт бонус. В конце банк превращается в предметы.
 */
public class StrikeScreen extends Screen {
    private static final int[] CHANCES = {900, 800, 750, 600, 500, 250, 100, 10};
    private static final int GRID = 162;
    private static final int GOLD = 0xFFFFD34D;
    private static final long STEP_MS = Manager.STRIKE_STEP * 50L;

    private static StrikeScreen current;
    private static final Random RNG = new Random();

    private int tenths = 500;
    private int strikes = 4;
    private boolean whole = false;
    private int selectedSlot = -1;

    private boolean spinning;
    private boolean done;
    private long startMs;
    private List<Integer> rolls = List.of();
    private int bank;
    private int lastRevealed = -1;
    private double[] shares = new double[0];

    private ButtonWidget goBtn;
    private ButtonWidget wholeBtn;
    private int lx, rx;

    public StrikeScreen() {
        super(Text.literal("Страйки"));
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) {
            int hs = mc.player.getInventory().selectedSlot;
            if (!mc.player.getInventory().getStack(hs).isEmpty()) selectedSlot = hs;
        }
    }

    public static void onResult(StrikeResultPayload p) {
        if (current != null) current.begin(p);
    }

    private void begin(StrikeResultPayload p) {
        rolls = p.rolls();
        tenths = p.tenths();
        strikes = rolls.size();
        bank = p.bank();
        // доля каждого выигрыша в банке: по весам серии
        double[] w = new double[strikes];
        double sum = 0;
        int streak = 0;
        for (int i = 0; i < strikes; i++) {
            if (rolls.get(i) < tenths * 10) {
                streak++;
                w[i] = Manager.strikeWeight(streak);
                sum += w[i];
            } else {
                streak = 0;
            }
        }
        shares = new double[strikes];
        for (int i = 0; i < strikes; i++) shares[i] = sum > 0 ? bank * w[i] / sum : 0;
        spinning = true;
        done = false;
        startMs = System.currentTimeMillis();
        lastRevealed = -1;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void removed() {
        if (current == this) current = null;
    }

    // ───────────── данные ─────────────

    private ItemStack slotStack() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || selectedSlot < 0) return ItemStack.EMPTY;
        return mc.player.getInventory().getStack(selectedSlot);
    }

    private int inCount() {
        ItemStack s = slotStack();
        return s.isEmpty() ? 0 : (whole ? s.getCount() : 1);
    }

    private long inValue() {
        ItemStack s = slotStack();
        return s.isEmpty() ? 0 : (long) Values.of(s.getItem()) * inCount();
    }

    private long need() {
        return Manager.STRIKE_MIN;
    }

    private boolean enough() {
        return inValue() >= need();
    }

    // ───────────── интерфейс ─────────────

    @Override
    protected void init() {
        current = this;
        int cx = width / 2;
        lx = Math.max(2, cx - 250);
        rx = Math.min(width - 302, cx - 70);
        if (rx < lx + GRID + 8) rx = lx + GRID + 8;

        for (int i = 0; i < CHANCES.length; i++) {
            final int v = CHANCES[i];
            addDrawableChild(ButtonWidget.builder(Text.literal((v / 10) + "%"), b -> {
                if (!spinning) tenths = v;
            }).dimensions(rx + i * 37, 38, 35, 18).build());
        }
        String[] cl = {"-5", "-1", "+1", "+5"};
        int[] cd = {-5, -1, 1, 5};
        for (int i = 0; i < 4; i++) {
            final int d = cd[i];
            int x = i < 2 ? rx + i * 42 : rx + 130 + (i - 2) * 42;
            addDrawableChild(ButtonWidget.builder(Text.literal(cl[i]), b -> {
                if (!spinning) {
                    strikes = Math.max(2, Math.min(20, strikes + d));
                    done = false;
                }
            }).dimensions(x, 62, 40, 18).build());
        }
        wholeBtn = ButtonWidget.builder(Text.literal(""), b -> {
            if (!spinning) whole = !whole;
        }).dimensions(lx, 120, GRID, 16).build();
        addDrawableChild(wholeBtn);

        goBtn = ButtonWidget.builder(Text.literal("КРУТИТЬ СТРАЙКИ"), b -> go())
                .dimensions(rx, 196, 170, 22).build();
        addDrawableChild(goBtn);

        addDrawableChild(ButtonWidget.builder(Text.literal("< АПГРЕЙДЕР"),
                b -> MinecraftClient.getInstance().setScreen(new UpgraderScreen()))
                .dimensions(width - 100, 4, 96, 16).build());
    }

    private void go() {
        if (spinning || slotStack().isEmpty() || !enough()) return;
        done = false;
        ClientPlayNetworking.send(new StrikePayload(tenths, whole, selectedSlot, strikes));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_R) {
            close();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private int invSlotAt(double mx, double my) {
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 9; c++)
                if (hit(mx, my, lx + c * 18, 36 + r * 18, 18, 18)) return 9 + r * 9 + c;
        for (int c = 0; c < 9; c++)
            if (hit(mx, my, lx + c * 18, 94, 18, 18)) return c;
        return -1;
    }

    private static boolean hit(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && !spinning) {
            int s = invSlotAt(mx, my);
            MinecraftClient mc = MinecraftClient.getInstance();
            if (s >= 0 && mc.player != null && !mc.player.getInventory().getStack(s).isEmpty()) {
                selectedSlot = s;
                done = false;
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    private void cell(DrawContext ctx, int x, int y, ItemStack st, boolean sel) {
        ctx.fill(x, y, x + 18, y + 18, sel ? 0xFF8A7A3A : 0xAA14141C);
        ctx.fill(x + 1, y + 1, x + 17, y + 17, 0xAA0C0C14);
        if (st.isEmpty()) return;
        ctx.drawItem(st, x + 1, y + 1);
        if (st.getCount() > 1) {
            String cnt = String.valueOf(st.getCount());
            ctx.getMatrices().push();
            ctx.getMatrices().translate(0f, 0f, 200f);
            ctx.drawText(textRenderer, cnt, x + 17 - textRenderer.getWidth(cnt), y + 9, 0xFFFFFFFF, true);
            ctx.getMatrices().pop();
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        MinecraftClient mc = MinecraftClient.getInstance();
        long now = System.currentTimeMillis();

        // ход анимации
        int revealed = 0;
        if (spinning) {
            long el = now - startMs;
            int step = (int) (el / STEP_MS);
            double within = (el % STEP_MS) / (double) STEP_MS;
            revealed = Math.min(strikes, step + (within > 0.75 ? 1 : 0));
            if (revealed != lastRevealed) {
                if (revealed > 0 && revealed - 1 < strikes) {
                    boolean w = rolls.get(revealed - 1) < tenths * 10;
                    mc.getSoundManager().play(PositionedSoundInstance.master(
                            w ? SoundEvents.ENTITY_PLAYER_LEVELUP : SoundEvents.ENTITY_VILLAGER_NO, w ? 1.2f : 0.9f));
                }
                lastRevealed = revealed;
            }
            if (el >= strikes * STEP_MS) {
                spinning = false;
                done = true;
            }
        } else if (done) {
            revealed = strikes;
        }

        // ── инвентарь
        ctx.drawTextWithShadow(textRenderer, Text.literal("ИНВЕНТАРЬ (нажми на предмет)"), lx, 24, GOLD);
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 9; c++) {
                int idx = 9 + r * 9 + c;
                cell(ctx, lx + c * 18, 36 + r * 18, mc.player == null ? ItemStack.EMPTY : mc.player.getInventory().getStack(idx),
                        idx == selectedSlot);
            }
        for (int c = 0; c < 9; c++) {
            cell(ctx, lx + c * 18, 94, mc.player == null ? ItemStack.EMPTY : mc.player.getInventory().getStack(c), c == selectedSlot);
        }
        wholeBtn.setMessage(Text.literal(whole ? "Ставить весь стак" : "Ставить по 1 шт."));

        ItemStack in = slotStack();
        int py = 142;
        ctx.fill(lx, py, lx + GRID, py + 56, 0xAA0C0C14);
        if (in.isEmpty()) {
            ctx.drawTextWithShadow(textRenderer, Text.literal("Выбери предмет выше."), lx + 4, py + 6, 0xFFFF7777);
        } else {
            ctx.drawItem(in, lx + 4, py + 6);
            ctx.drawTextWithShadow(textRenderer, in.getName(), lx + 26, py + 6, 0xFFFFFFFF);
            ctx.drawTextWithShadow(textRenderer, Text.literal("Ценность: " + Values.of(in.getItem()) + " × " + inCount()),
                    lx + 4, py + 24, 0xFFAAAAAA);
            ctx.drawTextWithShadow(textRenderer, Text.literal("Итого: " + inValue()), lx + 4, py + 38, 0xFFFFE08A);
        }

        // ── правая часть
        ctx.drawTextWithShadow(textRenderer, Text.literal("СТРАЙКИ — шанс каждого круга:"), rx, 24, GOLD);
        ctx.drawTextWithShadow(textRenderer, Text.literal("Шанс: " + (tenths / 10.0) + "%"), rx, 86, 0xFFFFFFFF);
        ctx.drawTextWithShadow(textRenderer, Text.literal("Страйков: " + strikes), rx + 84, 66, 0xFFFFE08A);

        long need = need();
        boolean ok = enough();
        ctx.drawTextWithShadow(textRenderer, Text.literal("Минимум для страйков: " + need + " ценности"),
                rx, 98, ok || in.isEmpty() ? 0xFFAAAAAA : 0xFFFF7777);
        ctx.drawTextWithShadow(textRenderer, Text.literal("Серия побед подряд даёт бонус к банку (до x3)."), rx, 110, 0xFF8FD0FF);

        // клетки страйков
        int cw = Math.max(10, Math.min(16, 300 / Math.max(1, strikes)));
        for (int i = 0; i < strikes; i++) {
            int x = rx + i * (cw + 1);
            int y = 128;
            boolean shown = (spinning || done) && i < revealed;
            boolean rolling = spinning && i == revealed;
            int color = 0xFF2A2A36;
            String t = "";
            if (shown) {
                boolean w = rolls.get(i) < tenths * 10;
                color = w ? 0xFF2E8B3E : 0xFF8B2E2E;
                t = w ? "✔" : "✘";
            } else if (rolling) {
                color = 0xFF8A7A3A;
                t = String.valueOf(RNG.nextInt(10));
            }
            ctx.fill(x, y, x + cw, y + 20, color);
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(t), x + cw / 2, y + 6, 0xFFFFFFFF);
        }

        // банк
        double acc = 0;
        if (spinning || done) {
            for (int i = 0; i < Math.min(revealed, strikes); i++) acc += shares[i];
        }
        String bankText = (spinning || done) ? "БАНК: " + Math.round(acc) : "БАНК: —";
        ctx.getMatrices().push();
        ctx.getMatrices().scale(1.5f, 1.5f, 1f);
        ctx.drawTextWithShadow(textRenderer, Text.literal(bankText), (int) (rx / 1.5f), (int) (158 / 1.5f), 0xFFFFE08A);
        ctx.getMatrices().pop();
        if (done) {
            ctx.drawTextWithShadow(textRenderer,
                    Text.literal(bank > 0 ? "Награда выдана предметами в инвентарь!" : "Увы, ничего не выпало."),
                    rx, 180, bank > 0 ? 0xFF55FF55 : 0xFFFF5555);
        }

        goBtn.active = !spinning && !in.isEmpty() && ok;
    }
}
