package cn.or15.cargoverse.trade.visual;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CargoDroneFlightTest {
    @Test void deliveryDropsTheBoxThenReturnsEmptyAndExpires() {
        var dock=new Vec3(0,1,0);var target=new Vec3(12,4,6);
        var flight=new CargoDroneFlight(100,target,false);
        assertEquals(dock,flight.sample(dock,100).drone());
        assertTrue(flight.sample(dock,120).boxVisible());
        assertEquals(target.add(0,2,0),flight.sample(dock,170).drone());
        assertTrue(flight.sample(dock,185).box().y < flight.sample(dock,175).box().y);
        assertFalse(flight.sample(dock,190).boxVisible());
        assertTrue(flight.sample(dock,250).drone().distanceTo(dock) < flight.sample(dock,210).drone().distanceTo(dock));
        assertFalse(flight.active(270));assertEquals(dock,flight.sample(dock,270).drone());
        assertEquals(flight,CargoDroneFlight.read(flight.write()));
    }

    @Test void collectionApproachesEmptyAndBringsTheBoxBackAlongTheSameRoute() {
        var dock=Vec3.ZERO;var flight=new CargoDroneFlight(0,new Vec3(10,2,10),true);
        assertFalse(flight.sample(dock,40).boxVisible());
        assertTrue(flight.sample(dock,75).boxVisible());
        assertTrue(flight.sample(dock,85).box().y > flight.sample(dock,75).box().y);
        var returning=flight.sample(dock,120);
        assertEquals(returning.drone(),returning.box());
        assertFalse(flight.sample(dock,170).boxVisible());
        assertFalse(flight.active(-1));
    }

    @Test void theSecondCollectorWaitsAndStillReturnsAfterTheFirstOneHasLanded() {
        var first=new CargoDroneFlight(100,new Vec3(10,2,10),true);
        var second=first.delayed(CargoDroneFlight.COLLECTION_STAGGER_TICKS);
        assertFalse(second.active(120));
        assertTrue(first.active(120));
        assertFalse(first.active(280));
        assertTrue(second.active(280));
        assertFalse(second.sample(Vec3.ZERO,second.startedTick()+CargoDroneFlight.DURATION).boxVisible());
        assertEquals(first.target(),second.target());
        assertSame(CargoDroneFlight.IDLE,CargoDroneFlight.IDLE.delayed(32));
    }

    @Test void missingOrNonfiniteReceiptsCannotCreateAPersistentFlight() {
        assertEquals(CargoDroneFlight.IDLE,CargoDroneFlight.read(new CompoundTag()));
        var tag=new CargoDroneFlight(10,Vec3.ZERO,false).write();tag.putDouble("X",Double.NaN);
        assertEquals(CargoDroneFlight.IDLE,CargoDroneFlight.read(tag));
        assertThrows(IllegalArgumentException.class,()->new CargoDroneFlight(0,new Vec3(Double.POSITIVE_INFINITY,0,0),false));
    }

    @Test void rearmingWaitsForTheWholeSequenceAndOpensAtTheExactEndTick() {
        var delivery=new CargoDroneFlight(100,Vec3.ZERO,false);
        var collection=new CargoDroneFlight(100,Vec3.ZERO,true);
        assertTrue(delivery.playing(269,1));assertFalse(delivery.playing(270,1));
        assertTrue(collection.playing(270,2));assertTrue(collection.playing(301,2));
        assertFalse(collection.playing(302,2));
        assertFalse(CargoDroneFlight.IDLE.playing(100,1));
        // Dock count, not trade direction, controls when the new layouts can rearm.
        assertFalse(collection.playing(270,1));
        assertTrue(delivery.playing(301,2));
        assertFalse(delivery.playing(302,2));
    }
}
