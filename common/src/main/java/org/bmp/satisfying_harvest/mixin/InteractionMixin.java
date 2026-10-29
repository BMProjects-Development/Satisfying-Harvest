package org.bmp.satisfying_harvest.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.BlockHitResult;
import org.bmp.satisfying_harvest.client.HarvestClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class InteractionMixin {
    @Inject(method = "startUseItem", at = @At("HEAD"))
    private void satisfyingharvest$use(CallbackInfo ci) {
        Minecraft mc = (Minecraft) (Object) this;
        if (mc.level != null && mc.hitResult instanceof BlockHitResult hit)
            HarvestClient.useCrop(mc.level, hit.getBlockPos());
    }
    @Inject(method = "startAttack", at = @At("HEAD"))
    private void satisfyingharvest$attack(CallbackInfoReturnable<Boolean> ci) {
        HarvestClient.attackCrop();
    }
}
