package org.cneko.justarod.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.cneko.justarod.body.BodyWorld;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.mixin.ContainerLootAccessor;
import org.cneko.justarod.roach.ChestRoachController;
import org.cneko.justarod.roach.CockroachEntity;
import org.cneko.justarod.roach.RoachHomes;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

@GameTestHolder("justarod")
@PrefixGameTestTemplate(false)
public final class RoachHomeGameTests {
    /** Use the real scanner with rolls forced to succeed, including its other-half and cap checks. */
    private static final class House {
        final GameTestHelper h;
        final ServerLevel level;
        final ServerPlayer player;
        final List<CockroachEntity> residents = new ArrayList<>();

        House(GameTestHelper h) {
            this.h = h;
            level = h.getLevel();
            player = MockPlayers.survivalPlayer(h, 4.5, 4.5);
            for (BlockPos p : BlockPos.betweenClosed(1, 2, 1, 7, 5, 7)) {
                boolean wall = p.getY() == 5 || p.getX() == 1 || p.getX() == 7 || p.getZ() == 1 || p.getZ() == 7;
                level.setBlockAndUpdate(h.absolutePos(p), (wall ? Blocks.STONE : Blocks.AIR).defaultBlockState());
            }
        }

        BlockPos chest(int x, int z, boolean pair) {
            BlockPos pos = h.absolutePos(new BlockPos(x, 2, z));
            var state = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH);
            level.setBlockAndUpdate(pos, state.setValue(ChestBlock.TYPE, pair ? ChestType.LEFT : ChestType.SINGLE));
            if (pair) level.setBlockAndUpdate(pos.west(), state.setValue(ChestBlock.TYPE, ChestType.RIGHT));
            return pos;
        }

        List<CockroachEntity> spawn(BlockPos pos, int expected) {
            h.assertTrue(level.getMaxLocalRawBrightness(pos.above()) <= 7, "Test room is too bright");
            boolean result = ChestRoachController.tryNaturalSpawnNear(level, player, true, 3);
            var found = ChestRoachController.findRoachesInChest(level, pos);
            residents.addAll(found);
            h.assertTrue(result == (expected > 0) && found.size() == expected,
                    "Expected " + expected + " new residents at " + pos + ", got " + found.size() + " (scan " + result + ")");
            return found;
        }

        void check(Consumer<House> scenario) {
            h.runAfterDelay(8, () -> {
                var settings = JRConfig.CONFIG_BUILDER.getConfig();
                boolean natural = JRConfig.allowWildRoaches(), limit = JRConfig.oneRoachPairPerHome();
                int radius = JRConfig.roachHomeRadius();
                try {
                    h.assertTrue(natural && limit && radius == 64, "Default homes should allow one pair within 64 blocks");
                    scenario.accept(this);
                } finally {
                    settings.set("roach.natural_spawn", natural);
                    settings.set("roach.one_pair_per_home", limit);
                    settings.set("roach.home_radius", radius);
                    residents.forEach(Entity::discard);
                    // A failed transfer assertion must not leave a slot behind in the next test run.
                    residents.forEach(r -> RoachHomes.get(level).release(r.getUUID()));
                }
                h.succeed();
            });
        }
    }

    @GameTest(template = "test_empty")
    public void homeSuppliesOnlyMissingSisterAndSurvivesTaming(GameTestHelper h) {
        new House(h).check(room -> {
            var first = room.spawn(room.chest(2, 2, false), 1).get(0);
            first.exitChest();
            first.tame(room.player);
            first.setPos(first.getX(), first.getY() + 70, first.getZ());
            var second = room.spawn(room.chest(6, 2, true), 1).get(0);
            h.assertTrue(second.isCookie() != first.isCookie(), "A second chest should supply only the missing variant");
            BlockPos spare = room.chest(3, 6, true);
            room.spawn(spare, 0);
            var neighbor = MockPlayers.survivalPlayer(h, 4.5, 3.5);
            h.assertTrue(!ChestRoachController.tryNaturalSpawnNear(room.level, neighbor, true, 3),
                    "Two players in one house must share the same pair");
            // No new leave event is fired for a discard after the entity has stopped tracking.
            first.setPos(1_000_000.5, 80, 1_000_000.5);
            first.discard();
            var replacement = room.spawn(spare, 1).get(0);
            h.assertTrue(replacement.getVariant() == first.getVariant(), "Only the removed sister may return");
            BlockPos manual = room.chest(6, 6, false);
            var guest = ChestRoachController.hideInChest(room.level, manual, first.getVariant(), true, room.player);
            h.assertTrue(guest != null, "Manual summons are independent from natural slots");
            room.residents.add(guest);
        });
    }

    @GameTest(template = "test_empty")
    public void connectedHalfCountsAndHomeDoesNotDrift(GameTestHelper h) {
        new House(h).check(room -> {
            var settings = JRConfig.CONFIG_BUILDER.getConfig();
            settings.set("roach.home_radius", 0);
            h.assertTrue(JRConfig.roachHomeRadius() == 1, "Minimum radius");
            settings.set("roach.home_radius", 999);
            h.assertTrue(JRConfig.roachHomeRadius() == 256, "Maximum radius");
            settings.set("roach.home_radius", 2);
            var first = room.spawn(room.chest(2, 3, false), 1).get(0);
            // One half is exactly two blocks away and the other three blocks away.
            var sister = room.spawn(room.chest(5, 3, true), 1).get(0);
            h.assertTrue(sister.isRibbon() != first.isRibbon(), "Check both halves at the radius boundary");
            first.discard();
            var far = room.spawn(room.chest(5, 5, true), 2);
            h.assertTrue(far.get(0).getVariant() != far.get(1).getVariant(), "A separate home gets an independent pair");
        });
    }

    @GameTest(template = "test_empty")
    public void disabledAndUncappedSpawnSettingsDoNotDeleteResidents(GameTestHelper h) {
        new House(h).check(room -> {
            var settings = JRConfig.CONFIG_BUILDER.getConfig();
            BlockPos chest = room.chest(3, 2, true);
            settings.set("roach.natural_spawn", false);
            room.spawn(chest, 0);
            settings.set("roach.natural_spawn", true);
            var pair = room.spawn(chest, 2);
            BlockPos next = room.chest(6, 6, true);
            room.spawn(next, 0);
            settings.set("roach.one_pair_per_home", false);
            var extra = room.spawn(next, 2);
            pair.forEach(Entity::discard);
            settings.set("roach.one_pair_per_home", true);
            room.spawn(room.chest(6, 2, true), 0);
            h.assertTrue(extra.stream().allMatch(Entity::isAlive), "Changing limits must not delete existing sisters");
        });
    }

    @GameTest(template = "test_empty")
    public void roachCommandsKeepBothChestSpacesSafe(GameTestHelper h) throws Exception {
        var player = MockPlayers.survivalPlayer(h, 4.5, 3.5);
        player.setYRot(0);
        player.setXRot(0);
        var level = h.getLevel();
        var dispatcher = level.getServer().getCommands().getDispatcher();
        var node = dispatcher.getRoot().getChild("roach");
        var source = player.createCommandSourceStack().withSuppressedOutput();
        h.assertTrue(node != null && node.getChildren().size() == 18, "All upstream scene commands must register");
        h.assertTrue(!node.canUse(source.withPermission(0)) && node.canUse(source.withPermission(2)),
                "Multiplayer debug commands must not bypass survival limits");
        var first = player.blockPosition().south(2);
        var other = first.west();
        level.setBlockAndUpdate(other, Blocks.GOLD_BLOCK.defaultBlockState());
        var operator = source.withPermission(2);
        h.assertTrue(dispatcher.execute("roach chest both", operator) == 0 && level.isEmptyBlock(first)
                && level.getBlockState(other).is(Blocks.GOLD_BLOCK), "Blocked second space must prevent both placements");
        level.setBlockAndUpdate(other, Blocks.AIR.defaultBlockState());
        h.assertTrue(dispatcher.execute("roach chest both", operator) == 2, "Auto place the pair on open ground");
        var pair = ChestRoachController.findRoachesInChest(level, first);
        h.assertTrue(pair.size() == 2 && pair.get(0).isCookie() != pair.get(1).isCookie()
                && ChestRoachController.findRoachesInChest(level, other).size() == 2, "Both chest halves should work");
        pair.forEach(Entity::discard);
        h.succeed();
    }

    public static final class TravelProbe {
        CockroachEntity arrival;
        boolean reject;

        @SubscribeEvent
        public void join(EntityJoinLevelEvent event) {
            if (event.getLevel().dimension().equals(BodyWorld.DIMENSION)
                    && event.getEntity() instanceof CockroachEntity roach) {
                arrival = roach;
                if (reject) event.setCanceled(true);
            }
        }
    }

    @GameTest(template = "test_empty", batch = "home_dimension")
    public void travelKeepsSlotsUnlessDestinationRejectsTheResident(GameTestHelper h) {
        new House(h).check(room -> {
            var other = room.level.getServer().getLevel(BodyWorld.DIMENSION);
            h.assertTrue(other != null, "Expected an independent test dimension");
            var original = room.spawn(room.chest(3, 2, true), 2);
            var first = original.get(0);
            var second = original.get(1);
            var probe = new TravelProbe();
            MinecraftForge.EVENT_BUS.register(probe);
            try {
                first.exitChest();
                first.tame(room.player);
                first.teleportTo(other, first.getX(), 77.0, first.getZ(), java.util.Set.of(), 0, 0);
                var moved = probe.arrival;
                if (moved != null) room.residents.add(moved);
                // getOwner() only resolves a loaded player in the same dimension.
                h.assertTrue(moved != null && moved.getUUID().equals(first.getUUID())
                                && room.player.getUUID().equals(moved.getOwnerUUID()),
                        "Same companion and owner UUID should arrive in the other dimension");
                var spare = room.chest(6, 6, false);
                room.spawn(spare, 0);
                moved.discard();
                h.assertTrue(room.spawn(spare, 1).get(0).getVariant() == first.getVariant(),
                        "Removal in another dimension must free the original home's slot");
                probe.reject = true;
                second.exitChest();
                second.teleportTo(other, second.getX(), 77.0, second.getZ(), java.util.Set.of(), 0, 0);
                h.assertTrue(second.isRemoved() && probe.arrival.getUUID().equals(second.getUUID()), "Blocked transfer exercised");
                h.assertTrue(room.spawn(room.chest(6, 2, false), 1).get(0).getVariant() == second.getVariant(),
                        "The source was removed and the destination refused the new resident");
            } finally {
                MinecraftForge.EVENT_BUS.unregister(probe);
            }
        });
    }

    public static final class CancelRibbon {
        @SubscribeEvent
        public void onJoin(EntityJoinLevelEvent event) {
            if (event.getEntity() instanceof CockroachEntity roach && roach.isRibbon()) event.setCanceled(true);
        }
    }

    @GameTest(template = "test_empty")
    public void canceledJoinAndUnloadedChunkKeepCorrectSlots(GameTestHelper h) {
        new House(h).check(room -> {
            var listener = new CancelRibbon();
            MinecraftForge.EVENT_BUS.register(listener);
            CockroachEntity first;
            try {
                first = room.spawn(room.chest(3, 2, true), 1).get(0);
            } finally {
                MinecraftForge.EVENT_BUS.unregister(listener);
            }
            h.assertTrue(first.isCookie(), "Only Cookie should join");
            CompoundTag saved = first.saveWithoutId(new CompoundTag());
            first.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            var missing = room.spawn(room.chest(6, 2, true), 1).get(0);
            h.assertTrue(missing.isRibbon(), "A canceled join must not reserve a slot, an unloaded Cookie must");
            var back = JREntities.COCKROACH.create(room.level);
            back.load(saved);
            h.assertTrue(room.level.addFreshEntity(back), "Cookie should load with her old UUID");
            room.residents.add(back);
            BlockPos spare = room.chest(3, 6, false);
            room.spawn(spare, 0);
            back.remove(Entity.RemovalReason.KILLED);
            h.assertTrue(room.spawn(spare, 1).get(0).isCookie(), "A death must free exactly that sister's slot");
        });
    }

    @GameTest(template = "test_empty")
    public void naturalScanNeverUnpacksStructureLoot(GameTestHelper h) {
        new House(h).check(room -> {
            BlockPos chest = room.chest(4, 3, true);
            var hidden = (ChestBlockEntity) room.level.getBlockEntity(chest.west());
            hidden.setLootTable(BuiltInLootTables.SIMPLE_DUNGEON, 173L);
            room.spawn(chest, 0);
            h.assertTrue(BuiltInLootTables.SIMPLE_DUNGEON.equals(((ContainerLootAccessor) hidden).justarod$getLootTable()),
                    "Bait checks may not generate unopened structure loot");
            hidden.unpackLootTable(room.player);
            room.spawn(chest, 2);
        });
    }
}
