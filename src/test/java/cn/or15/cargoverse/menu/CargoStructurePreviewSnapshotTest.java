package cn.or15.cargoverse.menu;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CargoStructurePreviewSnapshotTest {
    @Test
    void nbtRoundTripPreservesClientPreviewGeometry() {
        CargoStructurePreviewSnapshot snapshot =
            new CargoStructurePreviewSnapshot(5, 3, 2, 22.5D, List.of(
                new CargoStructurePreviewSnapshot.PreviewBlock(1, 2, 0, 17),
                new CargoStructurePreviewSnapshot.PreviewBlock(4, 0, 1, 29)));

        CompoundTag tag = snapshot.saveToTag();

        assertEquals(snapshot,
            CargoStructurePreviewSnapshot.readFromTag(tag));
    }
}
