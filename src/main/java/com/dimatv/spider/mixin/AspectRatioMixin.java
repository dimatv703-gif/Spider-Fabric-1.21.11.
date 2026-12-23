package com.dimatv.spider.mixin;

import com.dimatv.spider.VisualModules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class AspectRatioMixin {
    @Inject(method = "getProjectionMatrix(F)Lorg/joml/Matrix4f;", at = @At("RETURN"), cancellable = true)
    private void banclient$applyAspectRatio(float fov, CallbackInfoReturnable<Matrix4f> cir) {
        if (!VisualModules.aspectRatio()) return;
        Minecraft client = Minecraft.getInstance();
        if (client.getWindow().getHeight() <= 0) return;
        float actual = (float) client.getWindow().getWidth() / (float) client.getWindow().getHeight();
        float target = VisualModules.ratio();
        if (target <= 0.0f) return;
        Matrix4f projection = new Matrix4f(cir.getReturnValue());
        projection.m00(projection.m00() * (actual / target));
        cir.setReturnValue(projection);
    }
}
