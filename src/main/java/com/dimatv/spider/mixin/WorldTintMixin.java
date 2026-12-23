package com.dimatv.spider.mixin;

import com.dimatv.spider.VisualModules;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.Camera;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FogRenderer.class)
public abstract class WorldTintMixin {
    @Inject(method = "computeFogColor", at = @At("RETURN"), cancellable = true)
    private void banclient$tintWorldFog(Camera camera, float partialTick, ClientLevel level,
                                        int renderDistance, float darkenWorldAmount,
                                        CallbackInfoReturnable<Vector4f> cir) {
        if (!VisualModules.worldTweaks() || !VisualModules.worldTintEnabled()) return;
        Vector4f original = cir.getReturnValue();
        if (original == null) return;
        int color = VisualModules.worldTint();
        float strength = VisualModules.worldTintStrength();
        float red = ((color >> 16) & 255) / 255.0f;
        float green = ((color >> 8) & 255) / 255.0f;
        float blue = (color & 255) / 255.0f;
        Vector4f tinted = new Vector4f(original);
        tinted.set(
            original.x() + (red - original.x()) * strength,
            original.y() + (green - original.y()) * strength,
            original.z() + (blue - original.z()) * strength,
            original.w
        );
        cir.setReturnValue(tinted);
    }
    @ModifyArgs(
        method = "setupFog",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/fog/FogRenderer;updateBuffer(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V")
    )
    private void banclient$adjustFogDensity(Args args) {
        if (!VisualModules.worldTweaks() || !VisualModules.fogEnabled()) return;
        float density = VisualModules.fogDensity();
        float start = args.get(5);
        float end = args.get(6);
        float span = Math.max(4.0f, end - start);
        float adjustedEnd = Math.max(8.0f, end * (1.0f - density * 0.82f));
        float adjustedStart = Math.max(0.0f, adjustedEnd - span * (1.0f - density * 0.35f));
        args.set(5, adjustedStart);
        args.set(6, adjustedEnd);
    }

}
