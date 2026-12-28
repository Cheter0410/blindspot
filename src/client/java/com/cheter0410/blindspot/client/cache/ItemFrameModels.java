package com.cheter0410.blindspot.client.cache;

import net.minecraft.client.renderer.block.BlockModelRenderState;

/**
 * Implemented on {@link net.minecraft.client.renderer.block.BlockModelResolver} via mixin.
 */
public interface ItemFrameModels {

    /**
     * The frame model shared by all item frames of this kind, or {@code null} if it can't be shared.
     * Must not be modified.
     */
    BlockModelRenderState blindspot$sharedItemFrameModel(boolean glowing, boolean map);
}
