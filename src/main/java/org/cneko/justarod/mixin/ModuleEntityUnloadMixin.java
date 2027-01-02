package org.cneko.justarod.mixin;

import net.minecraft.world.level.entity.EntityPersistentStorage;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.cneko.justarod.config.PausedResidents;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PersistentEntitySectionManager.class)
public abstract class ModuleEntityUnloadMixin {
    @Shadow @Final private EntityPersistentStorage<?> permanentStorage;

    // A pending load returns false and will be retried. Release only after the
    // successful final write, which already owns a deep copy of all residents.
    @Inject(method = "processChunkUnload", at = @At("RETURN"))
    private void justarod$unload(long chunk, CallbackInfoReturnable<Boolean> ci) {
        if (ci.getReturnValueZ() && permanentStorage instanceof PausedResidents.Storage storage) {
            storage.justarod$forgetResidents(chunk);
        }
    }
}
