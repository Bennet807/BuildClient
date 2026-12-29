package de.kryptance.buildclient.mixin;

import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

@Mixin(PlayerTabOverlay.class)
public interface PlayerTabOverlayAccessor {

    /** Same players in the same order as the vanilla list. */
    @Invoker("getPlayerInfos")
    List<PlayerInfo> buildclient$players();

    @Accessor("header")
    Component buildclient$header();

    @Accessor("footer")
    Component buildclient$footer();
}
