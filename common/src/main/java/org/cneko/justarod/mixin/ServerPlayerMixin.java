package org.cneko.justarod.mixin;

import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public class ServerPlayerMixin {
    @Inject(method = "restoreFrom",at = @At("HEAD"))
    public void copyFrom(ServerPlayer oldPlayer, boolean alive, CallbackInfo ci) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        // 26.x：编译期接口由 mixin 注入，需显式转换
        net.minecraft.nbt.CompoundTag hosted = ((org.cneko.justarod.ascaris.AscarisHost) (Object) oldPlayer).getHostedAscarisNbt();
        if (hosted != null && !hosted.isEmpty()) {
            ((org.cneko.justarod.ascaris.AscarisHost) (Object) player).setHostedAscarisNbt(hosted.copy());
        }
        var oldScale = oldPlayer.getAttribute(org.cneko.justarod.JRAttributes.PLAYER_CUTE_SCALE);
        var newScale = player.getAttribute(org.cneko.justarod.JRAttributes.PLAYER_CUTE_SCALE);
        if (oldScale != null && newScale != null && Math.abs(oldScale.getBaseValue() - 1.0) > 0.001) {
            newScale.setBaseValue(oldScale.getBaseValue());
        }
    }
}
