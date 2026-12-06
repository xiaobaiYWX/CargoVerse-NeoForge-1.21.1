package cn.or15.cargoverse.trade;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class TradePointStructureInstanceSavedDataTest {
    @Test
    void compositeIndexTracksRegistrationAndMovedOrigins() {
        TradePointStructureInstanceSavedData data =
            new TradePointStructureInstanceSavedData();
        BlockPos first = new BlockPos(16, 80, -24);
        BlockPos moved = new BlockPos(48, 90, 12);
        data.register("instance-a", "definition-a", "cargoverse:trade_point",
            "minecraft:overworld", first);

        assertEquals("instance-a", data.find("cargoverse:trade_point",
            "minecraft:overworld", first).instanceId());

        data.register("instance-a", "definition-a", "cargoverse:trade_point",
            "minecraft:overworld", moved);
        assertNull(data.find("cargoverse:trade_point", "minecraft:overworld",
            first));
        assertEquals("instance-a", data.find("cargoverse:trade_point",
            "minecraft:overworld", moved).instanceId());
    }

    @Test
    void rebuildsCompositeIndexWhenSavedDataLoads() {
        TradePointStructureInstanceSavedData original =
            new TradePointStructureInstanceSavedData();
        BlockPos origin = new BlockPos(-32, 64, 96);
        original.register("instance-b", "definition-b", "other:station",
            "other:sky", origin);
        CompoundTag tag = original.save(new CompoundTag(), null);

        TradePointStructureInstanceSavedData restored =
            TradePointStructureInstanceSavedData.load(tag, null);
        assertEquals("instance-b", restored.find("other:station", "other:sky",
            origin).instanceId());
    }

    @Test
    void rejectsUnknownVersionsAndIncompleteSnapshotsInsteadOfReturningAnEmptyLedger() {
        CompoundTag saved = new TradePointStructureInstanceSavedData().save(new CompoundTag(), null);
        CompoundTag incomplete = saved.copy();
        incomplete.remove("Instances");
        assertThrows(IllegalArgumentException.class, () -> TradePointStructureInstanceSavedData.load(incomplete, null));
        saved.putInt("DataVersion", 999);
        assertThrows(IllegalArgumentException.class, () -> TradePointStructureInstanceSavedData.load(saved, null));
    }
}
