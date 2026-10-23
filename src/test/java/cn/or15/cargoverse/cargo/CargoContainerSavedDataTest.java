package cn.or15.cargoverse.cargo;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class CargoContainerSavedDataTest {
    private static final UUID OWNER=UUID.fromString("11111111-2222-3333-4444-555555555555");
    @Test void savedContentHasNoAbstractSnapshotOrIntegrity() {
        var raw=CargoContainerInstanceCodec.encode(loaded(7)).getCompound("Load");
        assertTrue(raw.contains("Content")); assertEquals("solid", raw.getCompound("Content").getString("Type"));
        assertFalse(raw.contains("Items")); assertFalse(raw.contains("Good")); assertFalse(raw.contains("Integrity"));
    }
    @Test void oldAbstractFormatIsNotMigrated() {
        for(int version:new int[]{1,2,3,4,5,6,7,8,9}) {
            var tag=CargoContainerInstanceCodec.encode(loaded(1)); tag.putInt("FormatVersion",version);
            assertNull(CargoContainerInstanceCodec.decode(tag,null));
        }
        var old=new CompoundTag(); old.putInt("DataVersion",4);
        assertTrue(CargoContainerSavedData.load(old,null).all().isEmpty());
    }
    @Test void physicalRefreshQueueRemainsFairAfterRestart() {
        var data=new CargoContainerSavedData();
        for(long id:new long[]{41,42,43}) { data.put(loaded(id)); data.queuePhysicalRefresh(id); }
        assertEquals(List.of(41L,42L),data.pollPendingPhysicalRefreshes(2));
        assertEquals(List.of(43L,41L),data.pollPendingPhysicalRefreshes(2));
        data.completePhysicalRefresh(41); data.remove(42);
        var restored=CargoTestFixtures.roundTripEquipment(data);
        assertEquals(List.of(43L),restored.pollPendingPhysicalRefreshes(10));
    }
    static CargoContainerInstance loaded(long id) {
        var equipment=new CargoContainerSnapshot("Atlas M","Container","cargoverse:cargo/aui/atlas/aui_atlas_sd_m","cargoverse:aui",
            "M",2,22,45,List.of("raw_resource"),List.of(new CargoClassCapacitySnapshot("raw_resource",28)),"cargoverse:void_byte",800);
        var physical=new CargoPhysicalState("minecraft:overworld","sable","00000000-0000-0000-0000-000000000001",5,
            equipment.templateId(),new BlockPos(1,2,3),5,4,7,100);
        return new CargoContainerInstance(id,OWNER,"runtime","cargoverse:aui/atlas_sd_m",equipment,CargoTestFixtures.load(12,240),physical,
            "active","",1000,0,new BlockPos(9,9,9));
    }
}
