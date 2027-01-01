package org.cneko.justarod.mixin;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.cneko.justarod.JRAttributes;
import org.cneko.justarod.JRNbtBridge;
import org.cneko.justarod.ascaris.AscarisHost;
import org.cneko.justarod.ascaris.AscarisInfectionController;
import org.cneko.justarod.scale.CuteScaleController;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerMixin implements AscarisHost {
    @Unique private static final EntityDataAccessor<Integer> JUSTAROD_INFECTION =
            SynchedEntityData.defineId(Player.class, EntityDataSerializers.INT);
    @Unique private static final EntityDataAccessor<Boolean> JUSTAROD_HOSTED =
            SynchedEntityData.defineId(Player.class, EntityDataSerializers.BOOLEAN);
    @Unique private int justarod$infectionTicks;
    @Unique private CompoundTag justarod$hosted;

    @Inject(method = "defineSynchedData", at = @At("TAIL"))
    private void justarod$defineData(SynchedEntityData.Builder builder, CallbackInfo ci) {
        builder.define(JUSTAROD_INFECTION, 0);
        builder.define(JUSTAROD_HOSTED, false);
    }

    @Override
    public int getAscaris() {
        Player player = (Player) (Object) this;
        return player.level().isClientSide() ? player.getEntityData().get(JUSTAROD_INFECTION) : justarod$infectionTicks;
    }

    @Override
    public void setAscaris(int ticks) {
        int next = Math.max(0, ticks);
        // Sync stage changes immediately. The HUD needs only one time update per second.
        if (next % 20 == 0 || Math.abs(next - justarod$infectionTicks) > 1
                || AscarisInfectionController.stageOf(next) != AscarisInfectionController.stageOf(justarod$infectionTicks)) {
            ((Player) (Object) this).getEntityData().set(JUSTAROD_INFECTION, next);
        }
        justarod$infectionTicks = next;
    }

    @Override
    public CompoundTag getHostedAscarisNbt() {
        return justarod$hosted;
    }

    @Override
    public void setHostedAscarisNbt(CompoundTag tag) {
        justarod$hosted = tag == null || tag.isEmpty() ? null : tag;
        ((Player) (Object) this).getEntityData().set(JUSTAROD_HOSTED, justarod$hosted != null);
    }

    @Override
    public boolean hasHostedAscaris() {
        return ((Player) (Object) this).getEntityData().get(JUSTAROD_HOSTED);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("HEAD"))
    private void justarod$load(ValueInput input, CallbackInfo ci) {
        CompoundTag tag = JRNbtBridge.read(input);
        setAscaris(tag.getIntOr("Ascaris", 0));
        setHostedAscarisNbt(tag.getCompound("HostedAscaris").map(CompoundTag::copy).orElse(null));
    }

    @Inject(method = "addAdditionalSaveData", at = @At("HEAD"))
    private void justarod$save(ValueOutput output, CallbackInfo ci) {
        CompoundTag tag = new CompoundTag();
        if (justarod$infectionTicks > 0) tag.putInt("Ascaris", justarod$infectionTicks);
        if (justarod$hosted != null) tag.put("HostedAscaris", justarod$hosted.copy());
        JRNbtBridge.store(tag, output);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void justarod$tick(CallbackInfo ci) {
        Player player = (Player) (Object) this;
        AscarisInfectionController.tickPlayer(player);
        CuteScaleController.tickPlayer(player);
    }

    @Inject(method = "createAttributes", at = @At("RETURN"))
    private static void justarod$addScale(CallbackInfoReturnable<AttributeSupplier.Builder> cir) {
        cir.getReturnValue().add(JRAttributes.PLAYER_CUTE_SCALE);
    }
}
