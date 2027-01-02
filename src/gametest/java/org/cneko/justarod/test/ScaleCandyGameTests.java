package org.cneko.justarod.test;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.cneko.justarod.JRAttributes;
import org.cneko.justarod.body.BodyWorld;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.scale.CuteScaleController;

import static org.cneko.justarod.test.MockPlayers.survivalPlayer;

@GameTestHolder("justarod")
@PrefixGameTestTemplate(false)
public class ScaleCandyGameTests {
    private static void checkSize(GameTestHelper h, ServerPlayer player, float size) {
        h.assertTrue(CuteScaleController.getCuteScale(player) == size
                        && CuteScaleController.physicalScale(player) == size
                        && Math.abs(player.getBbHeight() - 1.8f * size) < 0.001
                        && Math.abs(player.getBbWidth() - 0.6f * size) < 0.001,
                "Target and effective standing dimensions should match " + size);
    }

    private static void eat(GameTestHelper h, ServerPlayer player, Item item, float target) {
        ItemStack stack = new ItemStack(item);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.getFoodData().setFoodLevel(20);
        var result = stack.use(h.getLevel(), player, InteractionHand.MAIN_HAND);
        h.assertTrue(result.getResult().consumesAction() && player.isUsingItem()
                        && player.getUseItemRemainingTicks() == 16,
                "Candy can be eaten quickly even at full hunger");
        ItemStack left = stack.finishUsingItem(h.getLevel(), player);
        player.stopUsingItem();
        h.assertTrue(left.getCount() == (player.isCreative() ? 1 : 0), "Only survival consumes candy");
        checkSize(h, player, target);
    }

    @GameTest(template = "test_empty")
    public void candiesChangeSizeInTenthsAndRestoreImmediatelyAtLogin(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        eat(h, player, JRItems.SHRINK_CANDY, 0.9f);
        eat(h, player, JRItems.GROW_CANDY, 1.0f);
        for (int tenths = 9; tenths >= 5; tenths--) {
            eat(h, player, JRItems.SHRINK_CANDY, tenths / 10.0f);
            h.assertTrue(player.getAttributeBaseValue(JRAttributes.PLAYER_CUTE_SCALE) == tenths / 10.0,
                    "Repeated candy preserves the exact decimal target");
        }
        var ceiling = player.blockPosition().above();
        h.getLevel().setBlockAndUpdate(ceiling, Blocks.STONE.defaultBlockState());
        CompoundTag saved = player.saveWithoutId(new CompoundTag());
        h.getLevel().setBlockAndUpdate(ceiling, Blocks.AIR.defaultBlockState());
        eat(h, player, JRItems.RESET_CANDY, 1.0f);
        h.getLevel().setBlockAndUpdate(ceiling, Blocks.STONE.defaultBlockState());
        CuteScaleController.onPlayerRemoved(player.getUUID());
        player.load(saved);
        checkSize(h, player, 0.5f);
        h.assertTrue(h.getLevel().noCollision(player), "A small player fits below the ceiling before the first tick");
        CuteScaleController.tickPlayer(player);
        checkSize(h, player, 0.5f);
        h.getLevel().setBlockAndUpdate(ceiling, Blocks.AIR.defaultBlockState());
        player.setGameMode(GameType.CREATIVE);
        h.assertTrue(player.isCreative(), "Creative player");
        eat(h, player, JRItems.RESET_CANDY, 1.0f);
        h.succeed();
    }

    private static void rejected(GameTestHelper h, ServerPlayer player, Item item, float expected) {
        ItemStack stack = new ItemStack(item, 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        h.assertTrue(stack.use(h.getLevel(), player, InteractionHand.MAIN_HAND).getResult() == InteractionResult.FAIL
                        && !player.isUsingItem(), "Unnecessary candy cannot be started");
        stack.finishUsingItem(h.getLevel(), player);
        h.assertTrue(stack.getCount() == 2, "No candy is consumed beyond a limit");
        checkSize(h, player, expected);
    }

    @GameTest(template = "test_empty")
    public void bothLimitsClampLastStepAndRejectFurtherDoses(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        rejected(h, player, JRItems.RESET_CANDY, 1.0f);
        CuteScaleController.setCuteScaleImmediate(player, 0.38);
        eat(h, player, JRItems.SHRINK_CANDY, 0.28f);
        eat(h, player, JRItems.SHRINK_CANDY, 0.25f);
        rejected(h, player, JRItems.SHRINK_CANDY, 0.25f);
        eat(h, player, JRItems.GROW_CANDY, 0.35f);
        eat(h, player, JRItems.RESET_CANDY, 1.0f);

        // The 4x player needs 7.2 blocks of headroom, taller than the sealed test chamber.
        player.teleportTo(player.getX(), player.getY() + 16.0, player.getZ());
        CuteScaleController.setCuteScaleImmediate(player, 3.95);
        eat(h, player, JRItems.GROW_CANDY, 4.0f);
        rejected(h, player, JRItems.GROW_CANDY, 4.0f);
        checkSize(h, MockPlayers.restoredCopy(player, false), 4.0f);
        checkSize(h, MockPlayers.restoredCopy(player, true), 4.0f);
        eat(h, player, JRItems.RESET_CANDY, 1.0f);
        h.succeed();
    }

    @GameTest(template = "test_empty")
    public void bothGrowthAndResetNeedStandingRoom(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        BlockPos feet = player.blockPosition();
        var level = h.getLevel();
        CuteScaleController.setCuteScaleImmediate(player, 1.6);
        ItemStack grow = new ItemStack(JRItems.GROW_CANDY, 2);
        player.setItemInHand(InteractionHand.OFF_HAND, grow);
        level.setBlockAndUpdate(feet.above(3), Blocks.STONE.defaultBlockState());
        h.assertTrue(grow.use(level, player, InteractionHand.OFF_HAND).getResult() == InteractionResult.FAIL
                        && !player.isUsingItem() && grow.getCount() == 2, "Blocked before the first bite");
        level.setBlockAndUpdate(feet.above(3), Blocks.AIR.defaultBlockState());
        grow.use(level, player, InteractionHand.OFF_HAND);
        h.assertTrue(player.isUsingItem(), "The space was clear when eating began");
        level.setBlockAndUpdate(feet.east(), Blocks.STONE.defaultBlockState());
        grow.finishUsingItem(level, player);
        player.stopUsingItem();
        h.assertTrue(grow.getCount() == 2, "A new wall blocks widening without consuming the candy");
        checkSize(h, player, 1.6f);
        level.setBlockAndUpdate(feet.east(), Blocks.AIR.defaultBlockState());

        CuteScaleController.setCuteScaleImmediate(player, 0.6);
        eat(h, player, JRItems.SHRINK_CANDY, 0.5f);
        level.setBlockAndUpdate(feet.above(), Blocks.STONE.defaultBlockState());
        ItemStack reset = new ItemStack(JRItems.RESET_CANDY);
        reset.finishUsingItem(level, player);
        h.assertTrue(!reset.isEmpty(), "Returning to normal inside a one-block tunnel must be safe");
        checkSize(h, player, 0.5f);
        level.setBlockAndUpdate(feet.above(), Blocks.AIR.defaultBlockState());
        eat(h, player, JRItems.RESET_CANDY, 1.0f);

        // A separate size modifier makes 1.4x too tall for this room even though 1.4 x 1.8 < 3.
        var size = player.getAttribute(JRAttributes.SCALE);
        var external = new AttributeModifier("Additional scale", 0.25, AttributeModifier.Operation.MULTIPLY_TOTAL);
        size.addTransientModifier(external);
        CuteScaleController.setCuteScaleImmediate(player, 1.3);
        level.setBlockAndUpdate(feet.above(3), Blocks.STONE.defaultBlockState());
        grow.finishUsingItem(level, player);
        h.assertTrue(grow.getCount() == 2 && size.hasModifier(external)
                        && Math.abs(CuteScaleController.physicalScale(player) - 1.625f) < 0.001f,
                "The room check includes external size modifiers without modifying the player");
        size.removeModifier(external);
        CuteScaleController.setCuteScaleImmediate(player, 1);
        h.succeed();
    }

    @GameTest(template = "test_empty")
    public void aBodyExitKeepsTheTemporarySizeUntilThePlayerIsOutside(GameTestHelper h) {
        var outside = h.getLevel();
        var body = outside.getServer().getLevel(BodyWorld.DIMENSION);
        h.assertTrue(body != null, "Players must be able to leave an existing body dimension");
        // An unattached copy exercises dimension and save transitions without issuing any chunk tickets.
        var visitor = MockPlayers.restoredCopy(survivalPlayer(h, 4.5, 4.5), false);
        var settings = JRConfig.CONFIG_BUILDER.getConfig();
        boolean visits = settings.getBoolean("inside_body.enabled");
        try {
            for (float selected : new float[]{4.0f, 0.25f}) {
                settings.set("inside_body.enabled", visits);
                CuteScaleController.setCuteScaleImmediate(visitor, selected);
                visitor.setServerLevel(body);
                CuteScaleController.refreshBodyScale(visitor);
                float temporary = selected > 1 ? 1.1f : 1.0f;
                h.assertTrue(CuteScaleController.physicalScale(visitor) == temporary,
                        "A visit limits only the physical size");
                var saved = visitor.saveWithoutId(new CompoundTag());
                settings.set("inside_body.enabled", false);
                visitor.load(saved);
                CuteScaleController.tickPlayer(visitor);
                var reset = new ItemStack(JRItems.RESET_CANDY);
                reset.finishUsingItem(body, visitor);
                h.assertTrue(!reset.isEmpty() && CuteScaleController.physicalScale(visitor) == temporary
                                && CuteScaleController.getCuteScale(visitor) == selected
                                && CuteScaleController.projectedScale(visitor, selected) == selected,
                        "Closing visits must not grow the player in a corridor or discard the outside size");
                visitor.setServerLevel(outside);
                CuteScaleController.refreshBodyScale(visitor);
                checkSize(h, visitor, selected);
            }
        } finally {
            settings.set("inside_body.enabled", visits);
            CuteScaleController.onPlayerRemoved(visitor.getUUID());
        }
        h.succeed();
    }

    @GameTest(template = "test_empty")
    public void becomingAPassengerInterruptsCandySafely(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        ItemStack stack = new ItemStack(JRItems.SHRINK_CANDY);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.use(h.getLevel(), player, InteractionHand.MAIN_HAND);
        var boat = new Boat(h.getLevel(), player.getX(), player.getY(), player.getZ());
        h.assertTrue(player.startRiding(boat, true), "Riding began while eating");
        stack.finishUsingItem(h.getLevel(), player);
        player.stopUsingItem();
        h.assertTrue(!stack.isEmpty() && player.getVehicle() == boat, "No consumption or forced dismount");
        checkSize(h, player, 1.0f);
        player.stopRiding();
        boat.discard();
        h.succeed();
    }
}
