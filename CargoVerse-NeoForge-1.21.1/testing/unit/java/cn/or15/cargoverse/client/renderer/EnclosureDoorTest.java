package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.playertrade.enclosure.EnclosureDoorMotion;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EnclosureDoorTest {
    @Test
    void bothDoorsLoadUsingTheMinecraftModelDeserializer() throws Exception {
        var texture = ResourceLocation.parse("cargoverse:block/enclosure/enclosure_core_door");
        for (String side : new String[]{"left", "right"}) {
            String modelPath = "/assets/cargoverse/models/block/enclosure_core/door_" + side + ".json";
            try (var stream = getClass().getResourceAsStream(modelPath)) {
                assertNotNull(stream);
                var model = BlockModel.fromStream(new InputStreamReader(stream, StandardCharsets.UTF_8));
                assertFalse(model.getElements().isEmpty());
                for (var element : model.getElements()) {
                    for (var face : element.faces.values()) assertEquals(texture, model.getMaterial(face.texture()).texture());
                }
            }
        }
    }

    @Test
    void eachSwingAcceleratesAndOvershootsBeforeSettling() {
        var motion = EnclosureDoorMotion.begin(0, null);
        float first = motion.opening(1, 0);
        assertTrue(first > 0 && motion.opening(2, 0) - first > first);
        float peak = motion.opening(motion.release(), 0);
        assertTrue(peak > 1.1F);
        float settling = motion.opening(motion.release() + 3, 0);
        assertTrue(settling > 1 && settling < peak);
        assertEquals(1, motion.opening(motion.close(), 0));

        var extended = EnclosureDoorMotion.begin(motion.release() + 3, motion);
        assertEquals(motion.release(), extended.release());
        assertEquals(settling, extended.opening(motion.release() + 3, 0));
        assertTrue(extended.close() > motion.close());
        float closing = motion.opening(motion.close() + 1, 0);
        assertTrue(closing < 1 && closing - motion.opening(motion.close() + 2, 0) > 1 - closing);
        float closedPeak = motion.opening(motion.close() + 6, 0);
        assertTrue(closedPeak < -0.05F);
        float closingReturn = motion.opening(motion.close() + 9, 0);
        assertTrue(closingReturn < 0 && closingReturn > closedPeak);
        assertEquals(0, motion.opening(motion.close() + 13, 0));
    }
}
