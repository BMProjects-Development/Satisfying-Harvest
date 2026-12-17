package org.bmp.satisfying_harvest.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;

/** One reusable vertex stream per level render state. Never reads the world on the draw thread. */
public final class CropVertices {
    private static final Direction[] NORMALS = Direction.values();
    private static final int STRIDE = 8;
    private int[] data = new int[0];
    private int size;

    public interface Owner {
        CropVertices satisfyingharvest$vertices();
    }

    public void clear() { size = 0; }
    public boolean isEmpty() { return size == 0; }

    void add(float x, float y, float z, int color, float u, float v, int light, Direction normal) {
        if (size == data.length) data = Arrays.copyOf(data, Math.max(1024, size * 2));
        data[size++] = Float.floatToRawIntBits(x);
        data[size++] = Float.floatToRawIntBits(y);
        data[size++] = Float.floatToRawIntBits(z);
        data[size++] = color;
        data[size++] = Float.floatToRawIntBits(u);
        data[size++] = Float.floatToRawIntBits(v);
        data[size++] = light;
        data[size++] = normal.ordinal();
    }

    public void draw(VertexConsumer consumer) {
        for (int i = 0; i < size; i += STRIDE) {
            Direction normal = NORMALS[data[i + 7]];
            consumer.addVertex(Float.intBitsToFloat(data[i]), Float.intBitsToFloat(data[i + 1]), Float.intBitsToFloat(data[i + 2]))
                    .setColor(data[i + 3])
                    .setUv(Float.intBitsToFloat(data[i + 4]), Float.intBitsToFloat(data[i + 5]))
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(data[i + 6])
                    .setNormal(normal.getStepX(), normal.getStepY(), normal.getStepZ());
        }
    }
}
