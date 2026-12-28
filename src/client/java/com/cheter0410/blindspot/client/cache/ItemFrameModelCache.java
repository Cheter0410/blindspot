package com.cheter0410.blindspot.client.cache;

import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.model.BlockModel;

/**
 * A resolved item frame model, valid as long as the same baked model is in use. Resource reloads bake new ones.
 * The state is {@code null} if the model isn't known to always give the same result.
 */
public record ItemFrameModelCache(BlockModel model, BlockModelRenderState state) {
}
