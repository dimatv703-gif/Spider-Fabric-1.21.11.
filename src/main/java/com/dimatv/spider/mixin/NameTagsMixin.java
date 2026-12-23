package com.dimatv.spider.mixin;

import com.dimatv.spider.VisualModules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
public abstract class NameTagsMixin {
    @Inject(method = "shouldShowName", at = @At("HEAD"), cancellable = true)
    private void banclient$hideVanillaPlayerNames(Entity entity, double distanceSquared,
                                                  CallbackInfoReturnable<Boolean> cir) {
        // BanClient renders its configurable tags in AFTER_ENTITIES. Hide vanilla
        // player labels while our module is enabled to avoid duplicate nameplates.
        if (VisualModules.nameTags() && entity instanceof Player && entity != Minecraft.getInstance().player) cir.setReturnValue(false);
    }
}
