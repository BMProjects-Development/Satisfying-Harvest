package org.bmp.satisfying_harvest.mixin.sodium;

import org.bmp.satisfying_harvest.client.CropRenderer;
import org.bmp.satisfying_harvest.client.CropSectionData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.data.BuiltSectionInfo$Builder", remap = false)
public abstract class SodiumSectionBuilderMixin {
    @Inject(method = "build", at = @At("RETURN"))
    private void satisfyingharvest$metadata(CallbackInfoReturnable<Object> ci) {
        ((CropSectionData) ci.getReturnValue()).satisfyingharvest$setCrops(CropRenderer.batch());
    }
}
