package org.bmp.satisfying_harvest.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.block.state.BlockState;
import org.bmp.satisfying_harvest.client.HarvestClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
public abstract class LevelChunkMixin {
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void satisfyingharvest$changed(BlockPos position, BlockState state,
            //#if 1.21.5
            //| int flags,
            //#else
            boolean moving,
            //#endif
            CallbackInfoReturnable<BlockState> callback) {
        if (((LevelChunk) (Object) this).getLevel() instanceof ClientLevel level) {
            HarvestClient.blockChanged(level, position, callback.getReturnValue(), state);
        }
    }
}
