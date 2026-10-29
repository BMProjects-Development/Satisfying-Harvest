package org.bmp.satisfying_harvest.mixin.sodium;

import org.bmp.satisfying_harvest.client.CropRenderer;
import org.bmp.satisfying_harvest.client.CropSectionData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.data.BuiltSectionInfo", remap = false)
public abstract class SodiumSectionInfoMixin implements CropSectionData {
    @Unique private CropRenderer.Batch satisfyingharvest$crops;
    public CropRenderer.Batch satisfyingharvest$getCrops() { return satisfyingharvest$crops; }
    public void satisfyingharvest$setCrops(CropRenderer.Batch batch) { satisfyingharvest$crops = batch; }
}
