package org.bmp.satisfying_harvest.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import org.bmp.satisfying_harvest.client.HarvestClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.culling.Frustum;
import org.bmp.satisfying_harvest.client.CropRenderer;
import org.joml.Matrix4f;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Shadow @Final private RenderBuffers renderBuffers;
    @Shadow private Frustum cullingFrustum;

    // RenderSystem keeps its original names in the distributed Minecraft client.
    @Inject(method = "renderLevel", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/RenderSystem;applyModelViewMatrix()V",
            remap = false, ordinal = 0, shift = At.Shift.AFTER))
    private void satisfyingharvest$render(DeltaTracker delta, boolean outline, Camera camera, GameRenderer renderer,
                                         LightTexture light, Matrix4f view, Matrix4f projection, CallbackInfo ci) {
        CropRenderer.render(camera, cullingFrustum, renderBuffers.bufferSource(), delta.getGameTimeDeltaPartialTick(false));
        renderBuffers.bufferSource().endBatch(Sheets.cutoutBlockSheet());
    }
    @Inject(method = "levelEvent", at = @At("TAIL"))
    private void satisfyingharvest$boneMeal(int event, BlockPos position, int data, CallbackInfo callback) {
        if (event == 1505 && Minecraft.getInstance().level != null) {
            HarvestClient.boneMeal(Minecraft.getInstance().level, position);
        }
    }
}
