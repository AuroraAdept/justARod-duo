package org.cneko.justarod.mixin;

import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.cneko.justarod.roach.RoachInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class RoachServerInteractionMixin {
    // Wait for the normal packet handoff. The Netty thread must not inspect player or vehicle state.
    @Unique private static final String JUSTAROD_SERVER_HANDOFF =
            "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread("
                    + "Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;"
                    + "Lnet/minecraft/server/level/ServerLevel;)V";

    @Inject(method = "handlePlayerAction", cancellable = true,
            at = @At(value = "INVOKE", target = JUSTAROD_SERVER_HANDOFF, shift = At.Shift.AFTER))
    private void justarod$blockSkyDropAction(ServerboundPlayerActionPacket packet, CallbackInfo ci) {
        justarod$cancelSkyDropInteraction(packet.getSequence(), ci);
    }

    @Inject(method = "handleUseItemOn", cancellable = true,
            at = @At(value = "INVOKE", target = JUSTAROD_SERVER_HANDOFF, shift = At.Shift.AFTER))
    private void justarod$blockSkyDropUseOn(ServerboundUseItemOnPacket packet, CallbackInfo ci) {
        justarod$cancelSkyDropInteraction(packet.getSequence(), ci);
    }

    @Inject(method = "handleUseItem", cancellable = true,
            at = @At(value = "INVOKE", target = JUSTAROD_SERVER_HANDOFF, shift = At.Shift.AFTER))
    private void justarod$blockSkyDropUse(ServerboundUseItemPacket packet, CallbackInfo ci) {
        justarod$cancelSkyDropInteraction(packet.getSequence(), ci);
    }

    @Inject(method = "handleInteract", cancellable = true,
            at = @At(value = "INVOKE", target = JUSTAROD_SERVER_HANDOFF, shift = At.Shift.AFTER))
    private void justarod$blockSkyDropInteract(CallbackInfo ci) {
        justarod$cancelSkyDropInteraction(-1, ci);
    }

    @Unique
    private void justarod$cancelSkyDropInteraction(int sequence, CallbackInfo ci) {
        ServerGamePacketListenerImpl handler = (ServerGamePacketListenerImpl) (Object) this;
        if (RoachInput.isAscending(handler.player)) {
            // Release client-side block predictions even when the interaction is denied.
            if (sequence >= 0) handler.ackBlockChangesUpTo(sequence);
            ci.cancel();
        }
    }
}
