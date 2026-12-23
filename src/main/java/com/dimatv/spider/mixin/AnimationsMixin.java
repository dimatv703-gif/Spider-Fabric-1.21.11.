package com.dimatv.spider.mixin;

import com.dimatv.spider.VisualModules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemInHandRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class AnimationsMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow private float mainHandHeight;
    @Shadow private float offHandHeight;

    @Inject(method = "tick", at = @At("TAIL"))
    private void banclient$disableEquipSwapAnimation(CallbackInfo ci) {
        if (!VisualModules.animations() || minecraft.player == null) return;
        // ThunderHack's DisableSwapMain/DisableSwapOff behavior:
        // keep both equip transitions fully raised to remove the item-swap dip.
        if (VisualModules.animationMainHand()) mainHandHeight = 1.0f;
        if (VisualModules.animationOffHand()) offHandHeight = 1.0f;
    }
}
