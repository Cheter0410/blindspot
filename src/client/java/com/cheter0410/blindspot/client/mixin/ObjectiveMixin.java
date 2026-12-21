package com.cheter0410.blindspot.client.mixin;

import com.cheter0410.blindspot.client.cache.ObjectiveVersion;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(Objective.class)
public class ObjectiveMixin implements ObjectiveVersion {

    @Unique
    private int blindspot$scoresVersion;

    @Override
    public int blindspot$scoresVersion() {
        return blindspot$scoresVersion;
    }

    @Override
    public void blindspot$markScoresChanged() {
        blindspot$scoresVersion++;
    }
}
