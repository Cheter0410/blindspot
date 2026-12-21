package com.cheter0410.blindspot.client.cache;

import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;

import java.util.List;

/**
 * The filtered, sorted and limited sidebar entries for one objective, valid as long as neither the objective's
 * own score version nor the scoreboard-wide one changed.
 * <p>
 * Teams are not part of the key: filtering, sorting and limiting only look at score holders, values and names.
 * Team colors and prefixes are applied after {@code limit}, by vanilla, on every frame.
 */
public record SidebarCache(Objective objective, int objectiveVersion, int scoresVersion, long limit, List<PlayerScoreEntry> entries) {

    public boolean isValidFor(Objective objective, int objectiveVersion, int scoresVersion) {
        return this.objective == objective && this.objectiveVersion == objectiveVersion && this.scoresVersion == scoresVersion;
    }
}
