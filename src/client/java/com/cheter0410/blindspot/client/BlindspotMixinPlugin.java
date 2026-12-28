package com.cheter0410.blindspot.client;

import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Lets single features be turned off with {@code -Dblindspot.disable=<feature>[,<feature>...]} (or {@code all}),
 * for example to rule Blindspot out when looking for a conflict with another mod. A mixin is only skipped when
 * every feature that needs it is turned off.
 */
public final class BlindspotMixinPlugin implements IMixinConfigPlugin {

    private static final Logger LOGGER = LoggerFactory.getLogger("blindspot");

    private static final Map<String, Set<String>> FEATURES_BY_MIXIN = Map.ofEntries(
            Map.entry("PlayerSocialManagerMixin", Set.of("friends")),
            Map.entry("HudMixin", Set.of("sidebar")),
            Map.entry("ScoreboardMixin", Set.of("sidebar", "tablist")),
            Map.entry("ObjectiveMixin", Set.of("sidebar", "tablist")),
            Map.entry("PlayerTabOverlayMixin", Set.of("tablist")),
            Map.entry("PlayerInfoMixin", Set.of("tablist")),
            Map.entry("ClientPacketListenerMixin", Set.of("tablist")),
            Map.entry("AbstractBoatMixin", Set.of("boat")),
            Map.entry("LevelChunkMixin", Set.of("boat")),
            Map.entry("FontManagerMixin", Set.of("tablist")),
            Map.entry("RenderTypeFeatureRendererGroupMixin", Set.of("maps")),
            Map.entry("BlockModelResolverMixin", Set.of("itemframe")),
            Map.entry("BlockStateModelWrapperAccessor", Set.of("itemframe")),
            Map.entry("SingleVariantAccessor", Set.of("itemframe")),
            Map.entry("ItemFrameRenderStateMixin", Set.of("itemframe")),
            Map.entry("ItemFrameRendererMixin", Set.of("itemframe"))
    );

    private Set<String> disabled = Set.of();

    @Override
    public void onLoad(String mixinPackage) {
        String property = System.getProperty("blindspot.disable", "");
        disabled = Arrays.stream(property.split(","))
                .map(s -> s.trim().toLowerCase(Locale.ROOT))
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
        if (!disabled.isEmpty()) {
            LOGGER.info("[Blindspot] Disabled features: {}", String.join(", ", disabled));
        }
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (disabled.isEmpty()) {
            return true;
        }
        if (disabled.contains("all")) {
            return false;
        }
        String simpleName = mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1);
        Set<String> features = FEATURES_BY_MIXIN.get(simpleName);
        return features == null || !disabled.containsAll(features);
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
