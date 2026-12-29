package de.kryptance.buildclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import de.kryptance.buildclient.feature.Zoom;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {

    /** The last argument is false for the hand, which should keep its size. */
    @ModifyReturnValue(method = "getFov", at = @At("RETURN"))
    private float buildclient$zoom(float fov, Camera camera, float partialTick, boolean world) {
        return world ? Zoom.apply(fov) : fov;
    }
}
