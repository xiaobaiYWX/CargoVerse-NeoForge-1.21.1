package cn.or15.cargoverse.cargo;

import org.junit.jupiter.api.BeforeAll;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.locale.Language;
import net.minecraft.util.FormattedCharSequence;
import cn.or15.cargoverse.cargo.content.CargoKind;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.UUID;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import static org.junit.jupiter.api.Assertions.*;

class CargoInspectionTest {
    @BeforeAll
    static void bootstrap() { CargoTestFixtures.bootstrapNameCodec(); }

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
        assertTrue(CargoInfoAccess.canClear(asset.ownerId(),asset));
        assertFalse(CargoInfoAccess.canClear(UUID.randomUUID(),asset));
        assertFalse(CargoInfoAccess.canClear(asset.ownerId(),asset.withLoad(CargoLoad.EMPTY)));
        assertFalse(CargoInfoAccess.canClear(asset.ownerId(),asset.withStatus("invalid","test")));
    }
    @Test void inspectionSnapshotRoundTripsWithoutNativeCargoOrTransportRules() {
        var view=new CargoInspectionView(42,"Box",Component.translatable("block.minecraft.stone"),"minecraft:stone","12","Owner",
            new CargoInspectionView.RemainingSpace(CargoKind.SOLID,16),"45 Kpg",5,true,
            List.of(CargoInspectionView.Entry.ability("cargoverse:sealing","description.test",List.of("2","param"),"icon.test")),
            List.of(new CargoInspectionView.Entry("transport.cargoverse.property.heat_sensitive","20 TU","transport.cargoverse.risk.safe",
                new CargoInspectionGauge(CargoInspectionGauge.Kind.TEMPERATURE,-20,60,5.0,30.0,20.0,"TU")),
                new CargoInspectionView.Entry("transport.cargoverse.property.keep_dry","---","transport.cargoverse.risk.unknown",
                    new CargoInspectionGauge(CargoInspectionGauge.Kind.HUMIDITY,0,100,20.0,70.0,null,"%"))));
        var b=new FriendlyByteBuf(Unpooled.buffer());
        var previousLanguage = Language.getInstance();
        try {
            view.write(b);
            var restored = CargoInspectionView.read(b);
            assertEquals(view, restored);
            assertEquals(0, b.readableBytes());
            Language.inject(stoneLanguage("Stone"));
            assertEquals("Stone", restored.cargoName().getString());
            Language.inject(stoneLanguage("石头"));
            assertEquals("石头", restored.cargoName().getString());
        } finally {
            Language.inject(previousLanguage);
            b.release();
        }
    }

    private static Language stoneLanguage(String stone) {
        return new Language() {
            @Override public String getOrDefault(String key, String fallback) {
                return has(key) ? stone : fallback;
            }
            @Override public boolean has(String key) { return key.equals("block.minecraft.stone"); }
            @Override public boolean isDefaultRightToLeft() { return false; }
            @Override public FormattedCharSequence getVisualOrder(FormattedText text) {
                return FormattedCharSequence.EMPTY;
            }
        };
    }
    @Test void malformedRowCountsAreRejectedRatherThanTruncated() {
        var b=new FriendlyByteBuf(Unpooled.buffer());
        try {
            b.writeVarLong(42);for(int i=0;i<5;i++)b.writeUtf("");
            b.writeBoolean(false);b.writeUtf("");
            b.writeVarLong(0);b.writeBoolean(false);b.writeVarInt(33);
            assertThrows(IllegalArgumentException.class,()->CargoInspectionView.read(b));
        } finally{b.release();}
    }
    @Test void capabilityArgumentsAreBoundedAndStatusReadingsRoundTrip() {
        assertThrows(IllegalArgumentException.class,()->CargoInspectionView.Entry.ability("type","key",java.util.Collections.nCopies(17,"x"),"icon"));
        var view=new CargoInspectionView(1,"",Component.empty(),"","","",null,"",0,false,List.of(),
            List.of(new CargoInspectionView.Entry("reading","value","state",null)));
        var encoded=new FriendlyByteBuf(Unpooled.buffer());
        try { view.write(encoded); assertEquals(view,CargoInspectionView.read(encoded)); }
        finally { encoded.release(); }
        var b=new FriendlyByteBuf(Unpooled.buffer());
        try {
            b.writeVarLong(1);for(int i=0;i<5;i++)b.writeUtf("");
            b.writeBoolean(false);b.writeUtf("");
            b.writeVarLong(0);b.writeBoolean(false);b.writeVarInt(1);
            b.writeUtf("type");b.writeUtf("key");b.writeUtf("icon");b.writeBoolean(false);b.writeVarInt(17);
            assertThrows(IllegalArgumentException.class,()->CargoInspectionView.read(b));
        } finally{b.release();}
    }
    @Test void remainingItemSpaceUsesSnapshotCapacityAndClampsToZero() {
        var asset = CargoContainerSavedDataTest.loaded(42);
        assertEquals(new CargoInspectionView.RemainingSpace(CargoKind.SOLID, 16),
            CargoInspectionProjection.remainingSpace(asset));
        assertEquals(new CargoInspectionView.RemainingSpace(CargoKind.SOLID, 28),
            CargoInspectionProjection.remainingSpace(asset.withLoad(CargoLoad.EMPTY)));
        for (int count : List.of(28, 30)) {
            assertEquals(new CargoInspectionView.RemainingSpace(CargoKind.SOLID, 0),
                CargoInspectionProjection.remainingSpace(asset.withLoad(CargoTestFixtures.load(count, 0))));
        }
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
    @Test void latestDamagingImpactCanDecreaseAndSurvivesReloadUntilLoading() {
        var asset=CargoContainerSavedDataTest.loaded(42).withTransportLoss(12).recordDamagingImpact(8.5);
        assertEquals(3,asset.recordDamagingImpact(3).lastDamagingImpactSpeed());
        assertSame(asset,asset.recordDamagingImpact(Double.NaN));
        assertEquals(8.5,asset.withStatus("invalid","test").lastDamagingImpactSpeed());
        assertEquals(8.5,asset.withStatusSince(2).withContainer(asset.container()).withPhysical(asset.physical()).lastDamagingImpactSpeed());
        assertEquals(8.5,asset.withTransportLoss(15).lastDamagingImpactSpeed());
        assertEquals(8.5,asset.withThermalSettings(asset.thermalSettings()).lastDamagingImpactSpeed());
        var withdrawn=asset.withLoad(CargoLoadMutation.remove(asset.load(),1));
        assertEquals(8.5,withdrawn.lastDamagingImpactSpeed());
        var appended=withdrawn.withLoad(asset.load());
        assertEquals(0,appended.lastDamagingImpactSpeed());assertEquals(0,appended.transportLoss());
        var empty=asset.withLoad(CargoLoad.EMPTY);
        var tag=CargoContainerInstanceCodec.encode(empty);
        assertEquals(8.5,CargoContainerInstanceCodec.decode(tag,net.minecraft.core.RegistryAccess.EMPTY).lastDamagingImpactSpeed());
        tag.remove("LastDamagingImpactSpeed");
        tag.putDouble("PeakImpactSpeed",40); // An old maximum does not identify a damaging hit.
        assertEquals(0,CargoContainerInstanceCodec.decode(tag,net.minecraft.core.RegistryAccess.EMPTY).lastDamagingImpactSpeed());
        assertEquals(0,empty.withLoad(asset.load()).lastDamagingImpactSpeed());
    }
    @Test void livingHeaderRoundTripsAndLeavesConditionRowsIndependent() {
        var header=new CargoInspectionView.LivingSummary(300,900,1024,1);
        var view=new CargoInspectionView(42,"Box",Component.literal("Sheep"),"cargoverse:living/minecraft/sheep","300 mob","Owner",
            new CargoInspectionView.RemainingSpace(CargoKind.LIVING,124),"30 Kpg",0,true,List.of(),List.of(),header);
        assertEquals("Sheepx300",view.cargoLabel().getString());assertEquals("900/1024",header.slots());assertEquals("0.5",header.hearts());
        assertEquals("1",new CargoInspectionView.LivingSummary(1,3,32,2).hearts());
        var b=new FriendlyByteBuf(Unpooled.buffer());
        try{view.write(b);assertEquals(view,CargoInspectionView.read(b));assertEquals(0,b.readableBytes());assertTrue(view.readings().isEmpty());}
        finally{b.release();}
    }

}
