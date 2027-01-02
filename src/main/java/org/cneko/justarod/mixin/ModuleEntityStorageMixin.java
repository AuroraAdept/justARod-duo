package org.cneko.justarod.mixin;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.EntityStorage;
import net.minecraft.world.level.entity.ChunkEntities;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.config.PausedResidents;
import org.cneko.justarod.config.RoleModules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Filtering in EntityJoinLevelEvent alone would cause the next autosave to delete a pet.
 * Filter after vanilla data fixing, before instantiation. Each dimension owns its own
 * store. The deserializer runs off-thread, and saves run on the main server thread.
 */
@Mixin(EntityStorage.class)
public abstract class ModuleEntityStorageMixin implements PausedResidents.Storage {
    @Unique private final Map<Long, PausedResidents> justarod$paused = new ConcurrentHashMap<>();

    @Inject(method = "upgradeChunkTag", at = @At("RETURN"), cancellable = true)
    private void justarod$filter(CompoundTag input, CallbackInfoReturnable<CompoundTag> cir) {
        if (JRConfig.moduleSettings() == JRConfig.ALL_MODULES) return;
        CompoundTag fixed = cir.getReturnValue();
        for (Tag entry : fixed.getList("Entities", Tag.TAG_COMPOUND)) {
            if (!RoleModules.containsDisabled((CompoundTag) entry)) continue;
            int[] pos = fixed.getIntArray("Position");
            if (pos.length != 2) throw new IllegalStateException("Missing resident chunk position");
            CompoundTag active = fixed.copy();
            PausedResidents paused = new PausedResidents();
            paused.separate(active);
            justarod$paused.put(ChunkPos.asLong(pos[0], pos[1]), paused);
            cir.setReturnValue(active);
            return;
        }
    }

    @Redirect(method = "storeEntities", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/entity/ChunkEntities;isEmpty()Z"))
    private boolean justarod$empty(ChunkEntities<Entity> chunk) {
        return chunk.isEmpty() && !justarod$paused.containsKey(chunk.getPos().toLong());
    }

    @ModifyArg(method = "storeEntities", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/world/level/chunk/storage/IOWorker;store(Lnet/minecraft/world/level/ChunkPos;Lnet/minecraft/nbt/CompoundTag;)Ljava/util/concurrent/CompletableFuture;"), index = 1)
    private CompoundTag justarod$save(ChunkPos pos, CompoundTag root) {
        PausedResidents paused = justarod$paused.get(pos.toLong());
        if (paused != null) paused.appendTo(root);
        return root;
    }

    @Override
    public void justarod$forgetResidents(long chunk) {
        justarod$paused.remove(chunk);
    }
}
