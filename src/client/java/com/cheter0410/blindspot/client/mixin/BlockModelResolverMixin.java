package com.cheter0410.blindspot.client.mixin;

import com.cheter0410.blindspot.client.cache.CacheVerification;
import com.cheter0410.blindspot.client.cache.FrameModelSnapshot;
import com.cheter0410.blindspot.client.cache.ItemFrameModelCache;
import com.cheter0410.blindspot.client.cache.ItemFrameModels;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.dispatch.SingleVariant;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.block.model.BlockStateModelWrapper;
import net.minecraft.client.resources.model.BlockStateDefinitions;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/**
 * Resolves each of the four item frame models (normal or glowing, with or without a map) once instead of once
 * per item frame and frame. Only plain vanilla models without tints are shared, their geometry is fixed when they
 * are baked. Models replaced or wrapped by another mod may depend on anything, so they are left to vanilla.
 */
@Mixin(BlockModelResolver.class)
public abstract class BlockModelResolverMixin implements ItemFrameModels {

    @Shadow
    @Final
    private ModelManager modelManager;

    @Shadow
    public abstract void updateForItemFrame(BlockModelRenderState renderState, boolean isGlowing, boolean map);

    @Unique
    private static final CacheVerification blindspot$frameModelVerification =
            CacheVerification.ENABLED ? new CacheVerification("Item frame model") : null;

    @Unique
    private final ItemFrameModelCache[] blindspot$itemFrameModels = new ItemFrameModelCache[4];

    @Override
    public BlockModelRenderState blindspot$sharedItemFrameModel(boolean glowing, boolean map) {
        int slot = (glowing ? 2 : 0) | (map ? 1 : 0);
        BlockModel model = modelManager.getBlockModelSet().get(BlockStateDefinitions.getItemFrameFakeState(glowing, map));

        ItemFrameModelCache cache = blindspot$itemFrameModels[slot];
        if (cache != null && cache.model() == model) {
            if (CacheVerification.ENABLED && cache.state() != null) {
                blindspot$frameModelVerification.hit(FrameModelSnapshot.of(blindspot$resolve(glowing, map)), FrameModelSnapshot.of(cache.state()));
            }
            return cache.state();
        }

        if (CacheVerification.ENABLED) {
            blindspot$frameModelVerification.miss();
        }
        BlockModelRenderState state = blindspot$isFixed(model) ? blindspot$resolve(glowing, map) : null;
        blindspot$itemFrameModels[slot] = new ItemFrameModelCache(model, state);
        return state;
    }

    @Unique
    private BlockModelRenderState blindspot$resolve(boolean glowing, boolean map) {
        BlockModelRenderState state = new BlockModelRenderState();
        updateForItemFrame(state, glowing, map);
        return state;
    }

    @Unique
    private static boolean blindspot$isFixed(BlockModel model) {
        if (model.getClass() != BlockStateModelWrapper.class) {
            return false;
        }
        BlockStateModelWrapperAccessor wrapper = (BlockStateModelWrapperAccessor) model;
        return wrapper.blindspot$tints().isEmpty()
                && wrapper.blindspot$model().getClass() == SingleVariant.class
                && ((SingleVariantAccessor) wrapper.blindspot$model()).blindspot$model().getClass() == SimpleModelWrapper.class;
    }
}
