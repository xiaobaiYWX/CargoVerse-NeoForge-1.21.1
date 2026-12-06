package cn.or15.cargoverse.client.preview;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import cn.or15.cargoverse.worldui.preview.PreviewBlockAccess;
import com.google.common.collect.MapMaker;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.RenderTypeHelper;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Shared CPU-side combined meshes: no block-model dispatch on the steady-state normal-model path. */
public final class CargoPreviewMeshes {
    private static final long IDLE_NANOS = 10_000_000_000L;
    private static final long MAX_BYTES = 128L * 1024 * 1024;
    private static final Map<CargoStructurePreviewSnapshot, Build> ALIASES = new MapMaker().weakKeys().makeMap();
    private static final Map<GeometryKey, Build> MESHES = new LinkedHashMap<>(16, 0.75F, true);
    private static final PreviewBuildQueue QUEUE = new PreviewBuildQueue();
    private static long bytes;

    private CargoPreviewMeshes() {}

    public static void render(CargoStructurePreviewSnapshot snapshot, PoseStack poses,
                               MultiBufferSource buffers, int light, int overlay) {
        render(snapshot,poses,buffers,light,overlay,0xFFFFFFFF,false);
    }
    /** Builder workpieces share cached geometry and tint only at submission. */
    public static void render(CargoStructurePreviewSnapshot snapshot,PoseStack poses,MultiBufferSource buffers,int light,int overlay,int tint,boolean hologram) {
        if (snapshot.isEmpty()) return;
        Build build = ALIASES.get(snapshot);
        if (build == null || build.cancelled) {
            var key = new GeometryKey(snapshot);
            build = MESHES.get(key);
            if (build == null) {
                build = new Build(key);
                MESHES.put(key, build);
                QUEUE.add(build);
            }
            ALIASES.put(snapshot, build);
        }
        build.lastAccess = System.nanoTime();
        if (!build.complete || build.cancelled) return; // Never show a partially built structure.
        for (var layer : build.layers.entrySet()) layer.getValue().render(poses.last(), buffers.getBuffer(hologram?RenderType.entityTranslucent(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS):layer.getKey()), light, overlay,tint);
        // Custom item/block-entity renderers are intentionally not frozen into an invalid static mesh.
        for (var block : hologram?java.util.List.<CargoStructurePreviewSnapshot.PreviewBlock>of():build.special) {
            poses.pushPose();
            try {
                poses.translate(block.x(), block.y(), block.z());
                Minecraft.getInstance().getBlockRenderer().renderSingleBlock(Block.stateById(block.stateId()),
                    poses, buffers, light, overlay, ModelData.EMPTY, null);
            } finally { poses.popPose(); }
        }
    }

    public static void tick() {
        prune(System.nanoTime());
        QUEUE.pump(512, 3_000_000L, System::nanoTime);
    }

    private static void prune(long now) {
        var entries = MESHES.values().iterator();
        while (entries.hasNext()) {
            Build build = entries.next();
            if (now - build.lastAccess >= IDLE_NANOS) {
                build.cancel();
                entries.remove();
            }
        }
    }

    public static void clear() {
        for (Build build : MESHES.values()) build.cancel();
        MESHES.clear(); ALIASES.clear(); QUEUE.clear(); bytes = 0;
    }

    static int queuedBuilds() { return QUEUE.size(); }
    static int cachedMeshes() { return MESHES.size(); }

    /** A precomputed hash is used only on first sight of a snapshot; mass is not geometry. */
    static final class GeometryKey {
        final List<CargoStructurePreviewSnapshot.PreviewBlock> blocks;
        final int height;
        private final int hash;
        GeometryKey(CargoStructurePreviewSnapshot snapshot) {
            blocks = snapshot.blocks(); height = snapshot.sizeY(); hash = 31 * height + blocks.hashCode();
        }
        @Override public int hashCode() { return hash; }
        @Override public boolean equals(Object other) {
            return other instanceof GeometryKey key && hash == key.hash && height == key.height && blocks.equals(key.blocks);
        }
    }

    private static final class Build implements PreviewBuildQueue.Task {
        final GeometryKey key;
        final Map<RenderType, PreviewVertexBuffer> layers = new LinkedHashMap<>();
        final List<CargoStructurePreviewSnapshot.PreviewBlock> special = new ArrayList<>();
        final PoseStack poses = new PoseStack();
        final RandomSource random = RandomSource.create(42);
        PreviewBlockAccess neighbors;
        int index, baked;
        long lastAccess = System.nanoTime(), allocation;
        boolean complete, cancelled;

        Build(GeometryKey key) { this.key = key; neighbors = new PreviewBlockAccess(key.height); }

        @Override public boolean step() {
            if (cancelled || complete) return true;
            try {
                if (index < key.blocks.size()) {
                    int end = Math.min(index + 32, key.blocks.size());
                    while (index < end) neighbors.add(key.blocks.get(index++));
                    return false;
                }
                bake(key.blocks.get(baked++));
                long used = 0;
                for (var buffer : layers.values()) used += buffer.bytes();
                bytes += used - allocation;
                allocation = used;
                if (bytes > MAX_BYTES) throw new IllegalStateException("Preview mesh cache memory limit exceeded");
                if (baked == key.blocks.size()) {
                    for (var buffer : layers.values()) buffer.seal();
                    complete = true;
                    neighbors = null;
                    return true;
                }
                return false;
            } catch (RuntimeException failure) {
                CargoVerseMod.LOGGER.warn("Cannot build complete preview mesh: {}", failure.toString());
                // Keep the failed entry until idle/reload, preventing a rebuild/error loop every frame.
                bytes -= allocation; allocation = 0; layers.clear(); special.clear(); neighbors = null;
                complete = true;
                return true;
            }
        }

        void cancel() {
            cancelled = true; bytes -= allocation; allocation = 0;
            layers.clear(); special.clear(); neighbors = null;
        }

        private void bake(CargoStructurePreviewSnapshot.PreviewBlock block) {
            BlockState state = Block.stateById(block.stateId());
            if (state.isAir() || state.getRenderShape() == RenderShape.INVISIBLE) return;
            if (state.getRenderShape() != RenderShape.MODEL) { special.add(block); return; }
            var minecraft = Minecraft.getInstance();
            BakedModel model = minecraft.getBlockRenderer().getBlockModel(state);
            BlockPos pos = new BlockPos(block.x(), block.y(), block.z());
            poses.pushPose();
            try {
                poses.translate(block.x(), block.y(), block.z());
                random.setSeed(42);
                for (RenderType layer : model.getRenderTypes(state, random, ModelData.EMPTY)) {
                    var output = layers.computeIfAbsent(RenderTypeHelper.getEntityRenderType(layer, false), ignored -> new PreviewVertexBuffer());
                    for (Direction face : Direction.values()) {
                        if (!neighbors.visible(state, pos, face)) continue;
                        random.setSeed(42);
                        emit(model.getQuads(state, face, random, ModelData.EMPTY, layer), state, output);
                    }
                    random.setSeed(42);
                    emit(model.getQuads(state, null, random, ModelData.EMPTY, layer), state, output);
                }
            } finally { poses.popPose(); }
        }

        private void emit(List<BakedQuad> quads, BlockState state, PreviewVertexBuffer output) {
            for (BakedQuad quad : quads) {
                int color = quad.isTinted() ? Minecraft.getInstance().getBlockColors().getColor(state, null, null, quad.getTintIndex()) : 0xFFFFFF;
                output.putBulkData(poses.last(), quad, (color >> 16 & 255) / 255f,
                    (color >> 8 & 255) / 255f, (color & 255) / 255f, 1f, 0, 0);
            }
        }
    }
}
