package cn.or15.cargoverse.cargo;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.UUID;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import static org.junit.jupiter.api.Assertions.*;

class CargoInspectionTest {
    @Test void rejectedHudQueriesDoNotStarveTheNextAcceptedTarget() {
        var gate=new CargoInspectionQueryGate();
        assertTrue(gate.acquire(100));
        assertFalse(gate.acquire(100));
        assertFalse(gate.acquire(101));
        assertTrue(gate.acquire(102));
        assertFalse(gate.acquire(103));
        assertTrue(gate.acquire(104));
        assertTrue(gate.acquire(0)); // World time reset does not lock out inspection.
    }
    @Test void destructionHoldUsesServerTimeAndConsumesEveryAttempt() {
        var hold=new CargoInspectionHold();
        var token=hold.begin(10,"cargo A");
        assertFalse(hold.consume(token,3_000_000_009L,"cargo A"));
        assertFalse(hold.consume(token,4_000_000_000L,"cargo A"));
        token=hold.begin(10,"cargo A");
        assertTrue(hold.consume(token,3_000_000_010L,"cargo A"));
        assertFalse(hold.consume(token,3_000_000_011L,"cargo A"));
    }
    @Test void releaseExpiryChangedCargoAndWrongTokenCannotDestroyCargo() {
        var hold=new CargoInspectionHold();
        var token=hold.begin(100,"cargo A");
        hold.cancel();
        assertFalse(hold.consume(token,4_000_000_000L,"cargo A"));
        token=hold.begin(0,"cargo A");
        assertFalse(hold.consume(token,3_000_000_000L,"cargo B"));
        token=hold.begin(0,"cargo A");
        assertFalse(hold.consume(token,15_000_000_001L,"cargo A"));
        hold.begin(0,"cargo A");
        assertFalse(hold.consume(UUID.randomUUID(),3_000_000_000L,"cargo A"));
        token=hold.begin(5,"cargo A");
        assertFalse(hold.consume(token,4,"cargo A"));
    }
    @Test void onlyTheOwnerCanClearResolvedActiveCargo() {
        var asset=CargoContainerSavedDataTest.loaded(42);
        assertTrue(CargoInspectionService.clearable(asset.ownerId(),asset));
        assertFalse(CargoInspectionService.clearable(UUID.randomUUID(),asset));
        assertFalse(CargoInspectionService.clearable(asset.ownerId(),asset.withLoad(CargoLoad.EMPTY)));
        assertFalse(CargoInspectionService.clearable(asset.ownerId(),asset.withStatus("invalid","test")));
    }
    @Test void inspectionSnapshotRoundTripsWithoutNativeCargoOrTransportRules() {
        var view=new CargoInspectionView(42,"Box","Stone","minecraft:stone","12","Owner","100 VB","45 Kpg",5,true,
            List.of(new CargoInspectionView.Entry("cargoverse:sealing","Description","")),
            List.of(new CargoInspectionView.Entry("transport.cargoverse.factor.temperature","20 °C","transport.cargoverse.risk.safe")));
        var b=new FriendlyByteBuf(Unpooled.buffer());
        try{view.write(b);assertEquals(view,CargoInspectionView.read(b));assertEquals(0,b.readableBytes());}
        finally{b.release();}
    }
    @Test void malformedRowCountsAreRejectedRatherThanTruncated() {
        var b=new FriendlyByteBuf(Unpooled.buffer());
        try {
            b.writeVarLong(42);for(int i=0;i<8;i++)b.writeUtf("");
            b.writeVarLong(0);b.writeBoolean(false);b.writeVarInt(33);
            assertThrows(IllegalArgumentException.class,()->CargoInspectionView.read(b));
        } finally{b.release();}
    }
    @Test void transportLossSurvivesUnloadCopiesAndPersistenceButLoadingResetsIt() {
        var asset=CargoContainerSavedDataTest.loaded(42).withTransportLoss(12);
        assertEquals(12,asset.withStatusSince(1).transportLoss());
        assertEquals(12,asset.withContainer(asset.container()).transportLoss());
        assertEquals(12,asset.withPhysical(asset.physical()).transportLoss());
        var empty=asset.withLoad(CargoLoad.EMPTY);
        assertEquals(12,empty.transportLoss());
        assertEquals(0,empty.withLoad(asset.load()).transportLoss());
        var restored=CargoContainerInstanceCodec.decode(CargoContainerInstanceCodec.encode(empty),net.minecraft.core.RegistryAccess.EMPTY);
        assertEquals(12,restored.transportLoss());
    }
}
