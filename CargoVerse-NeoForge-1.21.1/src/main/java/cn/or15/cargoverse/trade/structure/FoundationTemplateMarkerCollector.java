package cn.or15.cargoverse.trade.structure;

import cn.or15.cargoverse.block.FoundationMarkerBlock;
import cn.or15.cargoverse.mixin.minecraft.ListPoolElementAccessor;
import cn.or15.cargoverse.mixin.minecraft.SinglePoolElementAccessor;
import cn.or15.cargoverse.mixin.minecraft.StructureTemplateAccessor;
import cn.or15.cargoverse.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pools.ListPoolElement;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Compiles foundation markers from templates, then transforms only the markers
 * that belong to the structure chunk currently being placed.
 */
final class FoundationTemplateMarkerCollector {
    private static final Map<StructureTemplate.Palette, List<RelativeMarker>> PALETTE_CACHE =
        Collections.synchronizedMap(new WeakHashMap<>());

    private FoundationTemplateMarkerCollector() {
    }

    static Markers collectInChunk(StructureStart start,
                                  MinecraftServer server,
                                  BoundingBox chunkBox) {
        StructureTemplateManager manager = server.getStructureManager();
        Map<BlockPos, Marker> placedMarkers = new LinkedHashMap<>();
        for (StructurePiece piece : start.getPieces()) {
            if (!piece.getBoundingBox().intersects(chunkBox)) {
                continue;
            }
            if (piece instanceof PoolElementStructurePiece poolPiece) {
                appendPoolElement(poolPiece.getElement(), manager, poolPiece.getPosition(),
                    poolPiece.getRotation(), chunkBox, placedMarkers);
            } else if (piece instanceof TemplateStructurePiece templatePiece) {
                appendTemplate(templatePiece.template(), templatePiece.placeSettings().copy(),
                    templatePiece.templatePosition(), chunkBox, placedMarkers);
            }
        }

        List<Marker> extensions = new ArrayList<>();
        List<Marker> fills = new ArrayList<>();
        for (Marker marker : placedMarkers.values()) {
            if (marker.kind() == MarkerKind.EXTENSION) {
                extensions.add(marker);
            } else {
                fills.add(marker);
            }
        }
        return new Markers(List.copyOf(extensions), List.copyOf(fills));
    }

    private static void appendPoolElement(StructurePoolElement element,
                                          StructureTemplateManager manager,
                                          BlockPos origin,
                                          Rotation rotation,
                                          BoundingBox chunkBox,
                                          Map<BlockPos, Marker> output) {
        if (element instanceof SinglePoolElement single) {
            StructureTemplate template = ((SinglePoolElementAccessor) (Object) single)
                .cargoverse$template()
                .map(manager::getOrCreate, value -> value);
            appendTemplate(template, new StructurePlaceSettings().setRotation(rotation), origin,
                chunkBox, output);
            return;
        }
        if (element instanceof ListPoolElement list) {
            for (StructurePoolElement child : ((ListPoolElementAccessor) (Object) list)
                .cargoverse$elements()) {
                appendPoolElement(child, manager, origin, rotation, chunkBox, output);
            }
        }
    }

    private static void appendTemplate(StructureTemplate template,
                                       StructurePlaceSettings settings,
                                       BlockPos origin,
                                       BoundingBox chunkBox,
                                       Map<BlockPos, Marker> output) {
        List<StructureTemplate.Palette> palettes = ((StructureTemplateAccessor) (Object) template)
            .cargoverse$palettes();
        if (palettes.isEmpty()) {
            return;
        }
        StructureTemplate.Palette palette = settings.getRandomPalette(palettes, origin);
        for (RelativeMarker marker : compilePalette(palette)) {
            BlockPos transformed = StructureTemplate.calculateRelativePosition(settings, marker.pos())
                .offset(origin);
            if (!chunkBox.isInside(transformed)) {
                continue;
            }
            BlockState material = marker.sourceState() == null
                ? null
                : marker.sourceState().mirror(settings.getMirror()).rotate(settings.getRotation());
            output.put(transformed, new Marker(transformed, marker.kind(), material));
        }
    }

    private static List<RelativeMarker> compilePalette(StructureTemplate.Palette palette) {
        synchronized (PALETTE_CACHE) {
            return PALETTE_CACHE.computeIfAbsent(palette,
                FoundationTemplateMarkerCollector::readMarkers);
        }
    }

    private static List<RelativeMarker> readMarkers(StructureTemplate.Palette palette) {
        Map<BlockPos, BlockState> states = new LinkedHashMap<>();
        for (StructureTemplate.StructureBlockInfo info : palette.blocks()) {
            states.put(info.pos(), info.state());
        }

        List<RelativeMarker> markers = new ArrayList<>();
        for (Map.Entry<BlockPos, BlockState> entry : states.entrySet()) {
            MarkerKind kind = markerKind(entry.getValue());
            if (kind == null
                || entry.getValue().getValue(FoundationMarkerBlock.FACING) != Direction.DOWN) {
                continue;
            }
            BlockPos pos = entry.getKey();
            markers.add(new RelativeMarker(pos, kind, states.get(pos.above())));
        }
        return List.copyOf(markers);
    }

    private static MarkerKind markerKind(BlockState state) {
        if (state.is(ModBlocks.FOUNDATION_EXTENSION_MARKER.get())) {
            return MarkerKind.EXTENSION;
        }
        if (state.is(ModBlocks.FOUNDATION_FILL_MARKER.get())) {
            return MarkerKind.FILL;
        }
        return null;
    }

    record Markers(List<Marker> extensions, List<Marker> fills) {
        boolean isEmpty() {
            return extensions.isEmpty() && fills.isEmpty();
        }
    }

    record Marker(BlockPos pos, MarkerKind kind, BlockState sourceState) {
    }

    enum MarkerKind {
        EXTENSION,
        FILL
    }

    private record RelativeMarker(BlockPos pos, MarkerKind kind, BlockState sourceState) {
    }
}
