package com.cheter0410.blindspot.gametest.mixin;

import com.cheter0410.blindspot.gametest.Timings;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public class ClientLevelTimingMixin {

    @Inject(method = "tickEntities", at = @At("HEAD"))
    private void blindspotTest$start(CallbackInfo ci) {
        Timings.start(2);
    }

    @Inject(method = "tickEntities", at = @At("RETURN"))
    private void blindspotTest$stop(CallbackInfo ci) {
        Timings.stop(2, "client_entity_tick");
    }
}
