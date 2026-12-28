package com.cheter0410.blindspot.client.mixin;

import com.cheter0410.blindspot.client.cache.FontVersion;
import net.minecraft.client.gui.font.FontManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Notes when fonts are reloaded or the font options (such as "Force Unicode Font") change.
 */
@Mixin(FontManager.class)
public class FontManagerMixin {

    @Inject(method = {"apply", "updateOptions"}, at = @At("RETURN"))
    private void blindspot$fontsChanged(CallbackInfo ci) {
        FontVersion.increment();
    }
}
