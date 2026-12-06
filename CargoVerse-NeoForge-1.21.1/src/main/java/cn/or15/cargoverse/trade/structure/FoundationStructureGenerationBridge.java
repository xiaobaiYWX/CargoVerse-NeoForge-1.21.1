package cn.or15.cargoverse.trade.structure;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.block.FoundationMarkerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.List;
import java.util.OptionalInt;

/** Resolves foundation markers after each structure chunk has placed its templates. */
public final class FoundationStructureGenerationBridge {
    private static final ThreadLocal<PreparedInvocation> PENDING_INVOCATION = new ThreadLocal<>();
    private static final int WORLDGEN_FLAGS = Block.UPDATE_CLIENTS
        | Block.UPDATE_KNOWN_SHAPE
        | Block.UPDATE_SUPPRESS_DROPS;

    private static final List<PrefabBlock> FLOATING_SUPPORT_PREFAB = List.of(
        prefab(0, -1, 0, Blocks.CRYING_OBSIDIAN.defaultBlockState()),
        prefab(0, -2, 0, Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState()),
        prefab(0, -3, 0, Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState()),
        prefab(0, -4, 0, Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState()),
        prefab(0, -5, 0, Blocks.DARK_OAK_FENCE.defaultBlockState()),
        prefab(0, -6, 0, Blocks.DARK_OAK_FENCE.defaultBlockState()),
        prefab(0, -7, 0, Blocks.END_ROD.defaultBlockState()
            .setValue(EndRodBlock.FACING, Direction.DOWN)),
        prefab(0, -8, 0, Blocks.END_ROD.defaultBlockState()
            .setValue(EndRodBlock.FACING, Direction.UP)),
        prefab(0, -9, 0, Blocks.SOUL_LANTERN.defaultBlockState()
            .setValue(LanternBlock.HANGING, true))
    );

    private FoundationStructureGenerationBridge() {
    }

    public static void beforeChunkPlaced(StructureStart start,
                                         WorldGenLevel level,
                                         BoundingBox chunkBox) {
        PENDING_INVOCATION.set(new PreparedInvocation(
            start,
            chunkBox,
            prepareChunk(start, level, chunkBox)
        ));
    }

    private static PreparedChunk prepareChunk(StructureStart start,
                                              WorldGenLevel level,
                                              BoundingBox chunkBox) {
        if (start == null || level == null || chunkBox == null || !start.isValid()) {
            return PreparedChunk.EMPTY;
        }
        FoundationTemplateMarkerCollector.Markers markers =
            FoundationTemplateMarkerCollector.collectInChunk(
                start, level.getLevel().getServer(), chunkBox);
        if (markers.isEmpty()) {
            return PreparedChunk.EMPTY;
        }

        List<PreparedExtension> extensions = markers.extensions().stream()
            .map(marker -> new PreparedExtension(marker, findGround(level, marker.pos())))
            .toList();
        List<FoundationFillPlanner.Cell<BlockState>> fillCells = markers.fills().stream()
            .map(marker -> new FoundationFillPlanner.Cell<>(
                marker.pos().getX(), marker.pos().getY(), marker.pos().getZ(),
                marker.sourceState()))
            .toList();
        List<PreparedFillSpan> fillSpans = FoundationFillPlanner.compress(fillCells).stream()
            .map(span -> prepareFillSpan(level, span))
            .toList();
        return new PreparedChunk(extensions, fillSpans);
    }

    public static void afterChunkPlaced(StructureStart start,
                                        WorldGenLevel level,
                                        BoundingBox chunkBox) {
        if (start == null || level == null || chunkBox == null || !start.isValid()) {
            PENDING_INVOCATION.remove();
            return;
        }
        PreparedInvocation pending = PENDING_INVOCATION.get();
        PENDING_INVOCATION.remove();
        PreparedChunk plan = pending != null && pending.matches(start, chunkBox)
            ? pending.plan()
            : prepareChunk(start, level, chunkBox);
        placeExtensionSupports(level, chunkBox, plan.extensions);
        placeFoundationFill(level, plan.fillSpans);
    }

    private static PreparedFillSpan prepareFillSpan(
        WorldGenLevel level,
        FoundationFillPlanner.Span<BlockState> span
    ) {
        int[] floorYs = new int[span.length()];
        for (int offset = 0; offset < floorYs.length; offset++) {
            OptionalInt floorY = findGround(level,
                new BlockPos(span.minX() + offset, span.y(), span.z()));
            floorYs[offset] = floorY.orElse(PreparedFillSpan.NO_GROUND);
        }
        return new PreparedFillSpan(span, floorYs);
    }

    private static void placeExtensionSupports(
        WorldGenLevel level,
        BoundingBox chunkBox,
        List<PreparedExtension> extensions
    ) {
        for (PreparedExtension extension : extensions) {
            replaceExtensionMarkerAndPlacePillar(level, extension);
            if (extension.floorY().isEmpty()) {
                placeFloatingSupport(level, chunkBox, extension.marker().pos());
            }
        }
    }

    private static void placeFoundationFill(
        WorldGenLevel level,
        List<PreparedFillSpan> fillSpans
    ) {
        for (PreparedFillSpan prepared : fillSpans) {
            FoundationFillPlanner.Span<BlockState> span = prepared.span();
            for (int x = span.minX(); x <= span.maxX(); x++) {
                BlockPos markerPos = new BlockPos(x, span.y(), span.z());
                int resolvedFloorY = prepared.floorYs()[x - span.minX()];
                OptionalInt floorY = resolvedFloorY == PreparedFillSpan.NO_GROUND
                    ? OptionalInt.empty()
                    : OptionalInt.of(resolvedFloorY);
                replaceMarkerAndFillToGround(level, markerPos, span.value(), floorY);
            }
        }
    }

    private static OptionalInt findGround(WorldGenLevel level, BlockPos markerCenter) {
        int minimumY = Math.max(level.getMinBuildHeight(),
            markerCenter.getY() - FoundationGridPlanner.MAX_DOWNWARD_SEARCH_DISTANCE);
        int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG,
            markerCenter.getX(), markerCenter.getZ()) - 1;
        int startY = Math.min(markerCenter.getY() - 1, surfaceY);
        if (startY < minimumY) {
            return OptionalInt.empty();
        }

        BlockPos.MutableBlockPos cursor = markerCenter.mutable();
        for (int y = startY; y >= minimumY; y--) {
            cursor.setY(y);
            BlockState state = level.getBlockState(cursor);
            if (isStableGround(level, cursor, state)) {
                return OptionalInt.of(y);
            }
        }
        return OptionalInt.empty();
    }

    private static boolean isStableGround(WorldGenLevel level, BlockPos pos, BlockState state) {
        return !state.isAir()
            && state.getFluidState().isEmpty()
            && !state.is(BlockTags.LEAVES)
            && !(state.getBlock() instanceof FoundationMarkerBlock)
            && state.isFaceSturdy(level, pos, Direction.UP);
    }

    private static void replaceExtensionMarkerAndPlacePillar(
        WorldGenLevel level,
        PreparedExtension extension
    ) {
        FoundationTemplateMarkerCollector.Marker marker = extension.marker();
        BlockPos markerPos = marker.pos();
        BlockState material = marker.sourceState();
        if (!validSupportMaterial(material)) {
            CargoVerseMod.LOGGER.error(
                "Foundation marker at {} has no valid full support block directly above it", markerPos);
            return;
        }
        level.setBlock(markerPos, material, WORLDGEN_FLAGS);
        if (extension.floorY().isEmpty()) {
            return;
        }
        fillColumn(level, markerPos, material, extension.floorY().getAsInt());
    }

    private static void replaceMarkerAndFillToGround(WorldGenLevel level,
                                                     BlockPos markerPos,
                                                     BlockState material,
                                                     OptionalInt floorY) {
        if (!validSupportMaterial(material)) {
            CargoVerseMod.LOGGER.error(
                "Foundation fill marker at {} has no valid full support block directly above it",
                markerPos);
            return;
        }
        level.setBlock(markerPos, material, WORLDGEN_FLAGS);
        if (floorY.isPresent()) {
            fillColumn(level, markerPos, material, floorY.getAsInt());
        }
    }

    private static void fillColumn(WorldGenLevel level,
                                   BlockPos markerPos,
                                   BlockState material,
                                   int floorY) {
        BlockPos.MutableBlockPos cursor = markerPos.mutable();
        for (int y = markerPos.getY() - 1; y > floorY; y--) {
            cursor.setY(y);
            BlockState existing = level.getBlockState(cursor);
            if (!replaceableForSupport(existing)) {
                break;
            }
            level.setBlock(cursor, material, WORLDGEN_FLAGS);
        }
    }

    private static void placeFloatingSupport(WorldGenLevel level,
                                             BoundingBox chunkBox,
                                             BlockPos center) {
        for (PrefabBlock block : FLOATING_SUPPORT_PREFAB) {
            BlockPos target = center.offset(block.dx(), block.dy(), block.dz());
            if (!chunkBox.isInside(target) || !replaceableForSupport(level.getBlockState(target))) {
                continue;
            }
            level.setBlock(target, block.state(), WORLDGEN_FLAGS);
        }
    }

    private static boolean validSupportMaterial(BlockState state) {
        return state != null
            && !state.isAir()
            && state.getFluidState().isEmpty()
            && !state.hasBlockEntity()
            && !(state.getBlock() instanceof FoundationMarkerBlock);
    }

    private static boolean replaceableForSupport(BlockState state) {
        return !state.hasBlockEntity()
            && (state.isAir() || !state.getFluidState().isEmpty() || state.canBeReplaced());
    }

    private static PrefabBlock prefab(int dx, int dy, int dz, BlockState state) {
        return new PrefabBlock(dx, dy, dz, state);
    }

    private static final class PreparedChunk {
        private static final PreparedChunk EMPTY = new PreparedChunk(List.of(), List.of());

        private final List<PreparedExtension> extensions;
        private final List<PreparedFillSpan> fillSpans;

        private PreparedChunk(List<PreparedExtension> extensions,
                              List<PreparedFillSpan> fillSpans) {
            this.extensions = List.copyOf(extensions);
            this.fillSpans = List.copyOf(fillSpans);
        }
    }

    private record PreparedExtension(FoundationTemplateMarkerCollector.Marker marker,
                                     OptionalInt floorY) {
    }

    private record PreparedInvocation(StructureStart start,
                                      BoundingBox chunkBox,
                                      PreparedChunk plan) {
        private boolean matches(StructureStart expectedStart, BoundingBox expectedBox) {
            return start == expectedStart
                && chunkBox.minX() == expectedBox.minX()
                && chunkBox.minY() == expectedBox.minY()
                && chunkBox.minZ() == expectedBox.minZ()
                && chunkBox.maxX() == expectedBox.maxX()
                && chunkBox.maxY() == expectedBox.maxY()
                && chunkBox.maxZ() == expectedBox.maxZ();
        }
    }

    private record PreparedFillSpan(FoundationFillPlanner.Span<BlockState> span,
                                    int[] floorYs) {
        private static final int NO_GROUND = Integer.MIN_VALUE;
    }

    private record PrefabBlock(int dx, int dy, int dz, BlockState state) {
    }
}
