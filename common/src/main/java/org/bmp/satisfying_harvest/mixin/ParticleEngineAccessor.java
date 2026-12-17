package org.bmp.satisfying_harvest.mixin;

import java.util.Map;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
//#if 1.21.9
//| import net.minecraft.client.particle.ParticleResources;
//#endif

/** Reuses the resource-reloaded vanilla dust sprites without registering another particle. */
@Mixin(ParticleEngine.class)
public interface ParticleEngineAccessor {
    //#if 1.21.9
    //| @Accessor("resourceManager") ParticleResources satisfyingharvest$resources();
    //#else
    @Accessor("spriteSets") Map<ResourceLocation, SpriteSet> satisfyingharvest$spriteSets();
    //#endif
}
