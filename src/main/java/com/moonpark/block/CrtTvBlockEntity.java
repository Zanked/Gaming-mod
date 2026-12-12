package com.moonpark.block;

import com.moonpark.MoonPark;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Exists so the TV can draw a live picture on its screen (see TvRenderer). */
public class CrtTvBlockEntity extends BlockEntity {
    public CrtTvBlockEntity(BlockPos pos, BlockState state) {
        super(MoonPark.CRT_TV_BE.get(), pos, state);
    }
}
