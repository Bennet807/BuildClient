package de.kryptance.buildclient.mixin;

import de.kryptance.buildclient.BuildClient;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hides the vanilla player list while Tab opens our window, which shows the same list. */
@Mixin(Gui.class)
public class GuiMixin {

    @Inject(method = "renderTabList", at = @At("HEAD"), cancellable = true)
    private void buildclient$hideTabList(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
        if (BuildClient.config().openWithTab) {
            ci.cancel();
        }
    }
}
