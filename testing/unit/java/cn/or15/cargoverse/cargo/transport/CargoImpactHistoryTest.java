package cn.or15.cargoverse.cargo.transport;

import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.item.*;
import cn.or15.cargoverse.cargo.transport.model.*;
import cn.or15.cargoverse.trade.CargoClass;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class CargoImpactHistoryTest {
    private static CargoContainerInstance asset() {
        var original=(ItemCargoLoad)CargoTestFixtures.load(10,0).content();
        var properties=new TransportProperties(null,null,new TransportProperties.Impact(2,1),null,null,null,null,null);
        var rules=new ItemTransportProfile(ResourceLocation.parse("test:history"),CargoClass.RAW_RESOURCE,1,List.of(),1,
            ItemAdmissionPolicy.STANDARD,ResourceLocation.parse("cargoverse:decal_raw_resource"),properties).snapshot().withStackSize(1);
        var content=new ItemCargoLoad(original.payload(),rules,TransportSession.draft(properties));
        return new CargoContainerInstance(1,UUID.randomUUID(),"history","test:history",CargoContainerSnapshot.EMPTY,
            originalLoad(content),null,"active","",0,0,BlockPos.ZERO);
    }
    private static CargoLoad originalLoad(ItemCargoLoad content) {
        return new CargoLoad(content,new net.minecraft.nbt.CompoundTag(),0,"active","",0);
    }
    @Test void appendClearsHistoryWithoutResettingDamageOrReplayingTheOldSample() {
        var asset=asset();var entry=new CargoTransportMotionCache.Entry(asset);
        entry.sampler.sample(0,0,"test:body",0,0,0);
        entry.sampler.sample(10,10,"test:body",9,0,0);entry.observeHistory();
        asset=asset.recordImpactSpeed(entry.historyPeak());entry.saved(asset);
        assertEquals(9,asset.peakImpactSpeed());
        var content=(ItemCargoLoad)asset.load().content();
        var appended=asset.withLoad(originalLoad(new ItemCargoLoad(new ItemCargoPayload(content.identity(),12),content.transport(),content.session())));
        entry.saved(appended);
        assertEquals(0,entry.historyPeak());assertEquals(0,appended.peakImpactSpeed());
        assertEquals(1,entry.sampler.eventSequence());assertEquals(9,entry.sampler.peak());assertTrue(entry.sampler.active());
        entry.sampler.sample(20,20,"test:body",8,0,0);entry.observeHistory();
        assertEquals(1,entry.historyPeak()); // Fresh 1 m/s change, not the pre-loading 9 m/s.
        entry.sampler.sample(30,30,"test:body",2,0,0);entry.observeHistory();
        entry.sampler.sample(40,40,"test:body",3,0,0);entry.observeHistory();
        assertEquals(6,entry.historyPeak());
        var proposal=appended.recordImpactSpeed(entry.historyPeak());
        assertEquals(0,appended.peakImpactSpeed());assertEquals(6,proposal.peakImpactSpeed());
        assertEquals(6,appended.recordImpactSpeed(entry.historyPeak()).peakImpactSpeed()); // Retrying an uncommitted proposal preserves the peak.
    }
}
