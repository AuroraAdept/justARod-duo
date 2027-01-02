package org.cneko.justarod;

import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.PlayerWakeUpEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.cneko.justarod.ascaris.AscarisEntity;
import org.cneko.justarod.ascaris.AscarisInfectionController;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.body.AscarisNeuralLinkController;
import org.cneko.justarod.body.BodyChunkPreparation;
import org.cneko.justarod.body.BodyWorld;
import org.cneko.justarod.command.AscarisCommand;
import org.cneko.justarod.command.MaggotCommand;
import org.cneko.justarod.command.RoachCommand;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.config.RoleModules;
import org.cneko.justarod.maggot.MaggotCookingController;
import org.cneko.justarod.maggot.MaggotEcologyController;
import org.cneko.justarod.packet.JRPackets;
import org.cneko.justarod.packet.ModuleSettingsPayload;
import org.cneko.justarod.roach.ChestRoachController;
import org.cneko.justarod.roach.CockroachEntity;
import org.cneko.justarod.roach.RoachFamilyController;
import org.cneko.justarod.roach.RoachHomes;
import org.cneko.justarod.scale.CuteScaleController;

import java.util.List;

@Mod.EventBusSubscriber(modid = Justarod.MODID)
public final class ForgeEvents {
    private ForgeEvents() {}

    @SubscribeEvent
    public static void registerCommands(RegisterCommandsEvent event) {
        if (JRConfig.ascarisEnabled()) AscarisCommand.register(event.getDispatcher());
        if (JRConfig.maggotEnabled()) MaggotCommand.register(event.getDispatcher());
        if (JRConfig.roachEnabled()) RoachCommand.register(event.getDispatcher());
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var server = event.getServer();
        // A player saved inside a now-disabled body still needs a safe return trip.
        BodyChunkPreparation.tick(server);
        AscarisNeuralLinkController.tick(server);
        BodyWorld.tick(server);
        if (JRConfig.ascarisEnabled()) AscarisInfectionController.tickExpulsions(server);
        if (JRConfig.maggotEnabled()) MaggotEcologyController.onServerTick(server);
        if (JRConfig.roachEnabled()) {
            ChestRoachController.onServerTick(server);
            RoachFamilyController.onServerTick(server);
        }
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) {
        BodyWorld.stop(event.getServer());
        ChestRoachController.stop();
        RoachFamilyController.stop();
    }

    @SubscribeEvent
    public static void changeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            BodyChunkPreparation.cancelWorldChange(player.server, player);
            syncPlayerSize(player);
            // ServerPlayer.teleportTo replaces the local player without resending active effects in 1.20.1.
            if (BodyWorld.DIMENSION.equals(event.getFrom()) || BodyWorld.DIMENSION.equals(event.getTo())) {
                for (var effect : player.getActiveEffects()) {
                    player.connection.send(new ClientboundUpdateMobEffectPacket(player.getId(), effect));
                }
            }
        }
    }

    @SubscribeEvent
    public static void jump(LivingEvent.LivingJumpEvent event) {
        if (event.getEntity() instanceof Player player) {
            float scale = CuteScaleController.physicalScale(player);
            if (scale != 1) player.setDeltaMovement(player.getDeltaMovement().multiply(1, Math.pow(scale, 0.30), 1));
        }
    }

    @SubscribeEvent
    public static void fall(LivingFallEvent event) {
        if (event.getEntity() instanceof Player player) {
            float s = CuteScaleController.physicalScale(player);
            if (s == 1) return;
            float margin = s < 1 ? (1 - s) * 1.6f : (s - 1) * 1.4f;
            event.setDistance(Math.max(0, event.getDistance() - margin));
            event.setDamageMultiplier(event.getDamageMultiplier() *
                    net.minecraft.util.Mth.clamp((float) Math.pow(s, 0.85), 0.22f, 1.6f));
        }
    }

    @SubscribeEvent
    public static void syncSettings(OnDatapackSyncEvent event) {
        // Rebuild creative contents before the client sees tags and recipes, including on /reload.
        for (ServerPlayer player : event.getPlayers()) {
            // During login vanilla normally sends dirty attributes after the first chunks.
            // A small player under a one-block roof would otherwise be pushed sideways by
            // the full-size client hitbox before the first attribute update arrives.
            if (event.getPlayer() == player) syncPlayerSize(player);
            JRPackets.send(player, new ModuleSettingsPayload(JRConfig.moduleSettings(), JRConfig.cookwareSettings()));
        }
    }

    private static void syncPlayerSize(ServerPlayer player) {
        var scale = player.getAttribute(JRAttributes.SCALE);
        var target = player.getAttribute(JRAttributes.PLAYER_CUTE_SCALE);
        if (player.connection != null && scale != null && target != null
                && (scale.getValue() != 1.0 || target.getValue() != 1.0)) {
            player.connection.send(new ClientboundUpdateAttributesPacket(player.getId(), List.of(scale, target)));
        }
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) syncPlayerSize(player);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            BodyWorld.onPlayerDisconnect(player);
            CuteScaleController.onPlayerRemoved(player.getUUID());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void death(LivingDeathEvent event) {
        if (JRConfig.maggotEnabled() && event.getEntity() instanceof ServerPlayer player) MaggotEcologyController.vigil(player);
    }

    // Dormant residents never reach the level. Also guard fresh entities from vanilla
    // summon, dispensers, scripted spawns and other mods without removing registrations.
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void newEntity(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide && RoleModules.disabled(event.getEntity().getType())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void restoreHost(EntityJoinLevelEvent event) {
        if (JRConfig.ascarisEnabled() && event.getEntity() instanceof AscarisEntity ascaris
                && event.getLevel() instanceof ServerLevel) BodyWorld.restoreHostStats(ascaris);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void rejectedJoin(EntityJoinLevelEvent event) {
        if (JRConfig.roachEnabled() && event.isCanceled() && !event.loadedFromDisk() && event.getEntity() instanceof CockroachEntity roach
                && event.getLevel() instanceof ServerLevel level) {
            RoachHomes.get(level).transferEvent(roach.getUUID(), level.getServer().getTickCount(), true);
        }
    }

    @SubscribeEvent
    public static void leave(EntityLeaveLevelEvent event) {
        if (JRConfig.roachEnabled() && event.getEntity() instanceof CockroachEntity roach && event.getLevel() instanceof ServerLevel level) {
            var reason = roach.getRemovalReason();
            if (reason != null && reason.shouldDestroy()) {
                RoachHomes.get(level).release(roach.getUUID());
            } else if (reason == Entity.RemovalReason.CHANGED_DIMENSION) {
                RoachHomes.get(level).transferEvent(roach.getUUID(), level.getServer().getTickCount(), false);
            }
        }
    }

    @SubscribeEvent
    public static void wake(PlayerWakeUpEvent event) {
        if (JRConfig.roachEnabled() && event.getEntity() instanceof ServerPlayer player && player.isSleeping()) {
            RoachFamilyController.handlePlayerStopSleeping(player, player.getSleepingPos().orElse(null));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (JRConfig.roachEnabled() && event.getHand() == InteractionHand.MAIN_HAND && event.getEntity() instanceof ServerPlayer player
                && !player.isSpectator() && event.getTarget() instanceof LivingEntity living) {
            RoachFamilyController.handleJealousyOnOtherEntity(player, living);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void damage(LivingDamageEvent event) {
        if (JRConfig.roachEnabled() && event.getAmount() > 0 && event.getEntity() instanceof ServerPlayer player
                && event.getSource().getEntity() instanceof LivingEntity attacker) {
            RoachFamilyController.handleOwnerDamaged(player, attacker);
        }
    }

    // A paused pot may contain a pet. Do not destroy its inventory while hatching
    // and rescue interactions are unavailable, even if the player changes tools.
    private static boolean pausedContainer(BlockState state) {
        return state.is(JRBlocks.MAGGOT_INCUBATOR) || state.is(JRBlocks.MAGGOT_COOKING_POT);
    }

    @SubscribeEvent
    public static void breakBlock(BlockEvent.BreakEvent event) {
        if (!JRConfig.maggotEnabled() && pausedContainer(event.getState())) {
            event.setCanceled(true);
            event.getPlayer().displayClientMessage(Component.translatable("message.justarod.container_paused"), true);
        }
    }

    @SubscribeEvent
    public static void protectContainers(ExplosionEvent.Detonate event) {
        if (!JRConfig.maggotEnabled()) {
            event.getAffectedBlocks().removeIf(pos -> pausedContainer(event.getLevel().getBlockState(pos)));
        }
    }

    @SubscribeEvent
    public static void useBlock(PlayerInteractEvent.RightClickBlock event) {
        if (RoleModules.disabled(event.getItemStack())) {
            event.setUseItem(Event.Result.DENY);
            return;
        }
        InteractionResult result = JRConfig.roachEnabled() ? ChestRoachController.onUseBlock(
                event.getEntity(), event.getLevel(), event.getHand(), event.getHitVec()) : InteractionResult.PASS;
        if (JRConfig.maggotEnabled() && result == InteractionResult.PASS) {
            result = MaggotCookingController.onUseBlock(
                    event.getEntity(), event.getLevel(), event.getHand(), event.getHitVec());
        }
        if (result != InteractionResult.PASS) {
            event.setCancellationResult(result);
            event.setCanceled(true);
        }
    }
}
