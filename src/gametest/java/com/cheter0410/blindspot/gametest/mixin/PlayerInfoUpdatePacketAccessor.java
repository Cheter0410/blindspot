package com.cheter0410.blindspot.gametest.mixin;

import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(ClientboundPlayerInfoUpdatePacket.class)
public interface PlayerInfoUpdatePacketAccessor {

    @Mutable
    @Accessor("entries")
    void blindspotTest$setEntries(List<ClientboundPlayerInfoUpdatePacket.Entry> entries);
}
