package com.dimatv.spider.mixin;

import com.dimatv.spider.VisualModules;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientLevel.class)
public abstract class WorldSkyTintMixin {
    @Inject(method = "getSkyColor", at = @At("RETURN"), cancellable = true)
    private void banclient$tintSky(Vec3 cameraPosition, float tickDelta, CallbackInfoReturnable<Vec3> cir) {
        if (!VisualModules.worldTweaks() || !VisualModules.worldTintEnabled()) return;
        Vec3 original = cir.getReturnValue();
        if (original == null) return;
        int color = VisualModules.worldTint();
        double strength = VisualModules.worldTintStrength();
        double red = ((color >> 16) & 255) / 255.0;
        double green = ((color >> 8) & 255) / 255.0;
        double blue = (color & 255) / 255.0;
        cir.setReturnValue(new Vec3(
                original.x + (red - original.x) * strength,
                original.y + (green - original.y) * strength,
                original.z + (blue - original.z) * strength
        ));
    }
}
