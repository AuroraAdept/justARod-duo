package org.cneko.justarod.config;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.cneko.justarod.Justarod;
import org.cneko.justarod.ascaris.AscarisEntity;
import org.cneko.justarod.body.BodyWorld;
import org.cneko.justarod.scale.CuteScaleController;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/** Vanilla saves a vehicle with a single player rider in player data, outside the chunk. */
@Mod.EventBusSubscriber(modid = Justarod.MODID)
public final class PausedVehicle {
    private static final String PAUSED = "justarod:paused_vehicles";
    private static final String LANDING = "justarod:paused_vehicle_landing";

    private PausedVehicle() {}

    @Nullable
    public static CompoundTag pause(ServerPlayer player, @Nullable CompoundTag loaded) {
        if (loaded == null || JRConfig.moduleSettings() == JRConfig.ALL_MODULES
                || !loaded.contains("RootVehicle", Tag.TAG_COMPOUND)) return loaded;
        CompoundTag vehicle = loaded.getCompound("RootVehicle");
        CompoundTag entity = vehicle.getCompound("Entity");
        if (!RoleModules.containsDisabled(entity)) return loaded;

        // Keep the entire riding tree, including Attach. The player may ride a
        // different mount on the next logout, or die while this module is off.
        CompoundTag data = player.getPersistentData();
        CompoundTag kept = data.getCompound(Player.PERSISTED_NBT_TAG);
        ListTag paused = kept.getList(PAUSED, Tag.TAG_COMPOUND);
        CompoundTag record = vehicle.copy();
        record.putString("Dimension", loaded.getString("Dimension"));
        record.put("Pos", loaded.getList("Pos", Tag.TAG_DOUBLE).copy());
        if (entity.hasUUID("UUID")) {
            UUID id = entity.getUUID("UUID");
            paused.removeIf(entry -> ((CompoundTag) entry).getCompound("Entity").hasUUID("UUID")
                    && id.equals(((CompoundTag) entry).getCompound("Entity").getUUID("UUID")));
        }
        paused.add(record);
        kept.put(PAUSED, paused);
        data.put(Player.PERSISTED_NBT_TAG, kept);
        // A rider's saved OnGround flag can describe the seat even in mid-air.
        player.fallDistance = 0;
        data.putBoolean(LANDING, true);
        CompoundTag result = loaded.copy();
        result.remove("RootVehicle");
        return result;
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        // At this point the level is correct and any other vanilla mount has been attached.
        if (event.getEntity() instanceof ServerPlayer player) restore(player);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        CompoundTag data = player.getPersistentData();
        if (data.getBoolean(LANDING) && (grounded(player) || player.isPassenger() || player.isInWaterOrBubble()
                || player.isInLava() || player.onClimbable() || player.getAbilities().flying || player.isFallFlying())) {
            data.remove(LANDING);
        }
        if (player.tickCount % (player.tickCount < 40 ? 5 : 40) == 0 && data.contains(Player.PERSISTED_NBT_TAG)) {
            restore(player);
        }
    }

    private static boolean grounded(ServerPlayer player) {
        return player.onGround() && !player.level().noCollision(player, player.getBoundingBox().move(0, -0.05, 0));
    }

    @SubscribeEvent
    public static void land(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.getPersistentData().getBoolean(LANDING)) {
            event.setDamageMultiplier(0);
            player.getPersistentData().remove(LANDING);
        }
    }

    public static void restore(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || player.isSleeping()
                || player.level().dimension().equals(BodyWorld.DIMENSION)) return;
        CompoundTag kept = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (!kept.contains(PAUSED, Tag.TAG_LIST)
                || !player.serverLevel().areEntitiesLoaded(player.chunkPosition().toLong())) return;
        ListTag paused = kept.getList(PAUSED, Tag.TAG_COMPOUND);
        for (int i = paused.size() - 1; i >= 0; i--) {
            CompoundTag record = paused.getCompound(i);
            CompoundTag source = record.getCompound("Entity");
            if (!RoleModules.containsDisabled(source) && place(player, record, source)) paused.remove(i);
        }
        if (paused.isEmpty()) kept.remove(PAUSED);
    }

    private static boolean place(ServerPlayer player, CompoundTag record, CompoundTag source) {
        ServerLevel level = player.serverLevel();
        Entity root = EntityType.loadEntityRecursive(source.copy(), level, Function.identity());
        if (root == null) return false;
        List<Entity> tree = root.getSelfAndPassengers().toList();
        // loadEntityRecursive can silently omit an unknown or rejected passenger.
        if (tree.size() != count(source)) return false;
        // If the world was saved before the player file during a previous
        // restore, the same companion may already be present after a restart.
        int present = 0;
        for (Entity entity : tree) {
            for (ServerLevel world : player.server.getAllLevels()) {
                Entity existing = world.getEntity(entity.getUUID());
                if (existing == null) continue;
                if (existing.getType() != entity.getType()) return false;
                present++;
                break;
            }
        }
        if (present != 0) return present == tree.size();
        Vec3 spot = findSpot(player, root, tree);
        if (spot == null) return false;
        Vec3 offset = spot.subtract(root.position());
        for (Entity entity : tree) {
            Vec3 at = entity.position().add(offset);
            entity.moveTo(at.x, at.y, at.z, entity.getYRot(), entity.getXRot());
            entity.setDeltaMovement(Vec3.ZERO);
            entity.fallDistance = 0;
        }
        // tryAddFreshEntityWithPassengers only checks UUIDs. Forge may still
        // cancel any individual join. Roll back without freeing natural home slots.
        for (int i = 0; i < tree.size(); i++) {
            if (!level.addWithUUID(tree.get(i))) {
                for (int j = i - 1; j >= 0; j--) tree.get(j).remove(Entity.RemovalReason.UNLOADED_WITH_PLAYER);
                return false;
            }
        }
        if (record.hasUUID("Attach")) {
            UUID attachment = record.getUUID("Attach");
            for (Entity entity : tree) {
                if (entity.getUUID().equals(attachment) && canRejoin(player, record, entity)) {
                    player.startRiding(entity, true);
                    break;
                }
            }
        }
        return true;
    }

    private static int count(CompoundTag entity) {
        int count = 1;
        for (Tag rider : entity.getList("Passengers", Tag.TAG_COMPOUND)) count += count((CompoundTag) rider);
        return count;
    }

    private static boolean canRejoin(ServerPlayer player, CompoundTag record, Entity seat) {
        if (player.isPassenger() || player.isFallFlying() || player.getAbilities().flying
                || player.getDeltaMovement().horizontalDistanceSqr() > 1.0e-5
                || Math.abs(player.getDeltaMovement().y) > 0.1 || seat.distanceToSqr(player) >= 4
                || !record.getString("Dimension").equals(player.level().dimension().location().toString())
                || (seat instanceof AscarisEntity && !CuteScaleController.isSmallEnoughForChest(player))) return false;
        ListTag origin = record.getList("Pos", Tag.TAG_DOUBLE);
        if (origin.size() != 3 || player.distanceToSqr(origin.getDouble(0), origin.getDouble(1), origin.getDouble(2)) >= 0.25)
            return false;
        // Seats are offset from the model's feet. If the room only fits the
        // companion, leave the player where they are and let them mount later.
        AABB room = player.getBoundingBox().move(seat.position().subtract(player.position()))
                .inflate(1.2, 0, 1.2).expandTowards(0, seat.getBbHeight(), 0);
        return player.level().getWorldBorder().isWithinBounds(room)
                && !player.level().getBlockCollisions(player, room).iterator().hasNext();
    }

    @Nullable
    private static Vec3 findSpot(ServerPlayer player, Entity root, List<Entity> tree) {
        ServerLevel level = player.serverLevel();
        search: for (BlockPos pos : BlockPos.withinManhattan(player.blockPosition(), 5, 3, 5)) {
            if (!level.isInWorldBounds(pos) || !level.areEntitiesLoaded(ChunkPos.asLong(pos))) continue;
            Vec3 spot = DismountHelper.findSafeDismountLocation(root.getType(), level, pos, true);
            if (spot == null) continue;
            Vec3 offset = spot.subtract(root.position());
            for (Entity entity : tree) {
                AABB box = entity.getBoundingBox().move(offset);
                if (box.intersects(player.getBoundingBox()) || !level.getWorldBorder().isWithinBounds(box)
                        || !level.noCollision(entity, box) || level.containsAnyLiquid(box)
                        || !level.getEntities(entity, box, Entity::isPickable).isEmpty()) continue search;
            }
            return spot;
        }
        return null;
    }
}
