//#if 1.21.9
package org.bmp.satisfying_harvest.mixin;

import java.util.Map;
import net.minecraft.client.particle.ParticleResources;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ParticleResources.class)
public interface ParticleResourcesAccessor {
    //#if 26.4
    //| @Accessor("SPRITE_SETS")
    //| static Map<net.minecraft.resources.ResourceKey<?>, SpriteSet> satisfyingharvest$spriteSets() {
        //| throw new AssertionError();
    //| }
    //#else
    @Accessor("spriteSets") Map<ResourceLocation, SpriteSet> satisfyingharvest$spriteSets();
    //#endif
}
//#endif
