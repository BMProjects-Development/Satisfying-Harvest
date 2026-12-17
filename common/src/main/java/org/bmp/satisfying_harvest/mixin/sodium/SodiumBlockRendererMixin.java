package org.bmp.satisfying_harvest.mixin.sodium;

//#if 26.1
//| import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
//#elif 1.21.5
//| import net.minecraft.client.renderer.block.model.BlockStateModel;
//#else
import net.minecraft.client.resources.model.BakedModel;
//#endif
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.bmp.satisfying_harvest.client.CropRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer", remap = false)
public abstract class SodiumBlockRendererMixin {
    @Inject(method = "renderModel", at = @At("HEAD"), cancellable = true)
    private void satisfyingharvest$capture(BakedModel model, BlockState state, BlockPos pos, BlockPos origin, CallbackInfo ci) {
        if (CropRenderer.capture(state, pos, model)) ci.cancel();
    }
}
