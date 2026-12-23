package com.dimatv.spider.mixin;

import com.dimatv.spider.SpiderClient;
import com.dimatv.spider.ClickTpController;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ports LiquidBounce Polar's BlockShapeEvent shrink(x=0.0001,z=0.0001). */
@Mixin(BlockBehaviour.class)
public abstract class PolarCollisionMixin {
    @Inject(method = "getCollisionShape", at = @At("RETURN"), cancellable = true)
    private void spider$shrinkPolarShape(BlockState state, BlockGetter world, BlockPos pos,
                                         CollisionContext context,
                                         CallbackInfoReturnable<VoxelShape> cir) {
        // Block collision shapes are queried during static block bootstrap, before
        // Minecraft has constructed its client singleton. Do not touch client.player
        // until the singleton exists.
        Minecraft client = Minecraft.getInstance();
        if (client == null) return;
        LocalPlayer player = client.player;
        if (player == null) return;

        VoxelShape original = cir.getReturnValue();
        // ClickTP's temporary fake floor is active only during its bounded jump phase.
        if (ClickTpController.requiresCollision()
            && !(state.getBlock() instanceof LiquidBlock)
            && pos.getY() < player.position().y
            && !original.isEmpty()) {
            cir.setReturnValue(Shapes.block());
            return;
        }
        // AirWalk: provide a local collision surface directly beneath the player.
        // This is a client-side collision aid; it does not spoof server onGround packets.
        if (SpiderClient.isAirWalkEnabled() && original.isEmpty()
            && pos.equals(player.blockPosition().below())) {
            cir.setReturnValue(Shapes.block());
            return;
        }

        if (!SpiderClient.isEnabled() || SpiderClient.getMode() != SpiderClient.Mode.POLAR) return;
        if (pos.getY() < player.position().y && !(player.isShiftKeyDown() && player.onGround())) return;
        if (original.isEmpty()) return;

        VoxelShape shrunkShape = Shapes.empty();
        for (AABB box : original.toAabbs()) {
            if (box.getXsize() <= 0.0002 || box.getZsize() <= 0.0002) continue;
            AABB shrunk = box.deflate(0.0001, 0.0, 0.0001);
            shrunkShape = Shapes.or(shrunkShape, Shapes.create(shrunk));
        }
        cir.setReturnValue(shrunkShape.optimize());
    }
}
