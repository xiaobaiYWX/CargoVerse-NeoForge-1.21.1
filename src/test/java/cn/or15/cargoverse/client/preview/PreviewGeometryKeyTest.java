package cn.or15.cargoverse.client.preview;

import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import static org.junit.jupiter.api.Assertions.*;

class PreviewGeometryKeyTest {
    @AfterEach void clear() { CargoPreviewMeshes.clear(); }

    @Test
    void denseRequestsShareOneJobAndReloadCancelsOldGeometry() {
        var blocks = List.of(new CargoStructurePreviewSnapshot.PreviewBlock(1, 2, 0, 17));
        var snapshot = new CargoStructurePreviewSnapshot(3, 3, 3, 1, blocks);
        var otherHost = new CargoStructurePreviewSnapshot(3, 3, 3, 999, List.copyOf(blocks));
        var poses = new com.mojang.blaze3d.vertex.PoseStack();
        net.minecraft.client.renderer.MultiBufferSource unusedBuffers = type -> { throw new AssertionError("Pending geometry was drawn"); };
        for (int i = 0; i < 1024; i++) {
            CargoPreviewMeshes.render(snapshot, poses, unusedBuffers, i, i);
            CargoPreviewMeshes.render(otherHost, poses, unusedBuffers, i, i);
        }
        assertEquals(1, CargoPreviewMeshes.queuedBuilds());
        assertEquals(1, CargoPreviewMeshes.cachedMeshes());
        cn.or15.cargoverse.client.worldui.WorldUiCacheLifecycle.RELOAD_LISTENER.onResourceManagerReload(null);
        assertEquals(0, CargoPreviewMeshes.queuedBuilds());
        assertEquals(0, CargoPreviewMeshes.cachedMeshes());
        CargoPreviewMeshes.render(snapshot, poses, unusedBuffers, 0, 0);
        assertEquals(1, CargoPreviewMeshes.queuedBuilds());
    }

    @Test
    void identicalGeometrySharesAMeshRegardlessOfMassOrDisplayHost() {
        var blocks = List.of(new CargoStructurePreviewSnapshot.PreviewBlock(1, 2, 0, 17));
        var key = new CargoPreviewMeshes.GeometryKey(new CargoStructurePreviewSnapshot(3, 3, 3, 1, blocks));
        var same = new CargoPreviewMeshes.GeometryKey(new CargoStructurePreviewSnapshot(3, 3, 3, 999, List.copyOf(blocks)));
        assertEquals(key, same); assertEquals(key.hashCode(), same.hashCode());
        assertNotEquals(key, new CargoPreviewMeshes.GeometryKey(new CargoStructurePreviewSnapshot(3, 3, 3, 1,
            List.of(new CargoStructurePreviewSnapshot.PreviewBlock(1, 2, 0, 18)))));
    }
}
