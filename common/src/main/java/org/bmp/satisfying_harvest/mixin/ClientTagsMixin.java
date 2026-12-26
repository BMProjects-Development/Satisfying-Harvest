package org.bmp.satisfying_harvest.mixin;

import net.minecraft.client.multiplayer.ClientPacketListener;
import org.bmp.satisfying_harvest.client.CropRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class ClientTagsMixin {
    @Inject(method = "handleUpdateTags", at = @At("RETURN"))
    private void satisfyingharvest$reloadTags(CallbackInfo ci) {
        CropRenderer.refresh();
    }
}
