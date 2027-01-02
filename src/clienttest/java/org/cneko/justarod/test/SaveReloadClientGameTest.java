package org.cneko.justarod.test;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.ascaris.AscarisEntity;
import org.cneko.justarod.ascaris.AscarisHost;
import org.cneko.justarod.ascaris.AscarisInfectionController;
import org.cneko.justarod.body.BodyRegionData;
import org.cneko.justarod.effect.JREffects;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.maggot.LiveMaggotBowlItem;
import org.cneko.justarod.maggot.MaggotAccidents;
import org.cneko.justarod.maggot.MaggotEntity;
import org.cneko.justarod.scale.CuteScaleController;

import java.util.Objects;
import java.util.UUID;

/** Disk round trip covering both companion entities, their inventories, region IDs and player effects. */
final class SaveReloadClientGameTest {
    private record Snapshot(UUID host, float hostScale, long region, UUID pet, int protection, Vec3 feet, float health) {}

    private static void check(boolean result, String message) {
        if (!result) throw new AssertionError(message);
    }

    ClientGameTestContext runTest(ClientGameTestContext first, String name) {
        Snapshot saved = first.computeOnServer(server -> {
            var player = server.getPlayerList().getPlayers().get(0);
            var level = server.overworld();
            var area = player.getBoundingBox().inflate(16);
            var host = level.getEntitiesOfClass(AscarisEntity.class, area).stream()
                    .filter(a -> a.isOwnedBy(player)).findFirst().orElseThrow();
            var data = BodyRegionData.get(server);
            long region = Objects.requireNonNull(data.currentRegion(host.getBodyRegionOwnerUuid()));
            check(data.isInitialized(region), "The visited region was not generated");
            var pair = level.getEntitiesOfClass(MaggotEntity.class, area);
            var pet = pair.stream().filter(m -> !m.isWild()).findFirst().orElseThrow();
            pet.tame(player);
            pet.setVisualScale(0.68f);
            pet.getBackpack().setItem(3, new ItemStack(Items.DIAMOND, 7));
            var bowlPet = pair.stream().filter(MaggotEntity::isWild).findFirst().orElseThrow();
            bowlPet.tame(player);
            bowlPet.setCustomName(Component.literal("Duo Test"));
            bowlPet.setSoot(MaggotAccidents.CHARCOAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, LiveMaggotBowlItem.captureFrom(bowlPet));
            bowlPet.discard();
            // Leave the last survival candy in effect and verify its real player save, without a command.
            ModuleClientGameTests.checkSize(player, 0.5f);
            AscarisInfectionController.administerDewormer(player, AscarisInfectionController.DRUG_ALBENDAZOLE, player);
            int ticks = Objects.requireNonNull(player.getEffect(JREffects.ASCARIS_PROTECTION_EFFECT)).getDuration();
            check(ticks == 144000, "Expected two hours of protection before shutdown");
            check(level.getBlockState(player.blockPosition().above()).is(Blocks.STONE), "Missing ceiling before save");
            return new Snapshot(host.getUUID(), host.getVisualScale(), region, pet.getUUID(), ticks,
                    player.position(), player.getHealth());
        });
        first.waitTicks(10);
        var next = first.reopen(name);
        next.waitTicks(20);
        next.runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().get(0);
            var level = server.overworld();
            ModuleClientGameTests.checkSize(player, 0.5f);
            check(player.position().distanceToSqr(saved.feet) < 0.01 && player.getHealth() >= saved.health
                    && !player.isInWall(), "Small player was hurt or displaced during login: " + saved.feet + " -> " + player.position()
                    + ", health " + saved.health + " -> " + player.getHealth() + ", in wall " + player.isInWall());
            var host = (AscarisEntity) Objects.requireNonNull(level.getEntity(saved.host));
            check(host.isSizeLocked() && Math.abs(host.getVisualScale() - saved.hostScale) < 0.001f,
                    "Companion size or growth lock did not survive on disk");
            var data = BodyRegionData.get(server);
            check(host.isOwnedBy(player) && Long.valueOf(saved.region).equals(data.currentRegion(host.getBodyRegionOwnerUuid()))
                    && data.isInitialized(saved.region), "Host owner or body region changed after world reload");
            var pet = (MaggotEntity) Objects.requireNonNull(level.getEntity(saved.pet));
            check(pet.isOwnedBy(player) && Math.abs(pet.getVisualScale() - 0.68f) < 0.01f,
                    "Lost maggot owner or visual scale on disk");
            check(pet.countBackpackItem(Items.DIAMOND) == 7, "Maggot backpack changed after save/reload");
            var bowl = player.getMainHandItem();
            check(bowl.is(JRItems.LIVE_MAGGOT_BOWL), "No live bowl after save/reload");
            var released = LiveMaggotBowlItem.spawnFromBowl(level, bowl, 3.5, 80, 1, null);
            check(released != null && released.isOwnedBy(player) && released.isWild()
                    && released.getSoot() == MaggotAccidents.CHARCOAL
                    && "Duo Test".equals(released.getName().getString()), "Bowl NBT did not survive save/reload");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOWL));
            int ticks = Objects.requireNonNull(player.getEffect(JREffects.ASCARIS_PROTECTION_EFFECT)).getDuration();
            check(ticks < saved.protection && ticks > saved.protection - 1200, "Wrong remaining protection after reload");
        });
        next.waitFor(mc -> mc.player != null && mc.player.hasEffect(JREffects.ASCARIS_PROTECTION_EFFECT)
                && Math.abs(CuteScaleController.physicalScale(mc.player) - 0.5f) < 0.01f);
        next.runOnClient(mc -> {
            ModuleClientGameTests.checkSize(mc.player, 0.5f);
            check(!mc.level.getEntitiesOfClass(AscarisEntity.class, mc.player.getBoundingBox().inflate(16),
                    pet -> pet.getUUID().equals(saved.host) && pet.isSizeLocked()
                            && Math.abs(pet.getVisualScale() - saved.hostScale) < 0.001f).isEmpty(),
                    "Companion size or growth lock was not synchronized after reload");
            check(mc.player.position().distanceToSqr(saved.feet) < 0.01 && mc.player.getHealth() >= saved.health
                    && !mc.player.isInWall() && mc.level.getBlockState(mc.player.blockPosition().above()).is(Blocks.STONE),
                    "Client moved or injured the reloaded player under a one-block ceiling");
        });
        next.runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().get(0);
            server.overworld().removeBlock(player.blockPosition().above(), false);
        });
        return pendingExpulsion(next, name, saved.host);
    }

    private ClientGameTestContext pendingExpulsion(ClientGameTestContext ctx, String name, UUID companion) {
        ctx.runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().get(0);
            player.setGameMode(GameType.SURVIVAL);
            player.removeEffect(JREffects.ASCARIS_PROTECTION_EFFECT);
            var host = (AscarisHost) player;
            // Cross the threshold on the very next tick. The dose must still use stage III after reloading.
            host.setAscaris(AscarisInfectionController.STAGE_4_TICKS - 1);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(JRItems.PAGODA_CANDY, 2));
            JRItems.PAGODA_CANDY.use(player.level(), player, InteractionHand.MAIN_HAND);
            check(player.getMainHandItem().getCount() == 1 && AscarisInfectionController.isExpelling(player),
                    "Expected the first dose to start an expulsion");
        });
        ctx.waitTicks(12);
        int remaining = ctx.computeOnServer(server -> {
            var player = server.getPlayerList().getPlayers().get(0);
            var host = (AscarisHost) player;
            var task = Objects.requireNonNull(host.getAscarisExpulsion());
            check(host.getAscaris() >= AscarisInfectionController.STAGE_4_TICKS && task.stage() == 3,
                    "The dose should preserve the stage at the time of treatment");
            return task.ticksLeft();
        });
        var resumed = ctx.reopen(name);
        resumed.runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().get(0);
            var task = Objects.requireNonNull(((AscarisHost) player).getAscarisExpulsion());
            check(task.ticksLeft() > 0 && task.ticksLeft() <= remaining && task.stage() == 3
                    && task.drugType() == AscarisInfectionController.DRUG_PAGODA, "Wrong pending dose after reload");
            check(player.getMainHandItem().is(JRItems.PAGODA_CANDY) && player.getMainHandItem().getCount() == 1,
                    "Pending dose was consumed twice");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(JRItems.ALBENDAZOLE));
            JRItems.ALBENDAZOLE.use(player.level(), player, InteractionHand.MAIN_HAND);
            check(player.getMainHandItem().getCount() == 1, "Another dose was allowed during expulsion");
        });
        resumed.waitTicks(75);
        resumed.runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().get(0);
            var host = (AscarisHost) player;
            check(host.getAscaris() == 0 && host.getAscarisExpulsion() == null, "Dose failed to finish after reload");
            int ticks = Objects.requireNonNull(player.getEffect(JREffects.ASCARIS_PROTECTION_EFFECT)).getDuration();
            check(ticks > 70800 && ticks < 72000, "Expected only one hour of protection from candy");
            var expelled = server.overworld().getEntitiesOfClass(AscarisEntity.class,
                    player.getBoundingBox().inflate(16), a -> !a.getUUID().equals(companion));
            check(expelled.size() == 1 && Math.abs(expelled.get(0).getVisualScale() - 0.88f) < 0.01f
                    && expelled.get(0).getExpelledStage() == AscarisEntity.EXPELLED_PAGODA_WEAK,
                    "Expected exactly one weak stage III Ascaris after reload");
        });
        return resumed;
    }
}
