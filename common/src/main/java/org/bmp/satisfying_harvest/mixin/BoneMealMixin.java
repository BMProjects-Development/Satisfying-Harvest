package org.bmp.satisfying_harvest.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import org.bmp.satisfying_harvest.client.HarvestClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//#if 1.21.2
//| @Mixin(net.minecraft.client.renderer.LevelEventHandler.class)
//#else
@Mixin(net.minecraft.client.renderer.LevelRenderer.class)
//#endif
public abstract class BoneMealMixin {
    @Inject(method = "levelEvent", at = @At("TAIL"))
    private void satisfyingharvest$boneMeal(int event, BlockPos position, int data, CallbackInfo ci) {
        if (event == 1505 && Minecraft.getInstance().level != null) {
            HarvestClient.boneMeal(Minecraft.getInstance().level, position);
        }
    }
}
