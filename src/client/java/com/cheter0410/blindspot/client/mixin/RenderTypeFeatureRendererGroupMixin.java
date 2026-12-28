package com.cheter0410.blindspot.client.mixin;

import com.cheter0410.blindspot.client.cache.CacheVerification;
import com.cheter0410.blindspot.client.cache.DrawIndex;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/**
 * Finds the draw a piece of geometry belongs to with a hash lookup. Vanilla compares the render type with those
 * of all draws started so far, which gets slow when many textures are visible at once: every map has a texture
 * of its own, so a wall of n maps takes about n²/2 comparisons per frame. The draws and their order stay the same.
 */
@Mixin(targets = "net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer$Group")
public class RenderTypeFeatureRendererGroupMixin {

    @Unique
    private static final CacheVerification blindspot$drawVerification =
            CacheVerification.ENABLED ? new CacheVerification("Draw lookup") : null;

    @Unique
    private final DrawIndex blindspot$drawIndex = new DrawIndex();

    @WrapOperation(method = "getOrAddDraw", at = @At(value = "INVOKE", target = "Ljava/util/List;indexOf(Ljava/lang/Object;)I"))
    private int blindspot$findDraw(List<?> drawRenderTypes, Object renderType, Operation<Integer> original) {
        int index = blindspot$drawIndex.indexOf(drawRenderTypes, renderType);
        if (CacheVerification.ENABLED) {
            blindspot$drawVerification.hit(original.call(drawRenderTypes, renderType), index);
        }
        return index;
    }
}
