package com.dimatv.spider.mixin;

import com.dimatv.spider.ClickTpController;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Buffers outgoing packets at the network connection while ClickTP is active. */
@Mixin(Connection.class)
public abstract class ConnectionMixin {
    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"), cancellable = true)
    private void spider$bufferClickTpPackets(Packet<?> packet, CallbackInfo ci) {
        if (ClickTpController.queuePacket(packet)) ci.cancel();
    }
}
