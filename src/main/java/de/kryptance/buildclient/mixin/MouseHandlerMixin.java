package de.kryptance.buildclient.mixin;

import de.kryptance.buildclient.feature.Zoom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While zooming, the mouse wheel changes the zoom instead of the hotbar slot. */
@Mixin(MouseHandler.class)
public class MouseHandlerMixin {

    // require = 0: if the game changes this method, only scroll zoom stops working.
    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true, require = 0)
    private void buildclient$scroll(long window, double x, double y, CallbackInfo ci) {
        if (Minecraft.getInstance().screen == null && y != 0 && Zoom.scroll(y)) {
            ci.cancel();
        }
    }
}
