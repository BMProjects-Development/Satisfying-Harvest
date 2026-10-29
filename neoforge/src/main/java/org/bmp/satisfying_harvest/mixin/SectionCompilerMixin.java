package org.bmp.satisfying_harvest.mixin;

import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import org.bmp.satisfying_harvest.client.CropRenderer;
import org.bmp.satisfying_harvest.client.CropVisibility;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SectionCompiler.class)
public abstract class SectionCompilerMixin {
    private static final String COMPILE = "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderChunkRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;Ljava/util/List;)Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;";
    @Shadow @Final private BlockRenderDispatcher blockRenderer;
    @Inject(method = COMPILE, at = @At("HEAD"))
    private void satisfyingharvest$begin(CallbackInfoReturnable<SectionCompiler.Results> ci) { CropRenderer.beginBuild(); }

    // The third BlockPos local is the meshing loop's cursor in both 1.21.1 loaders.
    @ModifyVariable(method = COMPILE, at = @At("STORE"), ordinal = 2)
    private BlockPos satisfyingharvest$position(BlockPos position) {
        CropRenderer.buildingPosition(position);
        return position;
    }
    // Decide only whether this compiler emits the model. The actual BlockState is never modified.
    // Leaving renderBatched untouched also preserves Fabric Indigo's redirect.
    @Redirect(method = COMPILE, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getRenderShape()Lnet/minecraft/world/level/block/RenderShape;"))
    private RenderShape satisfyingharvest$capture(BlockState state) {
        RenderShape shape = state.getRenderShape();
        return shape == RenderShape.MODEL && CropRenderer.captureCurrent(state, blockRenderer) ? RenderShape.INVISIBLE : shape;
    }
    @Inject(method = COMPILE, at = @At("RETURN"))
    private void satisfyingharvest$finish(CallbackInfoReturnable<SectionCompiler.Results> ci) {
        SectionCompiler.Results result = ci.getReturnValue();
        var batch = CropRenderer.batch();
        if (batch != null && !batch.crops().isEmpty()) result.visibilitySet = new CropVisibility(result.visibilitySet, batch);
        CropRenderer.endBuild();
    }
}
