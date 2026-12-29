package de.kryptance.buildclient.util;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class Look {

    private Look() {
    }

    /** The block hit by your view within the distance, or null. */
    public static BlockHitResult hit(double distance) {
        Minecraft mc = Minecraft.getInstance();
        // The camera, not the player: in freecam you aim with the camera.
        Entity camera = mc.getCameraEntity() != null ? mc.getCameraEntity() : mc.player;
        Vec3 eye = camera.getEyePosition();
        Vec3 direction = Vec3.directionFromRotation(camera.getXRot(), camera.getYRot());
        BlockHitResult hit = mc.level.clip(new ClipContext(eye, eye.add(direction.scale(distance)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, camera));
        return hit.getType() == HitResult.Type.BLOCK ? hit : null;
    }

    /** The block you look at, or where you stand. */
    public static BlockPos block(double distance) {
        BlockHitResult hit = hit(distance);
        return hit != null ? hit.getBlockPos() : Minecraft.getInstance().player.blockPosition();
    }
}
