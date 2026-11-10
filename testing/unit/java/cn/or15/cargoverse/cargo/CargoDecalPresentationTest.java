package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.cargo.transport.*;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.*;
import net.minecraft.nbt.Tag;
import cn.or15.cargoverse.block.StaticDecalBlock.DecalSize;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CargoDecalPresentationTest {
    static ItemTransportSnapshot rules(String conditions) {
        var json=JsonParser.parseString("""
            {"schema_version":3,"form":"solid","unit_mass":0.1,"admission_policy":"standard",
            "decal":"cargoverse:decal_food","transport_conditions":%s}
            """.formatted(conditions)).getAsJsonObject();
        var qualified=new com.google.gson.JsonObject();
        json.getAsJsonObject("transport_conditions").entrySet().forEach(e->qualified.add("cargoverse:"+e.getKey(),e.getValue()));
        json.add("transport_conditions",qualified);
        return ItemPropertyDefinition.fromJson(ResourceLocation.parse("minecraft:solid/apple"),json).snapshot();
    }
    @Test void independentBoundsAndMoreThanFiveConditionsNeverReadMergedGuiLabels() {
        var p=CargoDecalPresentation.of(rules("""
            {"fragile":{"max_velocity_change":10,"damage_amount":1},
             "keep_dry":{"max_humidity":50,"loss":{"grace_ticks":20,"interval_ticks":20,"amount":1}},
             "cold_sensitive":{"min_temperature":0,"loss":{"grace_ticks":20,"interval_ticks":20,"amount":1}},
             "heat_sensitive":{"max_temperature":30,"loss":{"grace_ticks":20,"interval_ticks":20,"amount":1}},
             "keep_upright":{"max_tilt_degrees":15,"loss":{"grace_ticks":20,"interval_ticks":20,"amount":1}},
             "requires_light":{"min_light":1,"loss":{"grace_ticks":20,"interval_ticks":20,"amount":1}},
             "volatile":{"loss":{"grace_ticks":20,"interval_ticks":20,"amount":1}}}
            """));
        assertEquals(List.of("cold_sensitive","fragile","heat_sensitive","keep_dry","keep_upright","requires_light","volatile"),p.conditions());
        assertEquals(ResourceLocation.parse("cargoverse:decal_warning_volatile"),p.artwork(true,6));
        assertNull(p.artwork(true,15)); assertEquals(ResourceLocation.parse("cargoverse:decal_food"),p.artwork(false,0));
    }
    @Test void absentRequirementsAndUnrestrictedOrientationDoNotPaintWarnings() {
        var p=CargoDecalPresentation.of(rules("""
            {"fragile":{"max_velocity_change":10,"damage_amount":1},"keep_upright":{"max_tilt_degrees":180,"loss":{"grace_ticks":0,"interval_ticks":20,"amount":1}}}
            """));
        assertEquals(List.of("fragile"),p.conditions());
        assertEquals(List.of(),CargoDecalPresentation.of((CargoContainerInstance)null).conditions());
    }
    @Test void loadedCargoWithNoConditionsLeavesEveryWarningSlotTransparent() {
        var presentation=CargoDecalPresentation.of(rules("{}"));
        assertEquals(ResourceLocation.parse("cargoverse:decal_food"),presentation.artwork(false,0));
        assertTrue(presentation.conditions().isEmpty());
        for(int slot=0;slot<=4;slot++) assertNull(presentation.artwork(true,slot));
    }
    @Test void layoutRoundTripsItsPositionsAndNeverAdoptsAnotherTemplate() {
        var slot=new CargoPhysicalLayout.DisplaySlot(new BlockPos(1,2,3),true,Direction.WEST,DecalSize.TWO,4);
        var layout=new CargoPhysicalLayout(true,List.of(slot),List.of(BlockPos.ZERO));
        assertEquals(layout,CargoPhysicalLayout.load(layout.save())); layout.validateBounds(4,4,4);
        assertThrows(IllegalArgumentException.class,()->layout.validateBounds(1,4,4));
        assertThrows(IllegalArgumentException.class,()->new CargoPhysicalLayout(true,List.of(slot),List.of(slot.position())));
        var legacy = layout.save();
        legacy.getList("Displays", Tag.TAG_COMPOUND).getCompound(0).putInt("Slot", 15);
        var recovered = CargoPhysicalLayout.load(legacy);
        var defaultSlot = new CargoPhysicalLayout.DisplaySlot(slot.position(), true, slot.facing(), slot.size(), 0);
        assertEquals(new CargoPhysicalLayout(true, List.of(defaultSlot), layout.massAnchors()), recovered);
        var physical=new CargoPhysicalState("minecraft:overworld","","",0,"test:template",BlockPos.ZERO,4,4,4,2,layout);
        assertEquals(layout,physical.withPhysics("sable","body",5).layout());
    }
}
