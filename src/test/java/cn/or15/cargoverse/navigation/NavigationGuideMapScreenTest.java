package cn.or15.cargoverse.navigation;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Headless guards for the host boundary and the recurring double-blur regression. */
class NavigationGuideMapScreenTest {
    @Test void independentMapUsesItsOwnUpdatePacketAndDoesNotModifyPersonalNavigation() throws Exception {
        String source = CargoVerseTestKit.read(CargoVerseTestKit.projectRoot().resolve(
            "src/main/java/cn/or15/cargoverse/client/screen/NavigationGuideMapScreen.java"));
        assertTrue(source.contains("TradeMapClient.createInstrumentView("));
        assertTrue(source.contains("new UpdateNavigationGuideDestinationPacket("));
        assertFalse(source.contains("SetNavigationTargetPacket"));
        assertFalse(source.contains("TradeMapClient.clearNavigation("));
        assertFalse(source.contains("PLAYER_SHIPPING_PROFILE"));
        assertTrue(source.contains("NavigationGuideConfiguration.accessibleGuide("));
        assertFalse(source.contains("64.0D"), "Do not duplicate the shared access-distance rule in the screen");
    }

    @Test void mapShowsPlayerStateWithoutReadingVehiclePoseOrControllingKinetics() throws Exception {
        String source = CargoVerseTestKit.read(CargoVerseTestKit.projectRoot().resolve(
            "src/main/java/cn/or15/cargoverse/client/trademap/TradeMapView.java"));
        assertFalse(source.contains("import dev.ryanhcode.sable."));
        assertFalse(source.contains("logicalPose"));
        assertFalse(source.contains("NavigationGuideKinetics"));
        assertTrue(source.contains("minecraft.player.calculateViewVector("));
    }

    @Test void mapAndTextAreDrawnAfterBlurAndOnlyOnce() throws Exception {
        String source = CargoVerseTestKit.read(CargoVerseTestKit.projectRoot().resolve(
            "src/main/java/cn/or15/cargoverse/client/screen/NavigationGuideMapScreen.java"));
        String render = source.substring(source.indexOf("@Override public void render("),
            source.indexOf("@Override public boolean mouseClicked("));
        String background = "renderBackground(graphics, mouseX, mouseY, partialTick)";
        int blur = render.indexOf(background);
        int panel = render.indexOf("UiSkin.drawCargoVersePanel(");
        int map = render.indexOf("map.render(");
        int widgets = render.indexOf("renderables.forEach(");
        assertTrue(blur >= 0 && panel > blur && map > panel && widgets > map);
        assertEquals(blur, render.lastIndexOf(background));
        assertFalse(render.contains("super.render("));
        assertTrue(render.indexOf("graphics.flush();", blur) < panel);
    }
}
