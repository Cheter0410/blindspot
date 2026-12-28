package com.cheter0410.blindspot.client.mixin;

import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.model.BlockStateModelWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(BlockStateModelWrapper.class)
public interface BlockStateModelWrapperAccessor {

    @Accessor("model")
    BlockStateModel blindspot$model();

    @Accessor("tints")
    List<BlockTintSource> blindspot$tints();
}
