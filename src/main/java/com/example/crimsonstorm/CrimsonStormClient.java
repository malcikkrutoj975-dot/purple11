package com.example.crimsonstorm;

import com.example.crimsonstorm.effect.CrimsonLightningRenderer;
import com.example.crimsonstorm.item.CrimsonGauntletItem;
import com.example.crimsonstorm.network.AbilityActionPayload;
import com.example.crimsonstorm.network.LightningBurstPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class CrimsonStormClient implements ClientModInitializer {

    public static KeyBinding NOVA_KEY;
    public static KeyBinding FLASH_STEP_KEY;
    public static KeyBinding CATACLYSM_KEY;

    @Override
    public void onInitializeClient() {
        NOVA_KEY = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.crimsonstorm.nova",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_R,
                "category.crimsonstorm.main"
        ));

        FLASH_STEP_KEY = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.crimsonstorm.flash_step",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_G,
                "category.crimsonstorm.main"
        ));

        CATACLYSM_KEY = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.crimsonstorm.cataclysm",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_V,
                "category.crimsonstorm.main"
        ));

        ClientPlayNetworking.registerGlobalReceiver(LightningBurstPayload.ID, (payload, context) ->
                context.client().execute(() -> CrimsonLightningRenderer.spawnBolt(
                        payload.start(),
                        payload.end(),
                        payload.mode(),
                        payload.intensity()
                ))
        );

        WorldRenderEvents.AFTER_ENTITIES.register(CrimsonLightningRenderer::onWorldRender);
        HudRenderCallback.EVENT.register((drawContext, renderCounter) ->
                CrimsonLightningRenderer.renderHudFlash(drawContext, renderCounter.getTickDelta(true))
        );

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;

            CrimsonLightningRenderer.tickClientAura(client);

            boolean holdingGauntlet = client.player.getMainHandStack().getItem() instanceof CrimsonGauntletItem
                    || client.player.getOffHandStack().getItem() instanceof CrimsonGauntletItem;

            if (!holdingGauntlet) return;

            if (NOVA_KEY.wasPressed()) {
                ClientPlayNetworking.send(new AbilityActionPayload(1));
            }
            if (FLASH_STEP_KEY.wasPressed()) {
                ClientPlayNetworking.send(new AbilityActionPayload(2));
            }
            if (CATACLYSM_KEY.wasPressed()) {
                ClientPlayNetworking.send(new AbilityActionPayload(3));
            }
        });
    }
}
