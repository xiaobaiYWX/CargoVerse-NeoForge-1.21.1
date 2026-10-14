package cn.or15.cargoverse.navigation;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import java.nio.file.Files;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Protect the drawing order without loading a Minecraft/OpenGL client in the unit suite. */
class NavigationGuideSettingsScreenTest {
    @Test void backgroundBlurPrecedesPanelLabelsAndWidgetsAndRunsOnlyOnce() throws Exception {
        String source = Files.readString(CargoVerseTestKit.projectRoot().resolve(
            "src/main/java/cn/or15/cargoverse/client/screen/NavigationGuideSettingsScreen.java"));
        String render = source.substring(source.indexOf("@Override public void render("),
            source.indexOf("private NavigationPidSettings parsed()"));
        String background = "renderBackground(graphics, mouseX, mouseY, partialTick)";
        int blur = render.indexOf(background);
        int panel = render.indexOf("UiSkin.drawCargoVersePanel(");
        int title = render.indexOf("graphics.drawCenteredString(");
        int widgets = render.indexOf("renderables.forEach(");
        assertTrue(blur >= 0 && panel > blur && title > panel && widgets > title);
        assertEquals(blur, render.lastIndexOf(background));
        assertFalse(render.contains("super.render("), "Screen.render would blur the panel/text a second time");
        assertTrue(render.indexOf("graphics.flush();", blur) < panel);
    }
}
