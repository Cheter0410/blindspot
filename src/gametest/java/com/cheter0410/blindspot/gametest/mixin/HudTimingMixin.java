package com.cheter0410.blindspot.gametest.mixin;

import com.cheter0410.blindspot.gametest.Timings;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
public class HudTimingMixin {

    @Inject(method = "displayScoreboardSidebar", at = @At("HEAD"))
    private void blindspotTest$start(CallbackInfo ci) {
        Timings.start(0);
    }

    @Inject(method = "displayScoreboardSidebar", at = @At("RETURN"))
    private void blindspotTest$stop(CallbackInfo ci) {
        Timings.stop(0, "sidebar");
    }
}
