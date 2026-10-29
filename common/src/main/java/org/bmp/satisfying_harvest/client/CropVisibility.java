package org.bmp.satisfying_harvest.client;

import net.minecraft.client.renderer.chunk.VisibilitySet;
import net.minecraft.core.Direction;

/** Carried by vanilla CompiledSection only after its matching buffers finish uploading. */
public final class CropVisibility extends VisibilitySet {
    public final CropRenderer.Batch batch;
    public CropVisibility(VisibilitySet original, CropRenderer.Batch batch) {
        this.batch = batch;
        for (Direction from : Direction.values()) for (Direction to : Direction.values())
            set(from, to, original.visibilityBetween(from, to));
    }
}
