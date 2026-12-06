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
        for (int version = 1; version < CargoContainerInstanceCodec.FORMAT_VERSION; version++) {
            var tag=CargoContainerInstanceCodec.encode(loaded(1)); tag.putInt("FormatVersion",version);
            assertNull(CargoContainerInstanceCodec.decode(tag,null));
        }
        var old=new CompoundTag(); old.putInt("DataVersion",5);
        assertThrows(IllegalArgumentException.class, () -> CargoContainerSavedData.load(old, null));
    }
    @Test void unreadableAssetCannotDisappearFromAnOtherwiseCurrentLedger() {
        var data = new CargoContainerSavedData();
        data.put(loaded(41));
        var saved = data.save(new CompoundTag(), null);
        saved.getList("Containers", Tag.TAG_COMPOUND).getCompound(0).putInt("FormatVersion", 13);
        assertThrows(IllegalArgumentException.class, () -> CargoContainerSavedData.load(saved, null));
    }
    @Test void recoveringOneLivingIntentRotatesPastBlockedEntries() {
        var data = new CargoContainerSavedData();
        var first = UUID.randomUUID();
        var second = UUID.randomUUID();
        for (var token : List.of(first, second)) {
            var intent = new CompoundTag();
            intent.putUUID("Token", token);
            data.beginLivingRelease(token, intent);
        }
        assertEquals(Set.of(first), data.livingReleases(1).keySet());
        assertEquals(Set.of(second), data.livingReleases(1).keySet());
        data.completeLivingRelease(second);
        assertEquals(Set.of(first), data.livingReleases(1).keySet());
    }

    @Test void invalidLoadIndexTracksReplacementRemovalAndReload() {
        var data = new CargoContainerSavedData();
        var valid = loaded(1);
        var invalid = valid.withLoad(valid.load().withStatus("invalid", "test"));
        data.put(valid);
        assertTrue(data.invalid().isEmpty());
        data.put(invalid);
        data.put(loaded(2));
        assertEquals(List.of(invalid), data.invalid());
        var saved = data.save(new CompoundTag(), null);
        var rows = saved.getList("Containers", Tag.TAG_COMPOUND);
        // An unresolved load is quarantined by the current codec. The normal equipment
        // test fixture deliberately strips loads, so exercise the actual decoder here.
        rows.getCompound(0).put("Load", new CompoundTag());
        rows.getCompound(1).remove("Load");
        var restored = CargoContainerSavedData.load(saved, null);
        assertEquals(List.of(1L), restored.invalid().stream().map(CargoContainerInstance::containerId).toList());
        restored.put(valid);
        assertTrue(restored.invalid().isEmpty());
        restored.put(invalid);
        restored.remove(1);
        assertTrue(restored.invalid().isEmpty());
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
    @Test void numericalRuleChangesRescheduleButStateAndQuantityWritesDoNotReindexOwners() {
        var data=new CargoContainerSavedData(); var base=loaded(1); data.put(base); data.put(loaded(2));
        var original=(cn.or15.cargoverse.cargo.item.ItemCargoLoad)base.load().content();
        var water=new cn.or15.cargoverse.cargo.transport.model.TransportProperties(null,null,null,
            new cn.or15.cargoverse.cargo.transport.model.TransportProperties.Loss(0,20,1),null,null,null,null);
        var profile=new cn.or15.cargoverse.cargo.transport.ItemTransportProfile(
            original.transport().profileId(),original.transport().cargoClass(),2,List.of(),3,
            cn.or15.cargoverse.cargo.transport.ItemAdmissionPolicy.STANDARD,original.transport().decal(),water);
        var content=new cn.or15.cargoverse.cargo.item.ItemCargoLoad(original.payload(),profile.snapshot().withStackSize(1),
            cn.or15.cargoverse.cargo.transport.model.TransportSession.draft(water));
        long before=data.transportScheduleVersion();
        var tracked=base.withLoad(base.load().withContent(content)); data.put(tracked);
        assertTrue(data.transportScheduleVersion()>before);
        assertEquals(List.of(1L),data.scheduledTransports().stream().map(CargoContainerInstance::containerId).toList());
        long scheduled=data.transportScheduleVersion();
        data.put(tracked.withLoad(CargoLoadMutation.remove(tracked.load(),1)));
        assertEquals(scheduled,data.transportScheduleVersion());
        assertEquals(List.of(1L,2L),data.ownedBy(OWNER).stream().map(CargoContainerInstance::containerId).toList());
    }
    static CargoContainerInstance loaded(long id) {
        var equipment=new CargoContainerSnapshot("Atlas M","Container","cargoverse:cargo/aui/atlas/aui_atlas_sd_m","cargoverse:aui",
            "M",2,22,45,List.of("solid"),List.of(new CargoClassCapacitySnapshot("solid",28)),"cargoverse:void_byte",800);
        var physical=new CargoPhysicalState("minecraft:overworld","sable","00000000-0000-0000-0000-000000000001",5,
            equipment.templateId(),new BlockPos(1,2,3),5,4,7,100);
        return new CargoContainerInstance(id,OWNER,"runtime","cargoverse:aui/atlas_sd_m",equipment,CargoTestFixtures.load(12,240),physical,
            "active","",1000,0,new BlockPos(9,9,9));
    }
}
