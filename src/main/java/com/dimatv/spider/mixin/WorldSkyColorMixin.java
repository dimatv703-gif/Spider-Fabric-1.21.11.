package com.dimatv.spider.mixin;

import com.dimatv.spider.VisualModules;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.SkyRenderState;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Minecraft 1.21.11 moved sky color into SkyRenderState.
 * Tint the extracted render state instead of targeting the removed ClientLevel#getSkyColor method.
 */
@Mixin(SkyRenderer.class)
public abstract class WorldSkyColorMixin {
    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void banclient$tintSky(ClientLevel level, float tickDelta, Camera camera,
                                   SkyRenderState state, CallbackInfo ci) {
        if (!VisualModules.worldTweaks() || !VisualModules.worldTintEnabled()) return;

        int tint = VisualModules.worldTint();
        float strength = VisualModules.worldTintStrength();
        int original = state.skyColor;

        int red = (int)(((original >> 16) & 255) * (1.0f - strength)
                + ((tint >> 16) & 255) * strength);
        int green = (int)(((original >> 8) & 255) * (1.0f - strength)
                + ((tint >> 8) & 255) * strength);
        int blue = (int)((original & 255) * (1.0f - strength)
                + (tint & 255) * strength);

        state.skyColor = (original & 0xFF000000) | (red << 16) | (green << 8) | blue;
    }
}
