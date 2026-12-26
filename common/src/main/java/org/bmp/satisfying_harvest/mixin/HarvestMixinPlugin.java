package org.bmp.satisfying_harvest.mixin;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.ClassReader;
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
        return readClass("net/caffeinemc/mods/sodium/client/render/chunk/" + relative + ".class");
    }

    private ClassNode readClass(String path) throws IOException {
        try (var stream = getClass().getClassLoader().getResourceAsStream(path)) {
            if (stream == null) return null;
            ClassNode type = new ClassNode();
            new ClassReader(stream).accept(type, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return type;
        }
    }

    static boolean knownVersion(String version) {
        return version.matches("0\\.(?:[678]\\.\\d+|9\\.[0-4])(?:\\+.*)?");
    }

    private boolean supportsSodium() {
        try {
            //#if fabric
            String version = net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("sodium")
                    .map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("");
            //#else
            //| String version = net.neoforged.fml.loading.LoadingModList.get().getMods().stream()
                    //| .filter(mod -> mod.getModId().equals("sodium")).map(mod -> mod.getVersion().toString()).findFirst().orElse("");
            //#endif
            if (!knownVersion(version)) return false;
            var renderer = read("compile/pipeline/BlockRenderer");
            // Our own handler carries the exact model and block descriptors in the runtime namespace.
            var hook = readClass("org/bmp/satisfying_harvest/mixin/sodium/SodiumBlockRendererMixin.class");
            if (renderer == null || hook == null) return false;
            String signature = hook.methods.stream().filter(m -> m.name.equals("satisfyingharvest$capture"))
                    .map(m -> m.desc.replace("Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;", ""))
                    .findFirst().orElse("");
            if (renderer.methods.stream().filter(m -> m.name.equals("renderModel")).count() != 1
                    || renderer.methods.stream().noneMatch(m -> m.name.equals("renderModel") && m.desc.equals(signature))) return false;
            var task = read("compile/tasks/ChunkBuilderMeshingTask");
            var section = read("RenderSection");
            var builder = read("data/BuiltSectionInfo$Builder");
            return task != null && section != null && builder != null && read("data/BuiltSectionInfo") != null
                    && task.methods.stream().anyMatch(m -> m.name.equals("execute")
                        && m.desc.equals("(Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildContext;Lnet/caffeinemc/mods/sodium/client/util/task/CancellationToken;)Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildOutput;"))
                    && builder.methods.stream().anyMatch(m -> m.name.equals("build")
                        && m.desc.equals("()Lnet/caffeinemc/mods/sodium/client/render/chunk/data/BuiltSectionInfo;"))
                    && section.methods.stream().filter(m -> m.name.equals("setInfo")).count() == 1
                    && section.methods.stream().anyMatch(m -> m.name.equals("setInfo")
                        && m.desc.matches("\\(Lnet/caffeinemc/mods/sodium/client/render/chunk/data/BuiltSectionInfo;\\)[ZI]"))
                    && section.methods.stream().anyMatch(m -> m.name.equals("delete") && m.desc.equals("()V"))
                    && List.of("getOriginX", "getOriginY", "getOriginZ").stream().allMatch(name ->
                        section.methods.stream().anyMatch(m -> m.name.equals(name) && m.desc.equals("()I")));
        } catch (IOException | RuntimeException | LinkageError unsupported) {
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
