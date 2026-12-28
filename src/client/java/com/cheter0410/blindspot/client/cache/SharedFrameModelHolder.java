package com.cheter0410.blindspot.client.cache;

import net.minecraft.client.renderer.block.BlockModelRenderState;

/**
 * Implemented on {@link net.minecraft.client.renderer.entity.state.ItemFrameRenderState} via mixin.
 */
public interface SharedFrameModelHolder {

    void blindspot$shareFrameModel(BlockModelRenderState shared);

    /** Gives the state a frame model of its own again if it currently uses a shared one. */
    void blindspot$unshareFrameModel();
}
