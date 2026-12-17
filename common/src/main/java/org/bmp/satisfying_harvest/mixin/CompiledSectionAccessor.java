package org.bmp.satisfying_harvest.mixin;

import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.chunk.VisibilitySet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

//#if 1.21.6
//| @Mixin(net.minecraft.client.renderer.chunk.CompiledSectionMesh.class)
//#else
@Mixin(SectionRenderDispatcher.CompiledSection.class)
//#endif
public interface CompiledSectionAccessor {
    @Accessor("visibilitySet") VisibilitySet satisfyingharvest$visibility();
}
