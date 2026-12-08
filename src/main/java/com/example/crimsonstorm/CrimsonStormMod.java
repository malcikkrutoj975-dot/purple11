package com.example.crimsonstorm;

import com.example.crimsonstorm.item.CrimsonGauntletItem;
import com.example.crimsonstorm.network.AbilityActionPayload;
import com.example.crimsonstorm.network.LightningBurstPayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CrimsonStormMod implements ModInitializer {
    public static final String MOD_ID = "crimsonstorm";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static final Item CRIMSON_GAUNTLET = Registry.register(
            Registries.ITEM,
            Identifier.of(MOD_ID, "crimson_gauntlet"),
            new CrimsonGauntletItem(new Item.Settings().maxCount(1).fireproof().rarity(Rarity.EPIC))
    );

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playS2C().register(
                LightningBurstPayload.ID,
                LightningBurstPayload.CODEC
        );
        PayloadTypeRegistry.playC2S().register(
                AbilityActionPayload.ID,
                AbilityActionPayload.CODEC
        );

        ServerPlayNetworking.registerGlobalReceiver(AbilityActionPayload.ID, (payload, context) ->
                context.server().execute(() -> {
                    var player = context.player();
                    if (player.getMainHandStack().getItem() instanceof CrimsonGauntletItem
                            || player.getOffHandStack().getItem() instanceof CrimsonGauntletItem) {
                        switch (payload.action()) {
                            case 1 -> CrimsonGauntletItem.triggerCrimsonNova(player.getServerWorld(), player);
                            case 2 -> CrimsonGauntletItem.triggerCrimsonFlashStep(player.getServerWorld(), player);
                            case 3 -> CrimsonGauntletItem.triggerCrimsonCataclysm(player.getServerWorld(), player);
                        }
                    }
                })
        );

        ServerTickEvents.END_SERVER_TICK.register(CrimsonGauntletItem::tickDelayedEffects);

        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(entries ->
                entries.add(CRIMSON_GAUNTLET)
        );

        LOGGER.info("Crimson Storm v3.0 (100% Custom 3D VFX) initialized!");
    }
}
