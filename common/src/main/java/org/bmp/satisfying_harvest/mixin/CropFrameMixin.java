//#if 1.21.9
package org.bmp.satisfying_harvest.mixin;

import org.bmp.satisfying_harvest.client.CropVertices;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
//#if 26.1
//| import net.minecraft.client.renderer.state.level.LevelRenderState;
//#else
import net.minecraft.client.renderer.state.LevelRenderState;
//#endif

@Mixin(LevelRenderState.class)
public abstract class CropFrameMixin implements CropVertices.Owner {
    @Unique private final CropVertices satisfyingharvest$stream = new CropVertices();
    @Override public CropVertices satisfyingharvest$vertices() { return satisfyingharvest$stream; }
}
//#endif
