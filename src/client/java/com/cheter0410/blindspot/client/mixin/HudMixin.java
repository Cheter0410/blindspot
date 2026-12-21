package com.cheter0410.blindspot.client.mixin;

import com.cheter0410.blindspot.client.cache.CacheVerification;
import com.cheter0410.blindspot.client.cache.ObjectiveVersion;
import com.cheter0410.blindspot.client.cache.ScoreboardCacheHolder;
import com.cheter0410.blindspot.client.cache.SidebarCache;
import com.cheter0410.blindspot.client.cache.TopEntries;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Hud;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.Scoreboard;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Caches the sidebar's {@code listPlayerScores -> filter -> sorted -> limit} result.
 * <p>
 * On a hit, the cached entries (already filtered, sorted and limited) are fed into vanilla's pipeline in
 * place of the full score list. Filtering, stable sorting and limiting an already processed list leaves
 * it unchanged, so the outcome is identical while the walk over all score holders and the full sort are
 * skipped. Everything after {@code limit} (team formatting, number formatting, text widths) still runs
 * every frame, so fonts, languages and team styles behave exactly as in vanilla.
 * <p>
 * On a miss, vanilla's own pipeline produces the result, which is captured at {@code limit}. Only its full
 * sort is replaced: with the comparator vanilla passes to {@code sorted}, {@link TopEntries} picks just the
 * entries that survive {@code limit}, in the same stable order, instead of sorting every score holder.
 */
@Mixin(Hud.class)
public class HudMixin {

    @Shadow
    @Final
    private static Comparator<PlayerScoreEntry> SCORE_DISPLAY_ORDER;

    @Unique
    private static final CacheVerification blindspot$sidebarVerification =
            CacheVerification.ENABLED ? new CacheVerification("Sidebar") : null;

    // Per-call state handed from the listPlayerScores wrapper to the limit wrapper of the same call.
    @Unique
    private Scoreboard blindspot$scoreboard;
    @Unique
    private Objective blindspot$objective;
    @Unique
    private int blindspot$objectiveVersion;
    @Unique
    private int blindspot$scoresVersion;
    @Unique
    private SidebarCache blindspot$hit;
    // How many entries the sort wrapper kept in this call, or -1 if it sorted everything. It can't know the
    // limit applied afterwards, so it keeps as many as the last call's limit (vanilla always uses 15).
    @Unique
    private long blindspot$selected = -1;
    @Unique
    private long blindspot$lastLimit = 15;

    @WrapOperation(method = "displayScoreboardSidebar", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/scores/Scoreboard;listPlayerScores(Lnet/minecraft/world/scores/Objective;)Ljava/util/Collection;"))
    private Collection<PlayerScoreEntry> blindspot$useCachedScores(Scoreboard scoreboard, Objective objective, Operation<Collection<PlayerScoreEntry>> original) {
        ScoreboardCacheHolder holder = (ScoreboardCacheHolder) scoreboard;
        int objectiveVersion = ((ObjectiveVersion) objective).blindspot$scoresVersion();
        int scoresVersion = holder.blindspot$scoresVersion();
        SidebarCache cache = holder.blindspot$sidebarCache();

        blindspot$scoreboard = scoreboard;
        blindspot$objective = objective;
        blindspot$objectiveVersion = objectiveVersion;
        blindspot$scoresVersion = scoresVersion;

        if (cache != null && cache.isValidFor(objective, objectiveVersion, scoresVersion)) {
            blindspot$hit = cache;
            return cache.entries();
        }

        blindspot$hit = null;
        return original.call(scoreboard, objective);
    }

    @WrapOperation(method = "displayScoreboardSidebar", at = @At(value = "INVOKE", target = "Ljava/util/stream/Stream;sorted(Ljava/util/Comparator;)Ljava/util/stream/Stream;"))
    private Stream<PlayerScoreEntry> blindspot$selectTopScores(Stream<PlayerScoreEntry> stream, Comparator<? super PlayerScoreEntry> comparator, Operation<Stream<PlayerScoreEntry>> original) {
        blindspot$selected = -1;
        if (blindspot$scoreboard == null || blindspot$hit != null || blindspot$lastLimit > Integer.MAX_VALUE) {
            return original.call(stream, comparator);
        }
        blindspot$selected = blindspot$lastLimit;
        return TopEntries.select(stream, comparator, (int) blindspot$lastLimit).stream();
    }

    @WrapOperation(method = "displayScoreboardSidebar", at = @At(value = "INVOKE", target = "Ljava/util/stream/Stream;limit(J)Ljava/util/stream/Stream;"))
    private Stream<PlayerScoreEntry> blindspot$captureScores(Stream<PlayerScoreEntry> stream, long limit, Operation<Stream<PlayerScoreEntry>> original) {
        Scoreboard scoreboard = blindspot$scoreboard;
        Objective objective = blindspot$objective;
        SidebarCache hit = blindspot$hit;
        long selected = blindspot$selected;
        // Drop the references right away so no scoreboard is kept alive after leaving a world.
        blindspot$scoreboard = null;
        blindspot$objective = null;
        blindspot$hit = null;
        blindspot$selected = -1;
        blindspot$lastLimit = limit;

        if (scoreboard == null) {
            // The listPlayerScores wrapper did not run for this call (e.g. another mod skipped it).
            return original.call(stream, limit);
        }

        if (hit != null && hit.limit() == limit) {
            if (CacheVerification.ENABLED) {
                List<PlayerScoreEntry> actual = original.call(stream, limit).toList();
                blindspot$sidebarVerification.hit(blindspot$vanillaEntries(scoreboard, objective, limit, original), actual);
                return actual.stream();
            }
            return original.call(stream, limit);
        }

        // A cached list or a selection made for a smaller limit may be too short. The limit only changes at
        // runtime through another mod; then the list is rebuilt from the full score list.
        boolean tooShort = hit != null || (selected >= 0 && limit > selected);
        List<PlayerScoreEntry> entries = tooShort
                ? blindspot$vanillaEntries(scoreboard, objective, limit, original)
                : original.call(stream, limit).toList();

        if (CacheVerification.ENABLED) {
            blindspot$sidebarVerification.miss(blindspot$vanillaEntries(scoreboard, objective, limit, original), entries);
        }
        ((ScoreboardCacheHolder) scoreboard).blindspot$setSidebarCache(
                new SidebarCache(objective, blindspot$objectiveVersion, blindspot$scoresVersion, limit, entries));
        return entries.stream();
    }

    @Unique
    private static List<PlayerScoreEntry> blindspot$vanillaEntries(Scoreboard scoreboard, Objective objective, long limit, Operation<Stream<PlayerScoreEntry>> limitOperation) {
        Stream<PlayerScoreEntry> sorted = scoreboard.listPlayerScores(objective).stream()
                .filter(entry -> !entry.isHidden())
                .sorted(SCORE_DISPLAY_ORDER);
        return limitOperation.call(sorted, limit).toList();
    }
}
