package com.cheter0410.blindspot.client.mixin;

import com.cheter0410.blindspot.client.cache.ItemFrameModels;
import com.cheter0410.blindspot.client.cache.SharedFrameModelHolder;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.entity.ItemFrameRenderer;
import net.minecraft.client.renderer.entity.state.ItemFrameRenderState;
import net.minecraft.world.entity.decoration.ItemFrame;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets item frames that look the same share one resolved frame model (see {@link BlockModelResolverMixin}).
 */
@Mixin(ItemFrameRenderer.class)
public class ItemFrameRendererMixin {

    @Unique
    private static final String EXTRACT = "extractRenderState(Lnet/minecraft/world/entity/decoration/ItemFrame;Lnet/minecraft/client/renderer/entity/state/ItemFrameRenderState;F)V";

    // Vanilla writes to the frame model from here on, which must never reach the shared one.
    @Inject(method = EXTRACT, at = @At("HEAD"))
    private void blindspot$unshareFrameModel(ItemFrame entity, ItemFrameRenderState state, float partialTicks, CallbackInfo ci) {
        ((SharedFrameModelHolder) state).blindspot$unshareFrameModel();
    }

    @WrapOperation(method = EXTRACT, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/BlockModelResolver;updateForItemFrame(Lnet/minecraft/client/renderer/block/BlockModelRenderState;ZZ)V"))
    private void blindspot$useSharedFrameModel(BlockModelResolver resolver, BlockModelRenderState frameModel, boolean glowing, boolean map,
                                               Operation<Void> original, @Local(argsOnly = true) ItemFrameRenderState state) {
        BlockModelRenderState shared = ((ItemFrameModels) resolver).blindspot$sharedItemFrameModel(glowing, map);
        if (shared != null) {
            ((SharedFrameModelHolder) state).blindspot$shareFrameModel(shared);
        } else {
            original.call(resolver, frameModel, glowing, map);
        }
    }
}
