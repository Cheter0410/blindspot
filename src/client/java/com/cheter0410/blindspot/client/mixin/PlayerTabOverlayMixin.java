package com.cheter0410.blindspot.client.mixin;

import com.cheter0410.blindspot.client.cache.CacheVerification;
import com.cheter0410.blindspot.client.cache.FontVersion;
import com.cheter0410.blindspot.client.cache.ScoreboardCacheHolder;
import com.cheter0410.blindspot.client.cache.TabListCache;
import com.cheter0410.blindspot.client.cache.TabListCacheHolder;
import com.cheter0410.blindspot.client.cache.TabListVersion;
import com.cheter0410.blindspot.client.cache.WrappedTextCache;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.scores.Scoreboard;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/**
 * Caches the sorted tab list order. Vanilla re-sorts every listed player every frame while the tab list
 * is open, although the sort only depends on list order, spectator mode, team name and profile name.
 * The cache is invalidated whenever one of those can change (see {@link TabListVersion} and the
 * scoreboard's team version). The rows themselves (names, ping, scores, hearts) are still built by
 * vanilla every frame.
 * <p>
 * Also caches the header and footer wrapped into lines, which vanilla does again every frame as well.
 */
@Mixin(PlayerTabOverlay.class)
public class PlayerTabOverlayMixin {

    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    private Component header;

    @Unique
    private static final CacheVerification blindspot$tabListVerification =
            CacheVerification.ENABLED ? new CacheVerification("Tab list") : null;

    @Unique
    private static final CacheVerification blindspot$wrapVerification =
            CacheVerification.ENABLED ? new CacheVerification("Tab list header/footer") : null;

    @Unique
    private WrappedTextCache blindspot$wrappedHeader;

    @Unique
    private WrappedTextCache blindspot$wrappedFooter;

    @WrapMethod(method = "getPlayerInfos")
    private List<PlayerInfo> blindspot$useCachedPlayerInfos(Operation<List<PlayerInfo>> original) {
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null) {
            return original.call();
        }

        TabListCacheHolder holder = (TabListCacheHolder) player.connection;
        // PlayerInfo.getTeam() resolves teams through the level's scoreboard, so key on exactly that one.
        Scoreboard scoreboard = level.getScoreboard();
        int teamsVersion = ((ScoreboardCacheHolder) scoreboard).blindspot$teamsVersion();
        int playerInfoVersion = TabListVersion.get();

        TabListCache cache = holder.blindspot$tabListCache();
        if (cache != null && cache.isValidFor(scoreboard, teamsVersion, playerInfoVersion)) {
            if (CacheVerification.ENABLED) {
                blindspot$tabListVerification.hit(original.call(), cache.players());
            }
            return cache.players();
        }

        if (CacheVerification.ENABLED) {
            blindspot$tabListVerification.miss();
        }

        // Vanilla returns Stream.toList(), which is already unmodifiable and safe to share.
        List<PlayerInfo> players = original.call();
        holder.blindspot$setTabListCache(new TabListCache(scoreboard, teamsVersion, playerInfoVersion, players));
        return players;
    }

    @WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;split(Lnet/minecraft/network/chat/FormattedText;I)Ljava/util/List;"))
    private List<FormattedCharSequence> blindspot$useCachedLines(Font font, FormattedText text, int width, Operation<List<FormattedCharSequence>> original) {
        boolean isHeader = text == header;
        int fontVersion = FontVersion.get();
        Language language = Language.getInstance();

        WrappedTextCache cache = isHeader ? blindspot$wrappedHeader : blindspot$wrappedFooter;
        if (cache != null && cache.isValidFor(text, width, font, fontVersion, language)) {
            if (cache.lines() == null) {
                return original.call(font, text, width);
            }
            if (CacheVerification.ENABLED) {
                blindspot$wrapVerification.hit(WrappedTextCache.characters(original.call(font, text, width)), WrappedTextCache.characters(cache.lines()));
            }
            return cache.lines();
        }

        if (CacheVerification.ENABLED) {
            blindspot$wrapVerification.miss();
        }

        // Vanilla returns an immutable list, and its lines can be read any number of times.
        List<FormattedCharSequence> lines = original.call(font, text, width);
        cache = new WrappedTextCache(text, width, font, fontVersion, language, WrappedTextCache.isFixed(text) ? lines : null);
        if (isHeader) {
            blindspot$wrappedHeader = cache;
        } else {
            blindspot$wrappedFooter = cache;
        }
        return lines;
    }
}
