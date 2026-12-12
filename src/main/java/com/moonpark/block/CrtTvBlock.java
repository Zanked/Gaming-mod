package com.moonpark.block;

import com.mojang.serialization.MapCodec;
import com.moonpark.client.ClientAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** CRT TV with a console on top. Right-click to sit down and play. */
public class CrtTvBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final MapCodec<CrtTvBlock> CODEC = simpleCodec(CrtTvBlock::new);
    private static final VoxelShape SHAPE = Block.box(1, 0, 1.5, 15, 13.5, 16);

    public CrtTvBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return rotate(state.getValue(FACING));
    }

    private static VoxelShape rotate(Direction facing) {
        return switch (facing) {
            case SOUTH -> Block.box(1, 0, 0, 15, 13.5, 14.5);
            case EAST -> Block.box(0, 0, 1, 14.5, 13.5, 15);
            case WEST -> Block.box(1.5, 0, 1, 16, 13.5, 15);
            default -> SHAPE;
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) {
            ClientAccess.openGame(pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CrtTvBlockEntity(pos, state);
    }
}
