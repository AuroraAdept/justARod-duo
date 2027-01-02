package org.cneko.justarod.roach;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.cneko.justarod.config.JRConfig;

/** 放好甜食诱饵后粘住野生蟑螂娘。曲奇被粘住时，附近的绯缎会赶来解救。 */
public class RoachGlueTrapBlock extends Block {
    public static final BooleanProperty BAITED = BooleanProperty.create("baited");
    private static final VoxelShape SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 2.0, 15.0);
    private static final DustParticleOptions CRUMB_DUST = new DustParticleOptions(
            Vec3.fromRGB24(0xE0A050).toVector3f(), 0.75f);

    public RoachGlueTrapBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BAITED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BAITED);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos,
                                 Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        if (!JRConfig.roachEnabled() || state.getValue(BAITED) || !ChestRoachController.isSweetTreat(stack)) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel sl) {
            if (!sl.setBlockAndUpdate(pos, state.setValue(BAITED, true))) {
                return InteractionResult.FAIL;
            }
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            sl.playSound(null, pos, SoundEvents.SLIME_BLOCK_PLACE, SoundSource.BLOCKS, 0.7f, 1.3f);
            sl.sendParticles(CRUMB_DUST, pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5,
                    8, 0.22, 0.08, 0.22, 0.02);
            player.displayClientMessage(Component.literal("§e已在粘虫板上放好甜点诱饵！"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (level.isClientSide || !JRConfig.roachEnabled() || !state.getValue(BAITED)) {
            return;
        }
        if (entity instanceof CockroachEntity roach && !roach.isTame()
                && !roach.isInChest() && !roach.isFlying() && !roach.isTrapped()) {
            roach.trapOnGlueBoard(pos.immutable());
        }
    }
}
