package org.bmp.satisfying_harvest.mixin.sodium;

import net.minecraft.core.BlockPos;
import org.bmp.satisfying_harvest.client.CropRenderer;
import org.bmp.satisfying_harvest.client.CropSectionData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.RenderSection", remap = false)
public abstract class SodiumRenderSectionMixin {
    @Shadow public abstract int getOriginX();
    @Shadow public abstract int getOriginY();
    @Shadow public abstract int getOriginZ();
    @Inject(method = "setInfo", at = @At("RETURN"))
    private void satisfyingharvest$uploaded(@Coerce Object info, CallbackInfoReturnable<Boolean> ci) {
        CropRenderer.publish(this, new BlockPos(getOriginX(), getOriginY(), getOriginZ()),
                info instanceof CropSectionData data ? data.satisfyingharvest$getCrops() : null);
    }
    @Inject(method = "delete", at = @At("HEAD"))
    private void satisfyingharvest$delete(CallbackInfo ci) {
        CropRenderer.remove(this, new BlockPos(getOriginX(), getOriginY(), getOriginZ()));
    }
}
