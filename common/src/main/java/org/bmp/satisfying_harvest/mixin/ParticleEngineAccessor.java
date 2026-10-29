package org.bmp.satisfying_harvest.mixin;

import java.util.Map;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reuses the resource-reloaded vanilla dust sprites without registering another particle. */
@Mixin(ParticleEngine.class)
public interface ParticleEngineAccessor {
    @Accessor("spriteSets") Map<ResourceLocation, SpriteSet> satisfyingharvest$spriteSets();
}
