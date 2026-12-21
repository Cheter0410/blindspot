package com.cheter0410.blindspot.gametest.mixin;

import com.cheter0410.blindspot.gametest.Timings;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerTabOverlay.class)
public class PlayerTabOverlayTimingMixin {

    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void blindspotTest$start(CallbackInfo ci) {
        Timings.start(1);
    }

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void blindspotTest$stop(CallbackInfo ci) {
        Timings.stop(1, "tablist");
    }
}
