//#if 1.21.9
package org.bmp.satisfying_harvest.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.culling.Frustum;
//#if 26.1
//| import net.minecraft.client.renderer.state.level.LevelRenderState;
//#else
import net.minecraft.client.renderer.state.LevelRenderState;
//#endif
import org.bmp.satisfying_harvest.client.CropRenderer;
import org.bmp.satisfying_harvest.client.CropVertices;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//#if 26.2
//| @Mixin(net.minecraft.client.renderer.extract.LevelExtractor.class)
//#else
@Mixin(net.minecraft.client.renderer.LevelRenderer.class)
//#endif
public abstract class CropExtractionMixin {
    @Inject(method = "extractVisibleEntities", at = @At("HEAD"))
    private void satisfyingharvest$extract(Camera camera, Frustum frustum, DeltaTracker delta, LevelRenderState state, CallbackInfo ci) {
        CropVertices stream = ((CropVertices.Owner) (Object) state).satisfyingharvest$vertices();
        stream.clear();
        CropRenderer.render(camera, frustum, stream, delta.getGameTimeDeltaPartialTick(false));
    }
}
//#endif
