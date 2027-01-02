package org.cneko.justarod.mixin;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.cneko.justarod.JRNbtBridge;
import org.cneko.justarod.ascaris.AscarisHost;
import org.cneko.justarod.ascaris.AscarisInfectionController;
import org.cneko.justarod.ascaris.PausedAscaris;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.scale.CuteScaleController;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerMixin implements AscarisHost, PausedAscaris.Holder {
    @Unique private static final EntityDataAccessor<Integer> JUSTAROD_INFECTION =
            SynchedEntityData.defineId(Player.class, EntityDataSerializers.INT);
    @Unique private static final EntityDataAccessor<Boolean> JUSTAROD_HOSTED =
            SynchedEntityData.defineId(Player.class, EntityDataSerializers.BOOLEAN);
    @Unique private float justarod$previousScale = 1;
    @Unique private int justarod$infectionTicks;
    @Unique private AscarisInfectionController.ExpulsionTask justarod$expulsion;
    @Unique private CompoundTag justarod$hosted;
    @Unique private PausedAscaris justarod$paused;

    @Inject(method = "defineSynchedData", at = @At("TAIL"))
    private void justarod$defineData(CallbackInfo ci) {
        SynchedEntityData builder = ((Player) (Object) this).getEntityData();
        builder.define(JUSTAROD_INFECTION, 0);
        builder.define(JUSTAROD_HOSTED, false);
    }

    @Override
    public int getAscaris() {
        if (!JRConfig.ascarisEnabled()) return 0;
        Player player = (Player) (Object) this;
        return player.level().isClientSide ? player.getEntityData().get(JUSTAROD_INFECTION) : justarod$infectionTicks;
    }

    @Override
    public void setAscaris(int ticks) {
        if (!JRConfig.ascarisEnabled()) return;
        int next = Math.max(0, ticks);
        // Sync stage changes immediately. The HUD needs only one time update per second.
        if (next % 20 == 0 || Math.abs(next - justarod$infectionTicks) > 1
                || AscarisInfectionController.stageOf(next) != AscarisInfectionController.stageOf(justarod$infectionTicks)) {
            ((Player) (Object) this).getEntityData().set(JUSTAROD_INFECTION, next);
        }
        justarod$infectionTicks = next;
        if (justarod$expulsion != null && AscarisInfectionController.stageOf(next) < justarod$expulsion.stage()) {
            justarod$expulsion = null;
        }
    }

    @Override
    public AscarisInfectionController.ExpulsionTask getAscarisExpulsion() {
        return JRConfig.ascarisEnabled() ? justarod$expulsion : null;
    }

    @Override
    public void setAscarisExpulsion(AscarisInfectionController.ExpulsionTask task) {
        if (!JRConfig.ascarisEnabled()) return;
        // A stage III dose may finish during stage IV, but the reverse indicates stale data.
        justarod$expulsion = task != null && AscarisInfectionController.stageOf(justarod$infectionTicks) >= task.stage()
                ? task : null;
    }

    @Override
    public CompoundTag getHostedAscarisNbt() {
        return JRConfig.ascarisEnabled() ? justarod$hosted : null;
    }

    @Override
    public void setHostedAscarisNbt(CompoundTag tag) {
        if (!JRConfig.ascarisEnabled()) return;
        justarod$hosted = tag == null || tag.isEmpty() ? null : tag;
        ((Player) (Object) this).getEntityData().set(JUSTAROD_HOSTED, justarod$hosted != null);
    }

    @Override
    public boolean hasHostedAscaris() {
        return JRConfig.ascarisEnabled() && ((Player) (Object) this).getEntityData().get(JUSTAROD_HOSTED);
    }

    @Override
    public PausedAscaris justarod$getPausedAscaris() {
        return justarod$paused;
    }

    @Override
    public void justarod$setPausedAscaris(PausedAscaris snapshot) {
        justarod$paused = snapshot;
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void justarod$load(CompoundTag input, CallbackInfo ci) {
        CompoundTag tag = JRNbtBridge.read(input);
        if (!JRConfig.ascarisEnabled()) {
            justarod$paused = PausedAscaris.capture((Player) (Object) this, tag);
            return;
        }
        justarod$paused = null;
        setAscaris(JRNbtBridge.getIntOr(tag, "Ascaris", 0));
        setAscarisExpulsion(AscarisInfectionController.ExpulsionTask.load(tag.getCompound("Expulsion")));
        setHostedAscarisNbt(tag.getCompound("HostedAscaris").copy());
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void justarod$save(CompoundTag output, CallbackInfo ci) {
        if (justarod$paused != null) {
            justarod$paused.save(output);
            return;
        }
        CompoundTag tag = new CompoundTag();
        if (justarod$infectionTicks > 0) tag.putInt("Ascaris", justarod$infectionTicks);
        if (justarod$expulsion != null) tag.put("Expulsion", justarod$expulsion.save());
        if (justarod$hosted != null) tag.put("HostedAscaris", justarod$hosted.copy());
        JRNbtBridge.store(tag, output);
    }

    // getDimensions is also queried directly for pose clearance, e.g. crawling through a low passage.
    @Inject(method = "getDimensions", at = @At("RETURN"), cancellable = true)
    private void justarod$dimensions(Pose pose, CallbackInfoReturnable<EntityDimensions> info) {
        float scale = CuteScaleController.physicalScale((Player) (Object) this);
        if (scale != 1) info.setReturnValue(info.getReturnValue().scale(scale));
    }

    @Inject(method = "getStandingEyeHeight", at = @At("RETURN"), cancellable = true)
    private void justarod$eyes(Pose pose, EntityDimensions dimensions, CallbackInfoReturnable<Float> info) {
        float scale = CuteScaleController.physicalScale((Player) (Object) this);
        if (scale != 1) info.setReturnValue(info.getReturnValueF() * scale);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void justarod$tick(CallbackInfo ci) {
        Player player = (Player) (Object) this;
        AscarisInfectionController.tickPlayer(player);
        if (!player.level().isClientSide) CuteScaleController.tickPlayer(player);
        float scale = CuteScaleController.physicalScale(player);
        if (scale != justarod$previousScale) {
            justarod$previousScale = scale;
            player.refreshDimensions();
        }
    }
}
