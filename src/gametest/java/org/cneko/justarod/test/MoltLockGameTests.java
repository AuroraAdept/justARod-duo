package org.cneko.justarod.test;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.cneko.justarod.ascaris.AscarisEntity;
import org.cneko.justarod.ascaris.AscarisHost;
import org.cneko.justarod.ascaris.AscarisHostController;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.scale.CuteScaleController;

@GameTestHolder("justarod")
@PrefixGameTestTemplate(false)
public class MoltLockGameTests {
    private static AscarisEntity spawn(GameTestHelper h) {
        var pet = JREntities.ASCARIS.create(h.getLevel());
        h.assertTrue(pet != null, "Ascaris created");
        pet.setPos(h.absoluteVec(new Vec3(4.5, 2, 4.5)));
        h.assertTrue(h.getLevel().addFreshEntity(pet), "Ascaris placed");
        return pet;
    }

    private static void feed(GameTestHelper h, ServerPlayer player, AscarisEntity pet, Item candy, int used) {
        ItemStack stack = new ItemStack(candy, 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        h.assertTrue(player.interactOn(pet, InteractionHand.MAIN_HAND).consumesAction(),
                "Feeding must never fall back to player eating");
        h.assertTrue(!player.isUsingItem() && stack.getCount() == 2 - used, "Unexpected candy count for " + candy);
    }

    @GameTest(template = "test_empty")
    public void lockedMoltKeepsSizeAcrossWorldAndHostSaves(GameTestHelper h) {
        ServerPlayer owner = MockPlayers.survivalPlayer(h, 2.5, 4.5);
        AscarisEntity pet = spawn(h);
        pet.tame(owner);
        pet.setVisualScale(0.88f);
        pet.setMoltProgress(99);
        feed(h, owner, pet, JRItems.SIZE_LOCK_CANDY, 1);
        feed(h, owner, pet, JRItems.SIZE_LOCK_CANDY, 0);
        feed(h, owner, pet, JRItems.GROW_CANDY, 1);
        h.assertTrue(pet.isSizeLocked() && pet.getVisualScale() == 0.98f && pet.getMoltProgress() == 99,
                "Manual adjustment keeps the lock and does not trigger a molt");

        CompoundTag saved = pet.saveWithoutId(new CompoundTag());
        var copy = JREntities.ASCARIS.create(h.getLevel());
        h.assertTrue(copy != null, "Can recreate companion");
        copy.load(saved);
        h.assertTrue(copy.isSizeLocked() && copy.getVisualScale() == 0.98f, "World save retains the lock and size");
        saved.remove("SizeLocked");
        copy.load(saved);
        h.assertTrue(!copy.isSizeLocked(), "A legacy save has natural growth");

        h.assertTrue(AscarisHostController.enterHostBody(pet, owner, "manual"), "Entered owner's body");
        CompoundTag playerSave = owner.saveWithoutId(new CompoundTag());
        ((AscarisHost) owner).setHostedAscarisNbt(null);
        owner.load(playerSave);
        var back = AscarisHostController.summonFromHostBody(owner, false, false);
        h.assertTrue(back != null && back.isOwnedBy(owner) && back.getVisualScale() == 0.98f
                        && back.getMoltProgress() == 99 && back.isSizeLocked(),
                "Hosting and restoring the player retains the locked size and molt progress");
        float maxHp = back.getMaxHealth();
        int stage = back.getMoltStage();
        back.setHealth(10);
        var drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, back.getBoundingBox().inflate(3));
        h.assertTrue(back.advanceMoltProgress(h.getLevel(), 1) && back.getMoltProgress() == 0
                        && back.getMoltStage() == stage + 1 && back.getMaxHealth() > maxHp
                        && back.getHealth() == back.getMaxHealth() && back.getVisualScale() == 0.98f,
                "The lock suppresses only automatic resizing, not growth, healing or health progression");
        h.assertTrue(h.getLevel().getEntitiesOfClass(ItemEntity.class, back.getBoundingBox().inflate(3),
                it -> !drops.contains(it) && it.getItem().is(JRItems.ASCARIS_MOLT)).size() == 1,
                "A locked molt still drops a cuticle");

        owner.setShiftKeyDown(true);
        feed(h, owner, back, JRItems.SIZE_LOCK_CANDY, 1);
        feed(h, owner, back, JRItems.SIZE_LOCK_CANDY, 0);
        h.assertTrue(!back.isSizeLocked() && back.getVisualScale() == 0.98f, "Unlocking does not resize immediately");
        owner.setShiftKeyDown(false);
        back.advanceMoltProgress(h.getLevel(), 100);
        h.assertTrue(back.getVisualScale() != 0.98f, "Natural molt scaling resumes after unlocking");
        feed(h, owner, back, JRItems.RESET_CANDY, 1);
        h.assertTrue(back.getVisualScale() == 1.0f, "Reset is exact even just after the third molt stage");
        h.succeed();
    }

    @GameTest(template = "test_empty")
    public void candyOwnershipOffhandAndCreativeConsumption(GameTestHelper h) {
        ServerPlayer owner = MockPlayers.survivalPlayer(h, 2.5, 4.5);
        ServerPlayer stranger = MockPlayers.survivalPlayer(h, 6.5, 4.5);
        var pet = spawn(h);
        feed(h, owner, pet, JRItems.SIZE_LOCK_CANDY, 0);
        feed(h, owner, pet, JRItems.SHRINK_CANDY, 0);
        h.assertTrue(!pet.isTame() && !pet.isSizeLocked() && pet.getVisualScale() == 1, "Size candy cannot tame");
        pet.tame(owner);
        feed(h, stranger, pet, JRItems.SIZE_LOCK_CANDY, 0);
        feed(h, stranger, pet, JRItems.GROW_CANDY, 0);
        h.assertTrue(!pet.isSizeLocked() && pet.getVisualScale() == 1, "Only the owner may resize and lock");
        ItemStack offhand = new ItemStack(JRItems.SIZE_LOCK_CANDY);
        owner.setItemInHand(InteractionHand.OFF_HAND, offhand);
        h.assertTrue(!offhand.isEdible() && owner.interactOn(pet, InteractionHand.OFF_HAND).consumesAction()
                && offhand.isEmpty() && pet.isSizeLocked(), "Offhand lock candy is usable only as a pet item");
        stranger.setShiftKeyDown(true);
        feed(h, stranger, pet, JRItems.SIZE_LOCK_CANDY, 0);
        owner.setGameMode(GameType.CREATIVE);
        feed(h, owner, pet, JRItems.SHRINK_CANDY, 0);
        h.assertTrue(pet.getVisualScale() == 0.9f && pet.isSizeLocked(), "Creative manual adjustment respects the lock");
        owner.setShiftKeyDown(true);
        feed(h, owner, pet, JRItems.SIZE_LOCK_CANDY, 0);
        h.assertTrue(!pet.isSizeLocked(), "Creative owner can unlock without spending an item");
        h.succeed();
    }

    @GameTest(template = "test_empty")
    public void largeResidentRemainsHostedUntilThereIsRoom(GameTestHelper h) {
        ServerPlayer owner = MockPlayers.survivalPlayer(h, 4.5, 3.5);
        owner.setYRot(0);
        var pet = spawn(h);
        pet.tame(owner);
        pet.setVisualScale(2.5f);
        feed(h, owner, pet, JRItems.SIZE_LOCK_CANDY, 1);
        h.assertTrue(AscarisHostController.enterHostBody(pet, owner, "manual"), "Large companion entered the host");
        var saved = AscarisHostController.getHostedTag(owner).copy();
        var ceiling = owner.blockPosition().offset(0, 2, 1);
        h.getLevel().setBlockAndUpdate(ceiling, Blocks.STONE.defaultBlockState());
        h.assertTrue(AscarisHostController.summonFromHostBody(owner, false, false) == null
                        && saved.equals(AscarisHostController.getHostedTag(owner)),
                "A low roof must not consume the resident or damage her saved state");
        h.getLevel().setBlockAndUpdate(ceiling, Blocks.AIR.defaultBlockState());
        var released = AscarisHostController.summonFromHostBody(owner, false, false);
        h.assertTrue(released != null && released.isSizeLocked() && released.getVisualScale() == 2.5f
                        && !AscarisHostController.hasHostedAscaris(owner) && !released.getBoundingBox().intersects(owner.getBoundingBox()),
                "A retry in the open releases the large resident without overlapping her owner");
        h.succeed();
    }

    @GameTest(template = "test_empty")
    public void petCandyRespectsSizeLimitsAndStandingClearance(GameTestHelper h) {
        ServerPlayer owner = MockPlayers.survivalPlayer(h, 2.5, 4.5);
        var pet = spawn(h);
        pet.tame(owner);
        pet.setVisualScale(0.35f);
        feed(h, owner, pet, JRItems.SHRINK_CANDY, 1);
        feed(h, owner, pet, JRItems.SHRINK_CANDY, 0);
        h.assertTrue(pet.getVisualScale() == 0.3f, "Lower bound is the Ascaris visual minimum");
        pet.setVisualScale(2.45f);
        feed(h, owner, pet, JRItems.GROW_CANDY, 1);
        feed(h, owner, pet, JRItems.GROW_CANDY, 0);
        h.assertTrue(pet.getVisualScale() == 2.5f, "Upper bound is the Ascaris visual maximum");
        feed(h, owner, pet, JRItems.RESET_CANDY, 1);
        feed(h, owner, pet, JRItems.RESET_CANDY, 0);
        h.assertTrue(pet.getVisualScale() == 1.0f, "Normal size cannot be reset twice");
        pet.setVisualScale(1.35f);
        var ceiling = pet.blockPosition().above(2);
        h.getLevel().setBlockAndUpdate(ceiling, Blocks.STONE.defaultBlockState());
        feed(h, owner, pet, JRItems.GROW_CANDY, 0);
        h.assertTrue(pet.getVisualScale() == 1.35f, "Growth is refused under a low ceiling");
        h.getLevel().setBlockAndUpdate(ceiling, Blocks.AIR.defaultBlockState());
        feed(h, owner, pet, JRItems.GROW_CANDY, 1);
        h.assertTrue(pet.getVisualScale() == 1.45f && pet.getBbHeight() > 2, "Growth updates physical dimensions");
        CuteScaleController.setCuteScaleImmediate(owner, 0.5);
        h.assertTrue(pet.mountShrunkPlayerOnChest(owner), "Small owner can ride");
        feed(h, owner, pet, JRItems.SHRINK_CANDY, 0);
        h.assertTrue(pet.getVisualScale() == 1.45f && owner.isPassenger(), "A rider prevents sudden resizing");
        owner.stopRiding();
        CuteScaleController.setCuteScaleImmediate(owner, 1.0);
        h.succeed();
    }
}
