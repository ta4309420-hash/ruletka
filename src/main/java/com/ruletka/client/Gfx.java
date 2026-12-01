package com.ruletka.client;

import com.mojang.blaze3d.systems.RenderSystem;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;

/** Рисование дуг, кругов и стрелки (для колеса апгрейдера). Угол 0 — вверх, по часовой стрелке. */
public final class Gfx {
    private Gfx() {}

    private static void begin(DrawContext ctx) {
        ctx.draw(); // сбросить накопленные обычные отрисовки, чтобы порядок слоёв не сломался
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
    }

    private static void end() {
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    /** Кольцевой сектор от радиуса r0 до r1, от угла a0 до a1 (в градусах). */
    public static void arc(DrawContext ctx, float cx, float cy, float r0, float r1, float a0, float a1, int argb) {
        int steps = Math.max(2, (int) Math.ceil(Math.abs(a1 - a0) / 3f));
        Matrix4f m = ctx.getMatrices().peek().getPositionMatrix();
        BufferBuilder b = Tessellator.getInstance().begin(VertexFormat.DrawMode.TRIANGLE_STRIP, VertexFormats.POSITION_COLOR);
        for (int i = 0; i <= steps; i++) {
            float a = a0 + (a1 - a0) * i / steps;
            double rad = Math.toRadians(a);
            float s = (float) Math.sin(rad);
            float c = (float) -Math.cos(rad);
            b.vertex(m, cx + s * r0, cy + c * r0, 0f).color(argb);
            b.vertex(m, cx + s * r1, cy + c * r1, 0f).color(argb);
        }
        begin(ctx);
        BufferRenderer.drawWithGlobalProgram(b.end());
        end();
    }

    /** Закрашенный круг. */
    public static void disc(DrawContext ctx, float cx, float cy, float r, int argbCenter, int argbEdge) {
        Matrix4f m = ctx.getMatrices().peek().getPositionMatrix();
        BufferBuilder b = Tessellator.getInstance().begin(VertexFormat.DrawMode.TRIANGLE_FAN, VertexFormats.POSITION_COLOR);
        b.vertex(m, cx, cy, 0f).color(argbCenter);
        for (int i = 0; i <= 72; i++) {
            double rad = Math.toRadians(i * 5.0);
            b.vertex(m, cx + (float) Math.sin(rad) * r, cy - (float) Math.cos(rad) * r, 0f).color(argbEdge);
        }
        begin(ctx);
        BufferRenderer.drawWithGlobalProgram(b.end());
        end();
    }

    /** Золотая стрелка-указатель, смотрит остриём вниз. (x, topY) — верхняя середина, tipY — остриё. */
    public static void pointer(DrawContext ctx, float x, float topY, float tipY, float halfW) {
        Matrix4f m = ctx.getMatrices().peek().getPositionMatrix();
        float notch = topY + (tipY - topY) * 0.25f;
        BufferBuilder b = Tessellator.getInstance().begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
        int light = 0xFFFFE08A;
        int dark = 0xFFC9971F;
        // левая половина (светлая)
        b.vertex(m, x - halfW, topY, 0f).color(light);
        b.vertex(m, x, notch, 0f).color(light);
        b.vertex(m, x, tipY, 0f).color(0xFFFFC94D);
        // правая половина (тёмная)
        b.vertex(m, x + halfW, topY, 0f).color(dark);
        b.vertex(m, x, tipY, 0f).color(0xFFE0A526);
        b.vertex(m, x, notch, 0f).color(dark);
        begin(ctx);
        BufferRenderer.drawWithGlobalProgram(b.end());
        end();
    }
}
