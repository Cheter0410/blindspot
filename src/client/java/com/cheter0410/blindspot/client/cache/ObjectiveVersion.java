package com.cheter0410.blindspot.client.cache;

/**
 * Implemented on {@link net.minecraft.world.scores.Objective} via mixin.
 * <p>
 * Increases whenever a score of this objective may have been created, changed or removed. Changes to other
 * objectives leave it alone, so a sidebar cache keyed on it survives scores that update every tick on
 * objectives that are not displayed (timers, play time, cooldowns, ...). Objectives belong to exactly one
 * scoreboard, so the integrated server's objectives never touch the client's counters.
 */
public interface ObjectiveVersion {

    int blindspot$scoresVersion();

    void blindspot$markScoresChanged();
}
