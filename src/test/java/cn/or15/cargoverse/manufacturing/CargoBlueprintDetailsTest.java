package cn.or15.cargoverse.manufacturing;

import static org.junit.jupiter.api.Assertions.*;

import cn.or15.cargoverse.manufacturing.builder.CargoBlueprintDetails;
import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;

import io.netty.buffer.Unpooled;

import net.minecraft.network.FriendlyByteBuf;

import org.junit.jupiter.api.Test;

import java.util.List;

class CargoBlueprintDetailsTest {
    @Test
    void roundTripPreservesBlueprintFieldsAndMaterialAmounts() {
        var details =
                new CargoBlueprintDetails(
                        "Atlas",
                        "Line1\nLine2",
                        "solid",
                        120,
                        22.5,
                        3,
                        List.of(),
                        List.of(new CargoBlueprintDetails.Material("minecraft:iron_ingot", 112)),
                        CargoStructurePreviewSnapshot.EMPTY);
        var b = new FriendlyByteBuf(Unpooled.buffer());
        try {
            details.write(b);
            var copy = CargoBlueprintDetails.read(b);
            assertEquals(details, copy);
            assertEquals(0, b.readableBytes());
        } finally {
            b.release();
        }
    }

    @Test
    void rejectsOversizedAbilityListsBeforeReadingThem() {
        var b = new FriendlyByteBuf(Unpooled.buffer());
        try {
            b.writeUtf("Atlas");
            b.writeUtf("");
            b.writeUtf("solid");
            b.writeVarInt(1);
            b.writeDouble(1);
            b.writeVarInt(1);
            b.writeVarInt(33);
            assertThrows(IllegalArgumentException.class, () -> CargoBlueprintDetails.read(b));
        } finally {
            b.release();
        }
    }
}
