package com.ruletka;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.MapColor;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;

public class Ruletka implements ModInitializer {
    public static final String MOD_ID = "ruletka";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Block MARKET_BLOCK;
    public static Item MARKET_ITEM;

    @Override
    public void onInitialize() {
        Entries.init();

        MARKET_BLOCK = Registry.register(Registries.BLOCK, Identifier.of(MOD_ID, "organ_market"),
                new Block(AbstractBlock.Settings.create().mapColor(MapColor.RED).strength(3.0f, 6.0f)
                        .sounds(BlockSoundGroup.METAL)));
        MARKET_ITEM = Registry.register(Registries.ITEM, Identifier.of(MOD_ID, "organ_market"),
                new BlockItem(MARKET_BLOCK, new Item.Settings()));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.FUNCTIONAL).register(e -> e.add(MARKET_ITEM));

        PayloadTypeRegistry.playS2C().register(RoulettePayload.ID, RoulettePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SyncPayload.ID, SyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(UpgradeResultPayload.ID, UpgradeResultPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(OrganStatePayload.ID, OrganStatePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(StrikeResultPayload.ID, StrikeResultPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(UpgradePayload.ID, UpgradePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(StrikePayload.ID, StrikePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(OrganActionPayload.ID, OrganActionPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(UpgradePayload.ID, (payload, ctx) ->
                ctx.server().execute(() -> Manager.upgrade(ctx.player(), payload.tenths(), payload.whole(), payload.slot(), payload.target(), payload.count())));
        ServerPlayNetworking.registerGlobalReceiver(StrikePayload.ID, (payload, ctx) ->
                ctx.server().execute(() -> Manager.strike(ctx.player(), payload.tenths(), payload.whole(), payload.slot(), payload.strikes())));
        ServerPlayNetworking.registerGlobalReceiver(OrganActionPayload.ID, (payload, ctx) ->
                ctx.server().execute(() -> Manager.organAction(ctx.player(), payload.organ(), payload.sell())));

        // ПКМ по блоку «Чёрный рынок органов» открывает меню
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (hand != Hand.MAIN_HAND || player.isSneaking()) return ActionResult.PASS;
            if (!world.getBlockState(hit.getBlockPos()).isOf(MARKET_BLOCK)) return ActionResult.PASS;
            if (!world.isClient && player instanceof ServerPlayerEntity sp) {
                Manager.sendOrganState(sp, true);
            }
            return ActionResult.SUCCESS;
        });

        ServerLifecycleEvents.SERVER_STARTED.register(Manager::onStart);
        ServerLifecycleEvents.SERVER_STOPPING.register(Manager::onStop);
        ServerTickEvents.END_SERVER_TICK.register(Manager::tick);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> Manager.onJoin(handler.player));
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, env) -> Commands.register(dispatcher));

        LOGGER.info("Рофл-Рулетка загружена. Записей рулетки: {}", Entries.ALL.size());
    }
}
