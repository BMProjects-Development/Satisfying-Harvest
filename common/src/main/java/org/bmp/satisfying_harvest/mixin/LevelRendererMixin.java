package org.bmp.satisfying_harvest.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.culling.Frustum;
import org.bmp.satisfying_harvest.client.CropRenderer;
import org.bmp.satisfying_harvest.client.CropVertices;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//#if 1.21.9
//#if 26.1
//| import net.minecraft.client.renderer.state.level.LevelRenderState;
//#else
//| import net.minecraft.client.renderer.state.LevelRenderState;
//#endif
//#if 26.2
//| import net.minecraft.client.renderer.SubmitNodeCollector;
//#else
//| import net.minecraft.client.renderer.SubmitNodeStorage;
//#endif
//#else
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Matrix4f;
//#endif

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    //#if 1.21.9
    //| @Inject(method = "submitBlockEntities", at = @At("HEAD"))
    //| private void satisfyingharvest$submit(PoseStack pose, LevelRenderState state,
            //#if 26.2
            //| SubmitNodeCollector nodes, CallbackInfo ci) {
            //| var layer = net.minecraft.client.renderer.rendertype.RenderTypes.cutoutMovingBlock();
            //#else
            //| SubmitNodeStorage nodes, CallbackInfo ci) {
            //| var layer = Sheets.cutoutBlockSheet();
            //#endif
        //| CropVertices stream = ((CropVertices.Owner) (Object) state).satisfyingharvest$vertices();
        //| if (!stream.isEmpty()) nodes.submitCustomGeometry(pose, layer, (matrix, consumer) -> stream.draw(consumer));
    //| }
    //#else
    @Shadow private Frustum cullingFrustum;
    @Unique private final CropVertices satisfyingharvest$stream = new CropVertices();

    //#if 1.21.2
    //| @Inject(method = "renderBlockEntities", at = @At("HEAD"))
    //| private void satisfyingharvest$render(PoseStack pose, MultiBufferSource.BufferSource buffers,
            //| MultiBufferSource.BufferSource crumbling, Camera camera, float partialTick, CallbackInfo ci) {
    //#else
    @Shadow @Final private RenderBuffers renderBuffers;
    @Inject(method = "renderLevel", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/RenderSystem;applyModelViewMatrix()V",
            remap = false, ordinal = 0, shift = At.Shift.AFTER))
    private void satisfyingharvest$render(DeltaTracker delta, boolean outline, Camera camera, GameRenderer renderer,
            net.minecraft.client.renderer.LightTexture light, Matrix4f view, Matrix4f projection, CallbackInfo ci) {
        var buffers = renderBuffers.bufferSource();
        float partialTick = delta.getGameTimeDeltaPartialTick(false);
    //#endif
        satisfyingharvest$stream.clear();
        CropRenderer.render(camera, cullingFrustum, satisfyingharvest$stream, partialTick);
        if (!satisfyingharvest$stream.isEmpty()) {
            satisfyingharvest$stream.draw(buffers.getBuffer(Sheets.cutoutBlockSheet()));
            buffers.endBatch(Sheets.cutoutBlockSheet());
        }
    }
    //#endif
}
