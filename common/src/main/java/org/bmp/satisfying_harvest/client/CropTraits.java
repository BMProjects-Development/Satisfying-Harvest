package org.bmp.satisfying_harvest.client;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
//#if 1.21.5
//| import net.minecraft.world.level.block.VegetationBlock;
//#else
import net.minecraft.world.level.block.BushBlock;
//#endif
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.GrowingPlantBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;

/** Discover plant behaviour once per block; explicit adapters always take precedence. */
public final class CropTraits {
    public interface Adapter {
        boolean mature(BlockState state);
        default IntegerProperty age() { return null; }
        default boolean dynamic() { return false; }
        default boolean sway() { return dynamic(); }
        default boolean grew(BlockState before, BlockState after) {
            return age() != null && after.getValue(age()) > before.getValue(age());
        }
        default boolean reset(BlockState before, BlockState after) {
            return age() != null && after.getValue(age()) < before.getValue(age());
        }
    }
    public static final TagKey<Block> CROPS = tag("crops");
    public static final TagKey<Block> STATIC_CROPS = tag("static_crops");
    public static final TagKey<Block> FRUITS = tag("fruits");
    public static final TagKey<Block> STEMS = tag("stems");
    private static final Map<Block, Adapter> ADAPTERS = new ConcurrentHashMap<>();
    private static final Map<Block, Optional<Adapter>> DISCOVERED = new ConcurrentHashMap<>();
    private static final Map<Block, Optional<Property<?>>> GROWTH = new ConcurrentHashMap<>();
    private static final Map<Block, Adapter> TAGGED = new ConcurrentHashMap<>();
    private CropTraits() {}

    private static TagKey<Block> tag(String name) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("satisfyingharvest", name));
    }
    /** Register during client initialization, before chunk compilation begins. */
    public static void register(Block block, Adapter adapter) { ADAPTERS.put(block, adapter); }

    private static Adapter adapter(BlockState state) {
        Adapter explicit = ADAPTERS.get(state.getBlock());
        if (explicit != null) return explicit;
        Adapter discovered = DISCOVERED.computeIfAbsent(state.getBlock(), CropTraits::discover).orElse(null);
        // Tags can change on connection or data reload; never cache a tag-based decision.
        if (discovered != null) return discovered;
        if (state.is(CROPS) || state.is(FRUITS) || state.is(STEMS) ||
                //#if 26.1
                //| state.tags()
                //#else
                state.getTags()
                //#endif
                .anyMatch(tag -> {
            String path = tag.location().getPath();
            return path.equals("crops") || path.startsWith("crops/");
        })) return TAGGED.computeIfAbsent(state.getBlock(), block -> inferred(block, growthProperty(state), true));
        return null;
    }
    private static Optional<Adapter> discover(Block block) {
        BlockState state = block.defaultBlockState();
        Property<?> growth = growthProperty(state);
        if (block instanceof CropBlock crop) {
            // Subclasses may use their own property and an earlier harvest age.
            BlockState first = crop.getStateForAge(0);
            BlockState next = crop.getStateForAge(1);
            Property<?> actual = first.getProperties().stream()
                    .filter(p -> next.hasProperty(p) && !first.getValue(p).equals(next.getValue(p)))
                    .findFirst().orElse(growth);
            Property<?> age = actual;
            int maximum = age instanceof IntegerProperty p
                    ? Math.min(crop.getMaxAge(), p.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(crop.getMaxAge()))
                    : crop.getMaxAge();
            return Optional.of(new Adapter() {
                public boolean mature(BlockState s) { return crop.getAge(s) >= maximum; }
                public IntegerProperty age() { return age instanceof IntegerProperty p ? p : null; }
                public boolean dynamic() { return true; }
                public boolean grew(BlockState a, BlockState b) { return crop.getAge(b) > crop.getAge(a); }
                public boolean reset(BlockState a, BlockState b) { return crop.getAge(b) < crop.getAge(a); }
            });
        }
        //#if 1.21.5
        //| boolean plant = block instanceof VegetationBlock
        //#else
        boolean plant = block instanceof BushBlock
        //#endif
                || block instanceof CocoaBlock || block instanceof GrowingPlantBlock
                || block instanceof SugarCaneBlock || block instanceof CactusBlock || block instanceof BambooStalkBlock
                || block instanceof BonemealableBlock && !state.canOcclude();
        // Column age is a growth timer, not the visible or harvestable stage.
        if (block instanceof SugarCaneBlock || block instanceof CactusBlock || block instanceof BambooStalkBlock)
            return Optional.of(inferred(block, null, true));
        // An age property on a machine, fire or leaves is not evidence of a crop.
        if (growth != null && plant
                || block instanceof AttachedStemBlock || block == Blocks.TORCHFLOWER
                || block == Blocks.MELON || block == Blocks.PUMPKIN)
            return Optional.of(inferred(block, growth, plant));
        return Optional.empty();
    }
    private static Property<?> growthProperty(BlockState state) {
        return GROWTH.computeIfAbsent(state.getBlock(), block -> {
            for (String name : new String[]{"berries", "ripe", "mature", "harvestable", "fruit", "fruits",
                    "age", "growth", "growth_stage", "growthstage", "maturity", "ripeness", "stage"}) {
                Property<?> property = block.getStateDefinition().getProperty(name);
                if (property != null && property.getPossibleValues().size() > 1) return Optional.of(property);
            }
            return block.getStateDefinition().getProperties().stream()
                    .filter(p -> p instanceof IntegerProperty && (p.getName().startsWith("age_") || p.getName().startsWith("growth_")))
                    .findFirst();
        }).orElse(null);
    }
    private static Adapter inferred(Block block, Property<?> growth, boolean dynamic) {
        int maximum = growth == null ? 0 : growth.getPossibleValues().stream().mapToInt(CropTraits::rankValue).max().orElse(0);
        return new Adapter() {
            public boolean mature(BlockState s) {
                if (block instanceof SweetBerryBushBlock) return s.getValue(SweetBerryBushBlock.AGE) >= 2;
                if (growth == null) return true;
                return rank(s, growth) == maximum;
            }
            public IntegerProperty age() { return growth instanceof IntegerProperty p ? p : null; }
            public boolean dynamic() { return dynamic; }
            public boolean sway() { return dynamic && !(block instanceof CocoaBlock); }
            public boolean grew(BlockState a, BlockState b) { return growth != null && rank(b, growth) > rank(a, growth); }
            public boolean reset(BlockState a, BlockState b) { return growth != null && rank(b, growth) < rank(a, growth); }
        };
    }
    private static <T extends Comparable<T>> int rank(BlockState state, Property<T> property) {
        return rankValue(state.getValue(property));
    }
    private static int rankValue(Comparable<?> value) {
        if (value instanceof Integer number) return number;
        if (value instanceof Boolean ready) return ready ? 1 : 0;
        if (value instanceof Enum<?> stage) return stage.ordinal();
        return 0;
    }
    public static Optional<IntegerProperty> age(BlockState state) {
        Adapter adapter = adapter(state);
        return Optional.ofNullable(adapter == null ? null : adapter.age());
    }
    public static boolean isPlant(BlockState state) { return adapter(state) != null; }
    public static boolean isFruit(BlockState state) {
        return state.is(Blocks.MELON) || state.is(Blocks.PUMPKIN) || state.is(FRUITS);
    }
    public static boolean isStem(BlockState state) {
        return state.getBlock() instanceof StemBlock || state.getBlock() instanceof AttachedStemBlock || state.is(STEMS);
    }
    public static boolean dynamic(BlockState state) {
        Adapter adapter = adapter(state);
        return adapter != null && adapter.dynamic() && !state.hasBlockEntity() && !isFruit(state)
                && !state.is(STATIC_CROPS) && state.getRenderShape() == RenderShape.MODEL && !state.canOcclude();
    }
    public static boolean sways(BlockState state) {
        Adapter adapter = adapter(state);
        return adapter != null && adapter.sway() && maturePart(state);
    }
    public static boolean isUpperHalf(BlockState state) {
        Property<?> half = state.getBlock().getStateDefinition().getProperty("half");
        return half != null && upper(state, half);
    }
    private static <T extends Comparable<T>> boolean upper(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property)).equals("upper");
    }
    public static BlockState lowerHalf(BlockState state) {
        Property<?> half = state.getBlock().getStateDefinition().getProperty("half");
        return half == null ? state : lower(state, half);
    }
    private static <T extends Comparable<T>> BlockState lower(BlockState state, Property<T> property) {
        for (T value : property.getPossibleValues()) if (property.getName(value).equals("lower")) return state.setValue(property, value);
        return state;
    }
    private static boolean maturePart(BlockState state) {
        Adapter adapter = adapter(state);
        return adapter != null && adapter.mature(state);
    }
    public static boolean isMature(BlockState state) { return !isUpperHalf(state) && maturePart(state); }
    public static boolean grew(BlockState before, BlockState after) {
        if (before.is(Blocks.TORCHFLOWER_CROP) && after.is(Blocks.TORCHFLOWER)) return true;
        Adapter adapter = adapter(after);
        return adapter != null && !isUpperHalf(after) && (before.is(after.getBlock()) ? adapter.grew(before, after)
                : isPlant(before) && !isMature(before) && isMature(after) && !isFruit(after) && !isStem(after));
    }
    public static boolean harvested(BlockState before, BlockState after) {
        Adapter adapter = adapter(before);
        if (adapter == null || isUpperHalf(before)) return false;
        // A confirmed stage decrease also covers crops harvestable before their
        // final stage. Removal still requires maturity to avoid young-break debris.
        if (before.is(after.getBlock())) return adapter.reset(before, after);
        return isMature(before) && (after.isAir() || (before.is(Blocks.TORCHFLOWER) && after.is(Blocks.TORCHFLOWER_CROP))
                || isPlant(after) && !isMature(after) && !isFruit(before) && !isStem(before));
    }
    public static boolean replanted(BlockState mature, BlockState after) { return !after.isAir() && harvested(mature, after); }
}
