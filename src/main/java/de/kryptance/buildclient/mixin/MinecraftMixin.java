package de.kryptance.buildclient.mixin;

import de.kryptance.buildclient.BuildClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Runs every tick, and in replays every frame. A paused replay has no ticks, but still needs the Tab key. */
@Mixin(Minecraft.class)
abstract class MinecraftMixin {

    @Inject(method = "handleKeybinds", at = @At("HEAD"))
    private void buildclient$openWindow(CallbackInfo ci) {
        BuildClient.checkOpenKeys((Minecraft) (Object) this);
    }
}
