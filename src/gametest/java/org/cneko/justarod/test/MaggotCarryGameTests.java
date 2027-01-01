package org.cneko.justarod.test;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.maggot.LiveMaggotBowlItem;
import org.cneko.justarod.maggot.MaggotEntity;
import org.cneko.justarod.maggot.MaggotSwarmJarItem;

@GameTestHolder("justarod")
@PrefixGameTestTemplate(false)
public class MaggotCarryGameTests {
    @GameTest(template = "test_empty", timeoutTicks = 60)
    public void bowlAndJarKeepFeedingTimersAndDigestion(GameTestHelper h) {
        var owner = MockPlayers.survivalPlayer(h, 4.5, 4.5);
        var level = h.getLevel();
        Vec3 pos = h.absoluteVec(new Vec3(5.5, 2, 4.5));
        var pet = JREntities.MAGGOT.create(level);
        h.assertTrue(pet != null, "Pet created");
        pet.configureAsArtificial();
        pet.tame(owner);
        pet.setPos(pos);
        h.assertTrue(level.addFreshEntity(pet), "Pet spawned");
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ROTTEN_FLESH));
        pet.mobInteract(owner, InteractionHand.MAIN_HAND);
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLOW_BERRIES));
        pet.mobInteract(owner, InteractionHand.MAIN_HAND);

        CompoundTag saved = new CompoundTag();
        pet.addAdditionalSaveData(saved);
        h.assertTrue(saved.getInt("MaggotFlavorTicks") == 1200 && saved.getInt("MaggotStomachTicks") == 200
                && saved.getInt("MaggotDigestionPoints") == 1, "Both meals recorded before capture");
        // 模拟即将消退的存档，避免等待整分钟，也能发现放出时直接重置时长的问题。
        saved.putInt("MaggotFlavorTicks", 6);
        saved.putInt("MaggotStomachTicks", 3);
        pet.readAdditionalSaveData(saved);
        ItemStack bowl = LiveMaggotBowlItem.captureFrom(pet);
        pet.discard();
        var fromBowl = LiveMaggotBowlItem.spawnFromBowl(level, bowl, pos.x, pos.y, pos.z, owner);
        h.assertTrue(fromBowl != null, "Pet released from bowl");
        ItemStack jar = new ItemStack(JRItems.MAGGOT_SWARM_JAR);
        MaggotSwarmJarItem.captureSingle(level, jar, fromBowl, owner);
        h.assertTrue(MaggotSwarmJarItem.releaseFromJar(level, jar, pos.x, pos.y, pos.z, owner, false) == 1,
                "Pet released from jar");
        var pets = level.getEntitiesOfClass(MaggotEntity.class, owner.getBoundingBox().inflate(3),
                m -> m.isAlive() && m.isOwnedBy(owner));
        h.assertTrue(pets.size() == 1, "One pet returned");
        var released = pets.get(0);
        CompoundTag restored = new CompoundTag();
        released.addAdditionalSaveData(restored);
        h.assertTrue(released.getFlavorType() == MaggotEntity.FLAVOR_GLOW
                && released.getStomachContent() == MaggotEntity.STOMACH_SWEET_PINK
                && restored.getInt("MaggotFlavorTicks") == 6 && restored.getInt("MaggotStomachTicks") == 3
                && restored.getInt("MaggotDigestionPoints") == 1, "Remaining timers and digestion survive both containers");
        h.runAfterDelay(10, () -> {
            h.assertTrue(released.getFlavorType() == MaggotEntity.FLAVOR_NONE
                    && released.getStomachContent() == MaggotEntity.STOMACH_EMPTY, "Both timers expire after release");
            owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ROTTEN_FLESH));
            released.mobInteract(owner, InteractionHand.MAIN_HAND);
            h.assertTrue(!released.getBackpack().isEmpty(), "Second rotten meal completes digestion after release");
            h.succeed();
        });
    }

    @GameTest(template = "test_empty")
    public void legacyCarryDataGetsFiniteTimers(GameTestHelper h) {
        CompoundTag legacy = new CompoundTag();
        legacy.putInt("Flavor", MaggotEntity.FLAVOR_CHORUS);
        legacy.putInt("Stomach", MaggotEntity.STOMACH_SWEET_PINK);
        Vec3 pos = h.absoluteVec(new Vec3(4.5, 2, 4.5));
        var pet = MaggotSwarmJarItem.spawnFromTag(h.getLevel(), legacy, pos.x, pos.y, pos.z, null);
        h.assertTrue(pet != null, "Legacy pet released");
        CompoundTag saved = new CompoundTag();
        pet.addAdditionalSaveData(saved);
        h.assertTrue(saved.getInt("MaggotFlavorTicks") == 400 && saved.getInt("MaggotStomachTicks") == 600
                && saved.getInt("MaggotDigestionPoints") == 0, "Legacy containers receive finite timers and no extra progress");
        h.succeed();
    }
}
