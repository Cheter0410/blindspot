package com.cheter0410.blindspot.client.mixin;

import com.cheter0410.blindspot.client.cache.SharedFrameModelHolder;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.entity.state.ItemFrameRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ItemFrameRenderState.class)
public class ItemFrameRenderStateMixin implements SharedFrameModelHolder {

    @Shadow
    @Final
    @Mutable
    public BlockModelRenderState frameModel;

    @Unique
    private boolean blindspot$frameModelShared;

    @Override
    public void blindspot$shareFrameModel(BlockModelRenderState shared) {
        frameModel = shared;
        blindspot$frameModelShared = true;
    }

    @Override
    public void blindspot$unshareFrameModel() {
        if (blindspot$frameModelShared) {
            frameModel = new BlockModelRenderState();
            blindspot$frameModelShared = false;
        }
    }
}
