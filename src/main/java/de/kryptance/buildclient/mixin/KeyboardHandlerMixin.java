package de.kryptance.buildclient.mixin;

import de.kryptance.buildclient.BuildClient;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hotkeys for single entries. They only work while no screen or chat is open. */
@Mixin(KeyboardHandler.class)
public class KeyboardHandlerMixin {

    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void buildclient$onKey(long window, int action, KeyEvent event, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (action == GLFW.GLFW_PRESS && BuildClient.openFromReplayCursor(mc, event)) {
            ci.cancel();
            return;
        }
        if (action == GLFW.GLFW_RELEASE && mc.player != null && event.key() != GLFW.GLFW_KEY_UNKNOWN) {
            // Also while a screen is open, otherwise a held zoom could get stuck.
            BuildClient.modules().onKeyReleased(event.key());
        }
        // Key events arrive on the render thread, the same thread that runs modules.
        if (action == GLFW.GLFW_PRESS && mc.screen == null && mc.player != null
                && window == mc.getWindow().handle() && event.key() != GLFW.GLFW_KEY_UNKNOWN) {
            BuildClient.modules().onKey(event.key());
        }
    }
}
