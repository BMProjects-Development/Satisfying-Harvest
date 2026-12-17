package org.bmp.satisfying_harvest.mixin;

//#if 26.1
//| import net.minecraft.client.renderer.block.BlockStateModelSet;
//#else
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
//#endif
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
    //#if neoforge
    //| private static final String COMPILE = "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderChunkRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;Ljava/util/List;)Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;";
    //#else
    private static final String COMPILE = "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderChunkRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;)Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;";
    //#endif
    //#if 26.1
    //| @Shadow @Final private BlockStateModelSet blockModelSet;
    //#else
    @Shadow @Final private BlockRenderDispatcher blockRenderer;
    //#endif
    @Inject(method = COMPILE, at = @At("HEAD"))
    private void satisfyingharvest$begin(CallbackInfoReturnable<SectionCompiler.Results> ci) { CropRenderer.beginBuild(); }

    // The third BlockPos local is the meshing loop's cursor on both loaders.
    @ModifyVariable(method = COMPILE, at = @At("STORE"), ordinal = 2)
    private BlockPos satisfyingharvest$position(BlockPos position) {
        CropRenderer.buildingPosition(position);
        return position;
    }
    // Indigo 1.21.5–1.21.11 emits geometry from its own redirect. Wrap it so
    // only owned positions skip that call, leaving every other renderer intact.
    //#if indigo
    //| @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = COMPILE, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getRenderShape()Lnet/minecraft/world/level/block/RenderShape;"))
    //| private RenderShape satisfyingharvest$capture(BlockState state, com.llamalad7.mixinextras.injector.wrapoperation.Operation<RenderShape> original) {
        //| return CropRenderer.captureCurrent(state, blockRenderer) ? RenderShape.INVISIBLE : original.call(state);
    //| }
    //#else
    @Redirect(method = COMPILE, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getRenderShape()Lnet/minecraft/world/level/block/RenderShape;"))
    private RenderShape satisfyingharvest$capture(BlockState state) {
        RenderShape shape = state.getRenderShape();
        if (shape != RenderShape.MODEL) return shape;
        //#if 26.1
        //| return CropRenderer.captureCurrent(state, blockModelSet) ? RenderShape.INVISIBLE : shape;
        //#else
        return CropRenderer.captureCurrent(state, blockRenderer) ? RenderShape.INVISIBLE : shape;
        //#endif
    }
    //#endif
    @Inject(method = COMPILE, at = @At("RETURN"))
    private void satisfyingharvest$finish(CallbackInfoReturnable<SectionCompiler.Results> ci) {
        SectionCompiler.Results result = ci.getReturnValue();
        var batch = CropRenderer.batch();
        if (batch != null && !batch.crops().isEmpty()) result.visibilitySet = new CropVisibility(result.visibilitySet, batch);
        CropRenderer.endBuild();
    }
}
