package com.ruletka.client;

import org.lwjgl.glfw.GLFW;

import com.ruletka.Entries;
import com.ruletka.OrganStatePayload;
import com.ruletka.RoulettePayload;
import com.ruletka.StrikeResultPayload;
import com.ruletka.SyncPayload;
import com.ruletka.UpgradeResultPayload;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;

public class RuClient implements ClientModInitializer {
    private static KeyBinding upgraderKey;

    @Override
    public void onInitializeClient() {
        Entries.init();

        upgraderKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.ruletka.upgrader",
                InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.ruletka"));

        ClientPlayNetworking.registerGlobalReceiver(RoulettePayload.ID, (payload, ctx) -> RouletteHud.start(payload));
        ClientPlayNetworking.registerGlobalReceiver(SyncPayload.ID, (payload, ctx) -> RouletteHud.sync(payload));
        ClientPlayNetworking.registerGlobalReceiver(UpgradeResultPayload.ID, (payload, ctx) -> UpgraderScreen.onResult(payload));
        ClientPlayNetworking.registerGlobalReceiver(StrikeResultPayload.ID, (payload, ctx) -> StrikeScreen.onResult(payload));
        ClientPlayNetworking.registerGlobalReceiver(OrganStatePayload.ID, (payload, ctx) -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            OrganScreen cur = OrganScreen.current();
            if (cur != null && mc.currentScreen == cur) {
                cur.update(payload.mask());
            } else if (payload.open()) {
                mc.setScreen(new OrganScreen(payload.mask()));
            }
        });

        HudRenderCallback.EVENT.register(RouletteHud::render);

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (upgraderKey.wasPressed()) {
                if (mc.player != null && mc.currentScreen == null) mc.setScreen(new UpgraderScreen());
            }
        });
    }
}
