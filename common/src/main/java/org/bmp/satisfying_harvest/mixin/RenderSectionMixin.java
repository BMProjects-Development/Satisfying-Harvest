package org.bmp.satisfying_harvest.mixin;

import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.bmp.satisfying_harvest.client.CropRenderer;
import org.bmp.satisfying_harvest.client.CropVisibility;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SectionRenderDispatcher.RenderSection.class)
public abstract class RenderSectionMixin {
    //#if 1.21.6
    //| @Inject(method = "setSectionMesh", at = @At("RETURN"))
    //| private void satisfyingharvest$uploaded(net.minecraft.client.renderer.chunk.SectionMesh compiled,
            //#if 26.1
            //| org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<net.minecraft.client.renderer.chunk.SectionMesh> ci) {
            //#else
            //| CallbackInfo ci) {
            //#endif
    //#else
    @Inject(method = "setCompiled", at = @At("TAIL"))
    private void satisfyingharvest$uploaded(SectionRenderDispatcher.CompiledSection compiled, CallbackInfo ci) {
    //#endif
        var section = (SectionRenderDispatcher.RenderSection) (Object) this;
        var visibility = (Object) compiled instanceof CompiledSectionAccessor mesh ? mesh.satisfyingharvest$visibility() : null;
        CropRenderer.publish(this, section.getOrigin(), visibility instanceof CropVisibility crops ? crops.batch : null);
    }
    @Inject(method = "reset", at = @At("HEAD"))
    private void satisfyingharvest$reset(CallbackInfo ci) {
        CropRenderer.remove(this, ((SectionRenderDispatcher.RenderSection) (Object) this).getOrigin());
    }
}
