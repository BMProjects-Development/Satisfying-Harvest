package org.bmp.satisfying_harvest.mixin;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Optional integrations never link or initialize renderer classes during discovery. */
public final class HarvestMixinPlugin implements IMixinConfigPlugin {
    private boolean sodium;

    public void onLoad(String mixinPackage) {
        // Never omit static geometry unless the same Sodium build can publish it.
        // Inspect descriptors without loading renderer or Minecraft classes.
        sodium = supportsSodium();
    }

    private ClassNode read(String relative) throws IOException {
        String path = "net/caffeinemc/mods/sodium/client/render/chunk/" + relative + ".class";
        try (var stream = getClass().getClassLoader().getResourceAsStream(path)) {
            if (stream == null) return null;
            ClassNode type = new ClassNode();
            new ClassReader(stream).accept(type, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return type;
        }
    }

    private boolean supportsSodium() {
        try {
            var renderer = read("compile/pipeline/BlockRenderer");
            if (renderer == null || renderer.methods.stream().noneMatch(m -> m.name.equals("renderModel")
                    && Type.getArgumentTypes(m.desc).length == 4 && m.desc.endsWith(")V"))) return false;
            var task = read("compile/tasks/ChunkBuilderMeshingTask");
            var section = read("RenderSection");
            var builder = read("data/BuiltSectionInfo$Builder");
            return task != null && section != null && builder != null && read("data/BuiltSectionInfo") != null
                    && task.methods.stream().anyMatch(m -> m.name.equals("execute")
                        && m.desc.equals("(Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildContext;Lnet/caffeinemc/mods/sodium/client/util/task/CancellationToken;)Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildOutput;"))
                    && builder.methods.stream().anyMatch(m -> m.name.equals("build") && m.desc.endsWith("/BuiltSectionInfo;"))
                    && section.methods.stream().anyMatch(m -> m.name.equals("setInfo") && m.desc.endsWith("/BuiltSectionInfo;)Z"))
                    && section.methods.stream().anyMatch(m -> m.name.equals("delete") && m.desc.equals("()V"))
                    && List.of("getOriginX", "getOriginY", "getOriginZ").stream().allMatch(name ->
                        section.methods.stream().anyMatch(m -> m.name.equals(name) && m.desc.equals("()I")));
        } catch (IOException | IllegalArgumentException unsupported) {
            return false;
        }
    }

    public String getRefMapperConfig() { return null; }
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return !mixinClassName.contains(".sodium.") || sodium;
    }
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    public List<String> getMixins() { return null; }
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
