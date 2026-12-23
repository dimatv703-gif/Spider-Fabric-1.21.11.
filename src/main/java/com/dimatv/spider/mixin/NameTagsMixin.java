package com.dimatv.spider.mixin;

import com.dimatv.spider.VisualModules;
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
    private void banclient$showPlayerNames(Entity entity, double distanceSquared,
                                           CallbackInfoReturnable<Boolean> cir) {
        if (VisualModules.nameTags() && entity instanceof Player) {
            cir.setReturnValue(true);
        }
    }
}
