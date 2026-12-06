package cn.or15.cargoverse.assembly;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.block.AssemblyCoreBlock;
import cn.or15.cargoverse.network.AssemblyScenesPacket;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Resolves assembly templates from the active server data packs. */
public final class AssemblyRecipes extends SimplePreparableReloadListener<List<AssemblyRecipe>> {
    private static final AssemblyRecipes INSTANCE = new AssemblyRecipes();
    private static final FileToIdConverter FILES = FileToIdConverter.json("assembly_recipes");
    private static final Codec<AssemblyRecipe.MatchRule> MATCH_RULE = RecordCodecBuilder.create(builder -> builder.group(
        TagKey.codec(Registries.BLOCK).optionalFieldOf("tag").forGetter(rule -> Optional.ofNullable(rule.tag())),
        Codec.STRING.listOf().optionalFieldOf("properties", List.of()).forGetter(AssemblyRecipe.MatchRule::properties)
    ).apply(builder, (tag, properties) -> new AssemblyRecipe.MatchRule(tag.orElse(null), properties)));
    private static final Codec<Definition> DEFINITION = RecordCodecBuilder.create(builder -> builder.group(
        ResourceLocation.CODEC.fieldOf("template").forGetter(Definition::template),
        ItemStack.CODEC.listOf().fieldOf("results").forGetter(Definition::results),
        Codec.unboundedMap(BuiltInRegistries.BLOCK.byNameCodec(), MATCH_RULE)
            .optionalFieldOf("match", Map.of()).forGetter(Definition::rules)
    ).apply(builder, Definition::new));

    private volatile List<AssemblyRecipe> recipes = List.of();

    public static void registerGameEvents(IEventBus bus) {
        bus.addListener((AddReloadListenerEvent event) -> event.addListener(INSTANCE));
        bus.addListener(AssemblyRecipes::sync);
        bus.addListener(EventPriority.HIGHEST, WorldAssembly::suppressMaterialDrops);
    }

    static List<AssemblyRecipe> all() {
        return INSTANCE.recipes;
    }

    @Override
    protected List<AssemblyRecipe> prepare(ResourceManager resources, ProfilerFiller profiler) {
        var recipes = new ArrayList<AssemblyRecipe>();
        FILES.listMatchingResources(resources).entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
            ResourceLocation id = FILES.fileToId(entry.getKey());
            try (var reader = entry.getValue().openAsReader()) {
                var definition = DEFINITION.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow();
                recipes.add(loadTemplate(resources, id, definition));
            } catch (IOException | RuntimeException failure) {
                throw new IllegalArgumentException("Invalid assembly recipe " + id + ": " + failure.getMessage(), failure);
            }
        });
        return List.copyOf(recipes);
    }

    private static AssemblyRecipe loadTemplate(ResourceManager resources, ResourceLocation id, Definition definition)
        throws IOException {
        if (definition.results().isEmpty() || definition.results().size() > AssemblyRecipe.MAX_RESULTS
            || definition.results().stream().anyMatch(stack -> stack.isEmpty() || stack.getCount() > stack.getMaxStackSize())) {
            throw new IllegalArgumentException("Invalid result stacks");
        }
        var template = definition.template().withPath(path -> "structure/" + path + ".nbt");
        try (var input = resources.open(template)) {
            var root = NbtIo.readCompressed(input, NbtAccounter.create(2L * 1024 * 1024));
            var size = readPosition(root.getList("size", Tag.TAG_INT));
            if (size.getX() < 1 || size.getY() < 1 || size.getZ() < 1 || size.getX() > AssemblyRecipe.MAX_SIZE
                || size.getY() > AssemblyRecipe.MAX_SIZE || size.getZ() > AssemblyRecipe.MAX_SIZE) {
                throw new IllegalArgumentException("Template size must be between 1 and " + AssemblyRecipe.MAX_SIZE + " on each axis");
            }
            var palette = root.getList("palette", Tag.TAG_COMPOUND);
            var states = new ArrayList<BlockState>(palette.size());
            for (int index = 0; index < palette.size(); index++) {
                states.add(BlockState.CODEC.parse(NbtOps.INSTANCE, palette.getCompound(index)).getOrThrow());
            }
            var placed = root.getList("blocks", Tag.TAG_COMPOUND);
            var seen = new HashSet<BlockPos>();
            var cells = new ArrayList<AssemblyRecipe.Cell>();
            BlockPos anchor = null;
            Direction front = null;
            for (int index = 0; index < placed.size(); index++) {
                var entry = placed.getCompound(index);
                BlockPos pos = readPosition(entry.getList("pos", Tag.TAG_INT));
                if (pos.getX() < 0 || pos.getY() < 0 || pos.getZ() < 0 || pos.getX() >= size.getX()
                    || pos.getY() >= size.getY() || pos.getZ() >= size.getZ() || !seen.add(pos)) {
                    throw new IllegalArgumentException("Invalid template position " + pos);
                }
                if (!entry.contains("state", Tag.TAG_INT)) throw new IllegalArgumentException("Missing palette index at " + pos);
                BlockState state = states.get(entry.getInt("state"));
                if (state.isAir() || state.is(Blocks.STRUCTURE_VOID)) continue;
                if (state.getBlock() instanceof AssemblyCoreBlock) {
                    if (anchor != null) throw new IllegalArgumentException("Template must have exactly one assembly core");
                    anchor = pos;
                    front = state.getValue(AssemblyCoreBlock.FACING);
                }
                cells.add(new AssemblyRecipe.Cell(pos, state));
            }
            if (anchor == null || cells.size() < 2 || cells.size() > AssemblyRecipe.MAX_CELLS) {
                throw new IllegalArgumentException("Template must have one assembly core and 1–" + (AssemblyRecipe.MAX_CELLS - 1) + " material blocks");
            }
            for (var rule : definition.rules().entrySet()) {
                if (cells.stream().noneMatch(cell -> cell.state().is(rule.getKey()))
                    || rule.getKey() instanceof AssemblyCoreBlock) {
                    throw new IllegalArgumentException("Match rule does not name a template material: " + rule.getKey());
                }
                for (String property : rule.getValue().properties()) {
                    if (rule.getKey().getStateDefinition().getProperty(property) == null) {
                        throw new IllegalArgumentException("Unknown property " + property + " on " + rule.getKey());
                    }
                }
            }
            cells.sort(Comparator.comparingInt((AssemblyRecipe.Cell cell) -> cell.pos().getY())
                .thenComparingInt(cell -> cell.pos().getZ()).thenComparingInt(cell -> cell.pos().getX()));
            return new AssemblyRecipe(id, anchor, front, cells, definition.rules(), definition.results());
        }
    }

    private static BlockPos readPosition(net.minecraft.nbt.ListTag list) {
        if (list.size() != 3) throw new IllegalArgumentException("Expected three template coordinates");
        return new BlockPos(list.getInt(0), list.getInt(1), list.getInt(2));
    }

    @Override
    protected void apply(List<AssemblyRecipe> recipes, ResourceManager resources, ProfilerFiller profiler) {
        this.recipes = recipes;
        CargoVerseMod.LOGGER.info("Loaded {} world assembly recipes", recipes.size());
    }

    private static void sync(OnDatapackSyncEvent event) {
        var players = event.getPlayer() == null ? event.getPlayerList().getPlayers() : List.of(event.getPlayer());
        if (players.isEmpty()) return;
        var recipes = all();
        for (int offset = 0; offset < Math.max(1, recipes.size()); offset += AssemblyScenesPacket.CHUNK_SIZE) {
            int end = Math.min(offset + AssemblyScenesPacket.CHUNK_SIZE, recipes.size());
            var scenes = recipes.subList(offset, end).stream().map(recipe ->
                new AssemblyScenesPacket.Scene(recipe.id(), recipe.anchor(), recipe.cells(), recipe.results())).toList();
            var packet = new AssemblyScenesPacket(scenes, offset == 0, end == recipes.size());
            for (var player : players) PacketDistributor.sendToPlayer(player, packet);
        }
    }

    private record Definition(ResourceLocation template, List<ItemStack> results, Map<Block, AssemblyRecipe.MatchRule> rules) {}
}
