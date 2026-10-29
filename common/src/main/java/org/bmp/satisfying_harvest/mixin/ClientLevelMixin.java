package org.bmp.satisfying_harvest.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.bmp.satisfying_harvest.client.HarvestClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
    @Inject(method = "setServerVerifiedBlockState", at = @At("HEAD"))
    private void satisfyingharvest$serverUpdate(BlockPos pos, BlockState state, int flags, CallbackInfo ci) {
        HarvestClient.serverBlockChanged((ClientLevel) (Object) this, pos, state);
    }
    @Inject(method = "setServerVerifiedBlockState", at = @At("TAIL"))
    private void satisfyingharvest$verified(BlockPos pos, BlockState state, int flags, CallbackInfo ci) {
        HarvestClient.verified(pos);
    }
}
