package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.block.TradeMapTableStructure;
import cn.or15.cargoverse.blockentity.TradeMapTableBlockEntity;
import cn.or15.cargoverse.trademap.TradeMapTableWorldPosition;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Draws one continuous, client-local live chart over a complete table structure. */
public final class TradeMapTableRenderer
    implements BlockEntityRenderer<TradeMapTableBlockEntity> {
    /** Keep block-mounted charts sharper than distant GUI overview tiles. */
    private static final int DISPLAY_LOD = 1;
    private static final int REQUEST_PRIORITY = 24;

    private final TradeMapTableOverlayRenderer overlayRenderer;

    public TradeMapTableRenderer(BlockEntityRendererProvider.Context context) {
        this.overlayRenderer = new TradeMapTableOverlayRenderer(context.getFont());
    }

    @Override
    public void render(TradeMapTableBlockEntity table, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        if (table.getLevel() == null) return;
        TradeMapTableStructure structure = table.resolveStructure().orElse(null);
        if (structure == null || !structure.controller().equals(table.getBlockPos())) return;
        TradeMapClientController controller = TradeMapClient.controller();
        TradeMapStore store = controller.store();
        if (store == null) return;

        TradeMapTableSurface surface = TradeMapTableSurface.create(structure);
        Vec3 worldCenter = TradeMapTableWorldPosition.project(
            table.getLevel(), structure.center());
        int worldSpan = structure.size() * TradeMapTile.WORLD_BLOCKS;
        double mapMinX = snapToSample(worldCenter.x - worldSpan * 0.5D);
        double mapMinZ = snapToSample(worldCenter.z - worldSpan * 0.5D);
        renderTerrain(poseStack, buffers, surface, controller.textureCache(),
            store, packedLight, packedOverlay, mapMinX, mapMinZ, worldSpan);
        this.overlayRenderer.render(poseStack, buffers, surface, controller,
            packedLight, packedOverlay, mapMinX, mapMinZ, worldSpan, worldCenter);
    }

    private static void renderTerrain(PoseStack poseStack,
                                      MultiBufferSource buffers,
                                      TradeMapTableSurface surface,
                                      TradeMapTileTextureCache textureCache,
                                      TradeMapStore store, int light, int overlay,
                                      double mapMinX, double mapMinZ,
                                      double worldSpan) {
        double mapMaxX = mapMinX + worldSpan;
        double mapMaxZ = mapMinZ + worldSpan;
        int minTileX = floorTile(mapMinX);
        int maxTileX = floorTile(Math.nextDown(mapMaxX));
        int minTileZ = floorTile(mapMinZ);
        int maxTileZ = floorTile(Math.nextDown(mapMaxZ));
        for (int tileZ = minTileZ; tileZ <= maxTileZ; tileZ++) {
            for (int tileX = minTileX; tileX <= maxTileX; tileX++) {
                double tileMinX = (double) tileX * TradeMapTile.WORLD_BLOCKS;
                double tileMinZ = (double) tileZ * TradeMapTile.WORLD_BLOCKS;
                double x0 = Math.max(mapMinX, tileMinX);
                double z0 = Math.max(mapMinZ, tileMinZ);
                double x1 = Math.min(mapMaxX,
                    tileMinX + TradeMapTile.WORLD_BLOCKS);
                double z1 = Math.min(mapMaxZ,
                    tileMinZ + TradeMapTile.WORLD_BLOCKS);
                TradeMapTileTextureCache.TextureRef texture = textureCache.texture(
                    store, tileX, tileZ, DISPLAY_LOD, REQUEST_PRIORITY);
                VertexConsumer consumer = buffers.getBuffer(
                    RenderType.entityCutoutNoCull(texture.location()));
                surface.drawQuad(poseStack, consumer, light, overlay,
                    normalized(x0, mapMinX, worldSpan),
                    normalized(z0, mapMinZ, worldSpan),
                    normalized(x1, mapMinX, worldSpan),
                    normalized(z1, mapMinZ, worldSpan), 0.0D,
                    (float) normalized(x0, tileMinX, TradeMapTile.WORLD_BLOCKS),
                    (float) normalized(z0, tileMinZ, TradeMapTile.WORLD_BLOCKS),
                    (float) normalized(x1, tileMinX, TradeMapTile.WORLD_BLOCKS),
                    (float) normalized(z1, tileMinZ, TradeMapTile.WORLD_BLOCKS));
            }
        }
    }

    @Override
    public AABB getRenderBoundingBox(TradeMapTableBlockEntity table) {
        if (table.getLevel() == null) return new AABB(table.getBlockPos());
        return table.resolveStructure()
            .filter(structure -> structure.controller().equals(table.getBlockPos()))
            .map(structure -> structure.bounds().inflate(0.05D))
            .orElseGet(() -> new AABB(table.getBlockPos()));
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    private static int floorTile(double coordinate) {
        return (int) Math.floor(coordinate / TradeMapTile.WORLD_BLOCKS);
    }

    private static double snapToSample(double coordinate) {
        return Math.floor(coordinate / TradeMapTile.SAMPLE_BLOCKS)
            * TradeMapTile.SAMPLE_BLOCKS;
    }

    private static double normalized(double value, double origin, double length) {
        return (value - origin) / length;
    }
}
