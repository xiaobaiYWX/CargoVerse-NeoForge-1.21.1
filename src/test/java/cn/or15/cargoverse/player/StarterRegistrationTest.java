package cn.or15.cargoverse.player;

import cn.or15.cargoverse.registration.RegistrationPointDefinition;
import com.google.gson.JsonParser;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class StarterRegistrationTest {
    private static final ResourceLocation MANUFACTURER =
        ResourceLocation.parse("test:manufacturer");
    private static RegistrationPointDefinition definition(String name) {
        return RegistrationPointDefinition.fromJson(ResourceLocation.parse("test:" + name),
            JsonParser.parseString("""
                {"schema_version":1,"display_name":"Contract","license_type":"Contract Agent","initial_license_level":"S",
                 "registration_rewards":{"starter_container":{"definition":"test:starter_containers/basic"},
                 "items":[{"item":"minecraft:wheat_seeds","count":32}]},
                 "reputation_rewards":{"test:oasis":50}}
                """).getAsJsonObject());
    }

    @Test void registrationDefinitionRequiresASeparateLicenseType() {
        var json = JsonParser.parseString("""
            {"schema_version":1,"display_name":"Terminal","initial_license_level":"S",
             "registration_rewards":{"items":[]}}
            """).getAsJsonObject();
        assertThrows(IllegalArgumentException.class, () ->
            RegistrationPointDefinition.fromJson(ResourceLocation.parse("test:missing_type"), json));
    }

    @Test void registrationAndEntitlementSurviveRestartWithoutRepeatRewardsOrContractSwitch() {
        UUID player = UUID.randomUUID();
        var data = new PlayerShippingProfileSavedData();
        assertTrue(data.register(player, "Driver", 100L, "Port", MANUFACTURER, definition("first")).newlyRegistered());
        data.setStarterContainerId(player, 42L);
        var restored = PlayerShippingProfileSavedData.load(data.save(new CompoundTag(), null), null);
        assertFalse(restored.register(player, "Driver", 200L, "Other", MANUFACTURER, definition("second")).newlyRegistered());
        assertEquals(42L, restored.starterEntitlement(player).containerId());
        assertEquals("test:first", restored.starterEntitlement(player).registrationDefinition());
        assertEquals("Contract Agent", restored.view(player, "Driver", "S", 0.0D,
            0, PlayerShippingProfileRadarData.EMPTY).licenseType());
        assertEquals(MANUFACTURER, restored.licenseManufacturer(player));
        restored.addManufacturerReputation(player, MANUFACTURER, 12.5D);
        assertEquals(12.5D, restored.manufacturerReputation(player,
            MANUFACTURER));
        restored = PlayerShippingProfileSavedData.load(
            restored.save(new CompoundTag(), null), null);
        assertEquals(12.5D, restored.manufacturerReputation(player,
            MANUFACTURER));
        restored.setStarterContainerId(player, 0L);
        assertTrue(restored.isRegistered(player));
        assertEquals("test:starter_containers/basic", restored.starterEntitlement(player).starterDefinition());
        assertFalse(restored.register(player, "Driver", 300L, "Port", MANUFACTURER, definition("first")).newlyRegistered());
    }

    @Test void cancellationDeletesProfileAndEntitlementSoRegistrationStartsFresh() {
        UUID player = UUID.randomUUID();
        var data = new PlayerShippingProfileSavedData();
        data.register(player, "Driver", 100L, "Port", MANUFACTURER, definition("first"));
        data.setStarterContainerId(player, 42L);

        assertTrue(data.unregister(player));
        assertFalse(data.isRegistered(player));
        assertNull(data.starterEntitlement(player));
        assertNull(data.licenseManufacturer(player));
        assertEquals(0.0D, data.manufacturerReputation(player, MANUFACTURER));
        assertFalse(data.unregister(player));

        var restored = PlayerShippingProfileSavedData.load(
            data.save(new CompoundTag(), null), null);
        assertFalse(restored.isRegistered(player));
        assertNull(restored.starterEntitlement(player));
        assertTrue(restored.register(player, "Driver", 200L, "Other Port",
            MANUFACTURER, definition("second")).newlyRegistered());
        assertEquals("test:second",
            restored.starterEntitlement(player).registrationDefinition());
    }
}
