package org.cneko.justarod.mixin;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.cneko.justarod.config.PausedVehicle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerList.class)
public abstract class ModulePlayerVehicleMixin {
    // placeNewPlayer reads the returned tag after loading the player. On dedicated
    // servers this may be a different tag from the one passed through the data fixer.
    @Inject(method = "load", at = @At("RETURN"), cancellable = true)
    private void justarod$pauseVehicle(ServerPlayer player, CallbackInfoReturnable<CompoundTag> cir) {
        CompoundTag loaded = cir.getReturnValue();
        CompoundTag filtered = PausedVehicle.pause(player, loaded);
        if (filtered != loaded) cir.setReturnValue(filtered);
    }
}
