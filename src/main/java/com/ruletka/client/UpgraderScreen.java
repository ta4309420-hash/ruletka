package com.ruletka.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.lwjgl.glfw.GLFW;

import com.ruletka.UpgradePayload;
import com.ruletka.UpgradeResultPayload;
import com.ruletka.Values;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

/**
 * Апгрейдер. Слева: инвентарь (нажми на предмет — он кладётся в апгрейдер). Справа: выбор цели (любой разрешённый
 * предмет/блок, шанс считается по ценности). По центру — колесо шанса. Либо выбери шанс/множитель кнопками.
 */
public class UpgraderScreen extends Screen {
    private static final int R_OUT = 62;
    private static final int R_IN = 46;
    private static final long SPIN_MS = 5000;
    private static final int GOLD = 0xFFD34D;
    private static final int GRID = 162;   // ширина сетки 9 слотов по 18

    private static final int[] CHANCES = {900, 800, 750, 600, 500, 250, 100, 10};   // 90,80,75,60,50,25,10,1 %
    private static final int[] MULTS = {2, 5, 10, 100, 1000};

    private static List<Item> ALL_TARGETS;
    private static Map<Item, String> NAMES;

    private int tenths = 500;
    private boolean whole = false;
    private int selectedSlot = -1;
    private Item target = null;
    private int targetCount = 1;

    private boolean spinning;
    private boolean hasResult;
    private boolean win;
    private int rollPct100;
    private int targetValue;
    private String rewardName = "";
    private long spinStart;
    private double finalTheta;
    private int lastTick = -1;

    private ButtonWidget[] chanceBtns;
    private ButtonWidget[] multBtns;
    private ButtonWidget countBtn;
    private ButtonWidget goBtn;
    private ButtonWidget resetBtn;
    private ButtonWidget[] cntBtns;
    private TextFieldWidget search;

    private String query = "";
    private List<Item> shown = new ArrayList<>();
    private int scroll = 0;
    private int lx, rx;

    private ItemStack hoverStack = ItemStack.EMPTY;

    private static UpgraderScreen current;

    public UpgraderScreen() {
        super(Text.literal("Апгрейдер"));
        buildTargets();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) {
            int hs = mc.player.getInventory().selectedSlot;
            if (!mc.player.getInventory().getStack(hs).isEmpty()) selectedSlot = hs;
        }
    }

    public static void onResult(UpgradeResultPayload p) {
        if (current != null) current.begin(p);
    }

    private static void buildTargets() {
        if (ALL_TARGETS != null) return;
        ALL_TARGETS = new ArrayList<>();
        NAMES = new HashMap<>();
        for (Item it : Registries.ITEM) {
            if (Values.forbidden(it)) continue;
            ALL_TARGETS.add(it);
            NAMES.put(it, new ItemStack(it).getName().getString().toLowerCase());
        }
        ALL_TARGETS.sort(Comparator.comparing(NAMES::get));
    }

    private void rebuild() {
        shown = new ArrayList<>();
        for (Item it : ALL_TARGETS) {
            if (query.isEmpty() || NAMES.get(it).contains(query)) shown.add(it);
        }
        scroll = 0;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    protected void init() {
        current = this;
        int cx = width / 2;
        int cy = wheelCenterY();
        lx = Math.max(2, cx - 131 - GRID);
        rx = Math.min(width - GRID - 2, cx + 131);
        int rowY = cy + R_OUT + 14;

        chanceBtns = new ButtonWidget[CHANCES.length];
        int bw = 30;
        int startX = cx - (CHANCES.length * (bw + 2) - 2) / 2;
        for (int i = 0; i < CHANCES.length; i++) {
            final int v = CHANCES[i];
            chanceBtns[i] = ButtonWidget.builder(Text.literal(pctText(v)), b -> setTenths(v))
                    .dimensions(startX + i * (bw + 2), rowY, bw, 18).build();
            addDrawableChild(chanceBtns[i]);
        }

        multBtns = new ButtonWidget[MULTS.length];
        int mw = 46;
        int mx = cx - (MULTS.length * (mw + 2) - 2) / 2;
        for (int i = 0; i < MULTS.length; i++) {
            final int m = MULTS[i];
            multBtns[i] = ButtonWidget.builder(Text.literal("x" + m), b -> setTenths(Math.round(1000f / m)))
                    .dimensions(mx + i * (mw + 2), rowY + 21, mw, 18).build();
            addDrawableChild(multBtns[i]);
        }

        countBtn = ButtonWidget.builder(Text.literal(""), b -> {
            whole = !whole;
            hasResult = false;
            refresh();
        }).dimensions(lx, 184, GRID, 16).build();
        addDrawableChild(countBtn);

        resetBtn = ButtonWidget.builder(Text.literal("Сбросить цель"), b -> {
            target = null;
            targetCount = 1;
            hasResult = false;
            refresh();
        }).dimensions(rx, 204, GRID, 16).build();
        addDrawableChild(resetBtn);

        String[] cl = {"-8", "-1", "+1", "+8"};
        int[] cd = {-8, -1, 1, 8};
        cntBtns = new ButtonWidget[4];
        for (int i = 0; i < 4; i++) {
            final int d = cd[i];
            cntBtns[i] = ButtonWidget.builder(Text.literal(cl[i]), b -> changeCount(d))
                    .dimensions(rx + i * 41, 222, 39, 16).build();
            addDrawableChild(cntBtns[i]);
        }

        goBtn = ButtonWidget.builder(Text.literal("УЛУЧШИТЬ"), b -> go())
                .dimensions(cx - 60, rowY + 44, 120, 22).build();
        addDrawableChild(goBtn);

        search = new TextFieldWidget(textRenderer, rx, 34, GRID, 14, Text.literal("Поиск"));
        search.setPlaceholder(Text.literal("Поиск предмета / блока..."));
        search.setText(query);
        search.setChangedListener(s -> {
            query = s.toLowerCase().trim();
            rebuild();
        });
        addDrawableChild(search);

        addDrawableChild(ButtonWidget.builder(Text.literal("СТРАЙКИ >"),
                b -> MinecraftClient.getInstance().setScreen(new StrikeScreen()))
                .dimensions(width - 100, 4, 96, 16).build());

        rebuild();
        refresh();
    }

    private int wheelCenterY() {
        return Math.max(R_OUT + 24, height / 2 - 34);
    }

    private static String pctText(int tenths) {
        return tenths % 10 == 0 ? (tenths / 10) + "%" : (tenths / 10.0) + "%";
    }

    private void setTenths(int v) {
        if (spinning) return;
        target = null;
        tenths = v;
        hasResult = false;
        refresh();
    }

    private ItemStack slotStack() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || selectedSlot < 0 || selectedSlot >= 36) return ItemStack.EMPTY;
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

    /** Шанс (в десятых долях %) при выбранной цели; меньше 1 — цель слишком дорогая. */
    private long rawTenths() {
        if (target == null) return tenths;
        return inValue() * 1000L / ((long) Math.max(1, Values.of(target)) * targetCount);
    }

    private boolean tooExpensive() {
        return target != null && inValue() > 0 && rawTenths() < 1;
    }

    private void changeCount(int d) {
        if (spinning || target == null) return;
        targetCount = Math.max(1, Math.min(256, targetCount + d));
        hasResult = false;
        refresh();
    }

    private void refresh() {
        for (int i = 0; i < CHANCES.length; i++) {
            boolean sel = target == null && CHANCES[i] == tenths;
            chanceBtns[i].setMessage(sel ? Text.literal(pctText(CHANCES[i])).formatted(Formatting.GOLD, Formatting.BOLD)
                    : Text.literal(pctText(CHANCES[i])).formatted(Formatting.WHITE));
        }
        for (int i = 0; i < MULTS.length; i++) {
            boolean sel = target == null && Math.round(1000f / MULTS[i]) == tenths;
            multBtns[i].setMessage(sel ? Text.literal("x" + MULTS[i]).formatted(Formatting.GOLD, Formatting.BOLD)
                    : Text.literal("x" + MULTS[i]).formatted(Formatting.WHITE));
        }
        countBtn.setMessage(Text.literal(whole ? "Количество: вся стопка" : "Количество: 1 шт."));
        resetBtn.active = target != null && !spinning;
        for (ButtonWidget b : cntBtns) b.active = target != null && !spinning;
        goBtn.active = !spinning;
    }

    private void go() {
        if (spinning || slotStack().isEmpty() || tooExpensive()) return;
        String t = target == null ? "" : Registries.ITEM.getId(target).toString();
        ClientPlayNetworking.send(new UpgradePayload(tenths, whole, selectedSlot, t, targetCount));
    }

    private void begin(UpgradeResultPayload p) {
        spinning = true;
        hasResult = false;
        win = p.win();
        rollPct100 = p.roll100();
        targetValue = p.target();
        tenths = p.tenths();
        rewardName = "";
        if (!p.reward().isEmpty()) {
            Identifier id = Identifier.tryParse(p.reward());
            if (id != null && Registries.ITEM.containsId(id)) rewardName = new ItemStack(Registries.ITEM.get(id)).getName().getString() + " ×" + targetCount;
        }
        spinStart = System.currentTimeMillis();
        finalTheta = -(5 * 360.0 + rollPct100 * 0.036);
        lastTick = -1;
        refresh();
    }

    // ───────────── ввод ─────────────

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_R && !(search != null && search.isFocused())) {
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

    private int targetAt(double mx, double my) {
        for (int r = 0; r < 5; r++)
            for (int c = 0; c < 9; c++)
                if (hit(mx, my, rx + c * 18, 52 + r * 18, 18, 18)) {
                    int idx = (scroll + r) * 9 + c;
                    return idx < shown.size() ? idx : -1;
                }
        return -1;
    }

    private static boolean hit(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (!spinning && button == 0) {
            int s = invSlotAt(mx, my);
            if (s >= 0) {
                MinecraftClient mc = MinecraftClient.getInstance();
                if (mc.player != null && !mc.player.getInventory().getStack(s).isEmpty()) {
                    selectedSlot = (selectedSlot == s) ? -1 : s;
                    hasResult = false;
                    refresh();
                }
                return true;
            }
            int t = targetAt(mx, my);
            if (t >= 0) {
                target = shown.get(t);
                targetCount = 1;
                hasResult = false;
                refresh();
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        if (hit(mx, my, rx, 52, GRID, 90)) {
            int maxScroll = Math.max(0, (int) Math.ceil(shown.size() / 9.0) - 5);
            scroll = Math.max(0, Math.min(maxScroll, scroll - (int) Math.signum(vertical)));
            return true;
        }
        return super.mouseScrolled(mx, my, horizontal, vertical);
    }

    @Override
    public void removed() {
        if (current == this) current = null;
    }

    // ───────────── отрисовка ─────────────

    private static int argb(int a, int rgb) {
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    private void cell(DrawContext ctx, int x, int y, ItemStack s, boolean selected, int mouseX, int mouseY) {
        ctx.fill(x, y, x + 17, y + 17, selected ? 0xFF6A5A1E : 0xFF2B2B33);
        if (selected) {
            ctx.fill(x, y, x + 17, y + 1, argb(255, GOLD));
            ctx.fill(x, y + 16, x + 17, y + 17, argb(255, GOLD));
            ctx.fill(x, y, x + 1, y + 17, argb(255, GOLD));
            ctx.fill(x + 16, y, x + 17, y + 17, argb(255, GOLD));
        }
        if (!s.isEmpty()) {
            ctx.drawItem(s, x + 1, y + 1);
            if (s.getCount() > 1) {
                String cnt = String.valueOf(s.getCount());
                ctx.getMatrices().push();
                ctx.getMatrices().translate(0f, 0f, 200f);
                ctx.drawText(textRenderer, cnt, x + 17 - textRenderer.getWidth(cnt), y + 9, 0xFFFFFFFF, true);
                ctx.getMatrices().pop();
            }
            if (hit(mouseX, mouseY, x, y, 18, 18)) hoverStack = s;
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        MinecraftClient mc = MinecraftClient.getInstance();
        int cx = width / 2;
        int cy = wheelCenterY();
        long now = System.currentTimeMillis();
        hoverStack = ItemStack.EMPTY;

        // шанс при выбранной цели пересчитывается сам
        if (!spinning && !hasResult && target != null) {
            long raw = rawTenths();
            tenths = (int) Math.max(1, Math.min(950, inValue() == 0 ? 500 : raw));
        }

        // положение кольца
        double theta;
        if (spinning) {
            double t = Math.min(1.0, (now - spinStart) / (double) SPIN_MS);
            double e = 1 - Math.pow(1 - t, 4);
            theta = e * finalTheta;
            int tick = (int) (Math.abs(theta) / 10.0);
            if (tick != lastTick) {
                lastTick = tick;
                if (t < 1.0) mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.5f));
            }
            if (t >= 1.0) {
                spinning = false;
                hasResult = true;
                mc.getSoundManager().play(PositionedSoundInstance.master(
                        win ? SoundEvents.ENTITY_PLAYER_LEVELUP : SoundEvents.ENTITY_VILLAGER_NO, 1f));
                refresh();
            }
        } else if (hasResult) {
            theta = finalTheta;
        } else {
            theta = -(now % 60000L) / 1000.0 * 6.0;
        }

        // ── колесо
        Gfx.disc(ctx, cx, cy, R_IN - 2, 0xFF2A2417, 0xFF14120C);
        Gfx.arc(ctx, cx, cy, R_IN, R_OUT, 0, 360, 0xFF17171F);
        float zone = tenths / 10f * 3.6f;
        int zoneColor = hasResult ? (win ? 0xFF4CC15A : 0xFFC9A227) : 0xFFD9B13A;
        Gfx.arc(ctx, cx, cy, R_IN, R_OUT, (float) theta, (float) theta + zone, zoneColor);
        Gfx.arc(ctx, cx, cy, R_OUT, R_OUT + 1.5f, 0, 360, 0xFF8A7A3A);
        Gfx.arc(ctx, cx, cy, R_IN - 1.5f, R_IN, 0, 360, 0xFF8A7A3A);
        for (int a = 0; a < 360; a += 10) {
            Gfx.arc(ctx, cx, cy, R_OUT - 9, R_OUT - 3, (float) theta + a - 0.7f, (float) theta + a + 0.7f, 0x77FFFFFF);
        }
        Gfx.pointer(ctx, cx, cy - R_OUT - 9, cy - R_OUT + 17, 9);

        // ── центр колеса
        ctx.getMatrices().push();
        ctx.getMatrices().scale(2f, 2f, 1f);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(pctText(tenths)), cx / 2, (cy - 14) / 2, 0xFFE6E6E6);
        ctx.getMatrices().pop();
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("x" + String.format("%.2f", 1000.0 / tenths)), cx, cy + 4, 0xFFAAAAAA);
        String label;
        int labelColor;
        if (spinning) {
            label = "КРУТИМ...";
            labelColor = 0xFFFFE08A;
        } else if (hasResult) {
            label = win ? "ВЫИГРЫШ!" : "ПРОИГРЫШ";
            labelColor = win ? 0xFF55FF55 : 0xFFFF5555;
        } else if (slotStack().isEmpty()) {
            label = "ПОЛОЖИ ПРЕДМЕТ";
            labelColor = 0xFF7F8493;
        } else if (tooExpensive()) {
            label = "ЦЕЛЬ ДОРОГОВАТА";
            labelColor = 0xFFFF7777;
        } else {
            label = "ГОТОВ К ИГРЕ";
            labelColor = 0xFF7F8493;
        }
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(label), cx, cy + 18, labelColor);
        if (hasResult && win && !rewardName.isEmpty()) {
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Получено: " + rewardName), cx, cy + R_OUT + 1, 0xFF55FF55);
        }

        // ── левая часть: инвентарь
        ctx.drawTextWithShadow(textRenderer, Text.literal("ИНВЕНТАРЬ (нажми на предмет)"), lx, 24, argb(255, GOLD));
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 9; c++) {
                int idx = 9 + r * 9 + c;
                cell(ctx, lx + c * 18, 36 + r * 18, mc.player == null ? ItemStack.EMPTY : mc.player.getInventory().getStack(idx),
                        idx == selectedSlot, mouseX, mouseY);
            }
        for (int c = 0; c < 9; c++) {
            cell(ctx, lx + c * 18, 94, mc.player == null ? ItemStack.EMPTY : mc.player.getInventory().getStack(c),
                    c == selectedSlot, mouseX, mouseY);
        }

        // ── левая часть: что в апгрейдере
        int py = 118;
        ctx.fill(lx, py, lx + GRID, py + 62, argb(0xAA, 0x0C0C14));
        ctx.drawTextWithShadow(textRenderer, Text.literal("В АПГРЕЙДЕРЕ"), lx + 4, py + 4, argb(255, GOLD));
        ItemStack in = slotStack();
        if (in.isEmpty()) {
            ctx.drawTextWithShadow(textRenderer, Text.literal("Пусто. Нажми на предмет"), lx + 4, py + 24, 0xFFFF7777);
            ctx.drawTextWithShadow(textRenderer, Text.literal("в инвентаре выше."), lx + 4, py + 34, 0xFFFF7777);
        } else {
            ctx.getMatrices().push();
            ctx.getMatrices().scale(2f, 2f, 1f);
            ctx.drawItem(in, (lx + 6) / 2, (py + 18) / 2);
            ctx.getMatrices().pop();
            ctx.drawTextWithShadow(textRenderer, in.getName(), lx + 44, py + 18, 0xFFFFFFFF);
            ctx.drawTextWithShadow(textRenderer, Text.literal("Ценность: " + Values.of(in.getItem()) + " × " + inCount()),
                    lx + 44, py + 30, 0xFFAAAAAA);
            ctx.drawTextWithShadow(textRenderer, Text.literal("Итого: " + inValue()), lx + 44, py + 42, 0xFFFFE08A);
        }

        // ── правая часть: выбор цели
        ctx.drawTextWithShadow(textRenderer, Text.literal("ЦЕЛЬ: выбери что получить"), rx, 24, argb(255, GOLD));
        int maxScroll = Math.max(0, (int) Math.ceil(shown.size() / 9.0) - 5);
        scroll = Math.min(scroll, maxScroll);
        for (int r = 0; r < 5; r++)
            for (int c = 0; c < 9; c++) {
                int idx = (scroll + r) * 9 + c;
                int x = rx + c * 18;
                int y = 52 + r * 18;
                if (idx < shown.size()) {
                    Item it = shown.get(idx);
                    cell(ctx, x, y, new ItemStack(it), it == target, mouseX, mouseY);
                } else {
                    ctx.fill(x, y, x + 17, y + 17, 0xFF1A1A20);
                }
            }
        ctx.drawTextWithShadow(textRenderer, Text.literal("Найдено: " + shown.size()), rx, 144, 0xFF888888);

        int ty = 154;
        ctx.fill(rx, ty, rx + GRID, ty + 48, argb(0xAA, 0x0C0C14));
        if (target == null) {
            ctx.drawTextWithShadow(textRenderer, Text.literal("Цель не выбрана."), rx + 4, ty + 6, 0xFFAAAAAA);
            ctx.drawTextWithShadow(textRenderer, Text.literal("Работают кнопки шанса и"), rx + 4, ty + 18, 0xFFAAAAAA);
            ctx.drawTextWithShadow(textRenderer, Text.literal("множителя под колесом."), rx + 4, ty + 28, 0xFFAAAAAA);
        } else {
            ctx.getMatrices().push();
            ctx.getMatrices().scale(2f, 2f, 1f);
            ctx.drawItem(new ItemStack(target), (rx + 6) / 2, (ty + 8) / 2);
            ctx.getMatrices().pop();
            ctx.drawTextWithShadow(textRenderer, new ItemStack(target).getName(), rx + 44, ty + 6, 0xFFFFFFFF);
            ctx.drawTextWithShadow(textRenderer, Text.literal(targetCount + " шт. = " + ((long) Values.of(target) * targetCount)), rx + 44, ty + 18, 0xFFAAAAAA);
            String ch = in.isEmpty() ? "Положи предмет" : (tooExpensive() ? "Слишком дорого!" : "Шанс: " + pctText(tenths));
            ctx.drawTextWithShadow(textRenderer, Text.literal(ch), rx + 44, ty + 30, tooExpensive() ? 0xFFFF7777 : 0xFFFFE08A);
        }

        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("АПГРЕЙДЕР   •   R или Esc — закрыть"), cx, 8, argb(255, GOLD));

        if (!hoverStack.isEmpty()) {
            ctx.drawTooltip(textRenderer, List.<Text>of(hoverStack.getName(),
                    Text.literal("Ценность: " + Values.of(hoverStack.getItem()))), mouseX, mouseY);
        }
    }
}
