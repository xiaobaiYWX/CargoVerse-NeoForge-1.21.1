package cn.or15.cargoverse.worldui;
import cn.or15.cargoverse.worldui.terminal.*;
import net.minecraft.core.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ContainerLoaderWorldUiTest {
    @Test void authoredInstrumentsAndControlsMatchAcrossAllFacings() {
        WorldUiBootstrap.bootstrap();
        assertEquals(256, ContainerLoaderWorldUi.AMOUNT_SLIDER.quantize(256));
        assertEquals(256, ContainerLoaderWorldUi.AMOUNT_SLIDER.quantize(300));
        var maximum = ContainerLoaderDisplaySnapshot.emptyWithRequestedUnits(256);
        assertEquals(256, ContainerLoaderDisplaySnapshot.read(maximum.write()).requestedUnits());
        var definition=WorldUiDefinitionRegistry.GLOBAL.get(ContainerLoaderWorldUi.DEFINITION_ID).orElseThrow();
        var expected=Set.of("goods_icon","goods_name","price","mass","stock","container_name","previous_cargo","next_cargo","amount","select","start","scan_cargo");
        assertEquals(expected,definition.surfaces().stream().map(WorldUiSurfaceDefinition::id).collect(java.util.stream.Collectors.toSet()));
        for(var facing:Direction.Plane.HORIZONTAL) {
            var surfaces=ContainerLoaderSurfaces.create(BlockPos.ZERO,facing,61);
            assertEquals(expected,surfaces.stream().map(SurfaceAnchor::surfaceId).collect(java.util.stream.Collectors.toSet()));
            var icon=surfaces.stream().filter(a->a.surfaceId().equals("goods_icon")).findFirst().orElseThrow();
            assertEquals(4d/16,icon.worldWidth(),1e-8);
            assertEquals(4d/16,icon.worldHeight(),1e-8);
            assertTrue(icon.normal().y>0);
            assertTrue(icon.down().y<0);
            var name=surfaces.stream().filter(a->a.surfaceId().equals("container_name")).findFirst().orElseThrow();
            assertTrue(name.normal().dot(new net.minecraft.world.phys.Vec3(facing.getStepX(),0,facing.getStepZ()))>.9,
                "Container name must face the viewer on the north face of the authored bar");
            assertEquals(2d/16,name.worldHeight(),1e-8);
            var previous=surfaces.stream().filter(a->a.surfaceId().equals("previous_cargo")).findFirst().orElseThrow();
            assertEquals(-1,previous.right().dot(icon.right()),1e-8,
                "Arrow models require the opposite local basis to point outward");
            var frame=ContainerLoaderWorldUi.PREVIOUS_CARGO_BUTTON.component().modelFrame();
            var base=previous.point(previous.canvasWidth()/2d,previous.canvasHeight()/2d,0)
                .subtract(previous.normal().scale(frame.interactionOffsetMcpx()/16));
            double angle=Math.toRadians(-22.5);
            double expectedY=(12+.001*Math.cos(angle)-5.5*Math.sin(angle))/16;
            assertEquals(expectedY,base.y,1e-8,"Button base must sit on the desk, without the locator's half-pixel height");
            var lever=surfaces.stream().filter(a->a.surfaceId().equals("start")).findFirst().orElseThrow();
            assertSame(cn.or15.cargoverse.worldui.button.WorldUiButtonComponents.PULL_LEVER,
                ContainerLoaderWorldUi.START_BUTTON.component());
            assertTrue(lever.normal().dot(new net.minecraft.world.phys.Vec3(facing.getStepX(),0,facing.getStepZ()))>.9);
            assertEquals(6d/16,lever.worldWidth(),1e-8);
            assertEquals(7d/16,lever.worldHeight(),1e-8);
            for(var a:surfaces) assertEquals(1,a.down().cross(a.right()).dot(a.normal()),1e-8);
        }
        assertTrue(definition.surfaces().stream().filter(s->s.kind()==WorldUiSurfaceKind.CONTROL)
            .noneMatch(s->s.id().equals("load")));
    }
}
