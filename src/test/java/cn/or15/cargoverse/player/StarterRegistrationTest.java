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
                 "registration_rewards":{"items":[{"item":"minecraft:wheat_seeds","count":32}]},
                 "reputation_rewards":{"reputation_rewards":50}}
                """).getAsJsonObject());
    }

    @Test void registrationDefinitionUsesOneSigningManufacturerReward() {
        assertEquals(50, definition("reward").reputationReward());
        var legacy = JsonParser.parseString("""
            {"schema_version":1,"display_name":"Contract","license_type":"Agent",
             "initial_license_level":"S","registration_rewards":{"items":[]},
             "reputation_rewards":{"test:oasis":50}}
            """).getAsJsonObject();
        assertThrows(IllegalArgumentException.class, () ->
            RegistrationPointDefinition.fromJson(
                ResourceLocation.parse("test:legacy"), legacy));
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
        assertEquals(50.0D,
            data.manufacturerReputation(player, MANUFACTURER));
        data.setStarterContainerId(player, 42L);
        var restored = PlayerShippingProfileSavedData.load(data.save(new CompoundTag(), null), null);
        assertFalse(restored.register(player, "Driver", 200L, "Other", MANUFACTURER, definition("second")).newlyRegistered());
        assertEquals(50.0D,
            restored.manufacturerReputation(player, MANUFACTURER));
        assertEquals(42L, restored.starterEntitlement(player).containerId());
        assertEquals("test:first", restored.starterEntitlement(player).registrationDefinition());
        assertEquals("Contract Agent", restored.view(player, "Driver", "S", 0.0D,
            0, PlayerShippingProfileRadarData.EMPTY).licenseType());
        assertEquals(MANUFACTURER, restored.licenseManufacturer(player));
        assertEquals(java.util.List.of(MANUFACTURER),
            restored.discoveredManufacturers(player));
        ResourceLocation secondManufacturer =
            ResourceLocation.parse("test:second_manufacturer");
        assertTrue(restored.discoverManufacturer(player, secondManufacturer));
        assertFalse(restored.discoverManufacturer(player, MANUFACTURER));
        assertEquals(java.util.List.of(MANUFACTURER, secondManufacturer),
            restored.discoveredManufacturers(player));
        restored.addManufacturerReputation(player, MANUFACTURER, 12.5D);
        assertEquals(62.5D, restored.manufacturerReputation(player,
            MANUFACTURER));
        assertEquals(java.util.List.of(MANUFACTURER, secondManufacturer),
            restored.discoveredManufacturers(player));
        restored = PlayerShippingProfileSavedData.load(
            restored.save(new CompoundTag(), null), null);
        assertEquals(62.5D, restored.manufacturerReputation(player,
            MANUFACTURER));
        restored.setStarterContainerId(player, 0L);
        assertTrue(restored.isRegistered(player));
        assertEquals(MANUFACTURER, restored.licenseManufacturer(player));
        assertFalse(restored.register(player, "Driver", 300L, "Port", MANUFACTURER, definition("first")).newlyRegistered());
    }

    @Test void cancellationPreservesDiscoveriesAndUnrelatedReputation() {
        UUID player = UUID.randomUUID();
        var data = new PlayerShippingProfileSavedData();
        data.register(player, "Driver", 100L, "Port", MANUFACTURER, definition("first"));
        data.setStarterContainerId(player, 42L);
        ResourceLocation otherManufacturer =
            ResourceLocation.parse("test:other_manufacturer");
        assertTrue(data.discoverManufacturer(player, otherManufacturer));
        data.setManufacturerReputation(player, MANUFACTURER, 12.5D);
        data.setManufacturerReputation(player, otherManufacturer, 25.0D);

        assertTrue(data.unregister(player));
        assertFalse(data.isRegistered(player));
        assertNull(data.starterEntitlement(player));
        assertNull(data.licenseManufacturer(player));
        assertEquals(java.util.List.of(MANUFACTURER, otherManufacturer),
            data.discoveredManufacturers(player));
        assertEquals(0.0D, data.manufacturerReputation(player, MANUFACTURER));
        assertEquals(25.0D,
            data.manufacturerReputation(player, otherManufacturer));
        assertFalse(data.unregister(player));

        var restored = PlayerShippingProfileSavedData.load(
            data.save(new CompoundTag(), null), null);
        assertFalse(restored.isRegistered(player));
        assertNull(restored.starterEntitlement(player));
        assertEquals(java.util.List.of(MANUFACTURER, otherManufacturer),
            restored.discoveredManufacturers(player));
        assertEquals(0.0D,
            restored.manufacturerReputation(player, MANUFACTURER));
        assertEquals(25.0D,
            restored.manufacturerReputation(player, otherManufacturer));
        assertTrue(restored.register(player, "Driver", 200L, "Other Port",
            MANUFACTURER, definition("second")).newlyRegistered());
        assertEquals("test:second",
            restored.starterEntitlement(player).registrationDefinition());
        assertEquals(java.util.List.of(MANUFACTURER, otherManufacturer),
            restored.discoveredManufacturers(player));
        assertEquals(25.0D,
            restored.manufacturerReputation(player, otherManufacturer));
    }

    @Test void legacyStarterMappingIsIgnoredWithoutLosingClaimedAssetOrManufacturer() {
        UUID player = UUID.randomUUID();
        var data = new PlayerShippingProfileSavedData();
        data.register(player, "Driver", 100L, "Port", MANUFACTURER, definition("first"));
        for (long containerId : new long[]{0L, 42L}) {
            data.setStarterContainerId(player, containerId);
            var saved = data.save(new CompoundTag(), null);
            saved.getList("Profiles", net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0)
                .putString("StarterDefinition", "removed_pack:starter_containers/old_model");
            var restored = PlayerShippingProfileSavedData.load(saved, null);
            assertEquals(MANUFACTURER, restored.licenseManufacturer(player));
            assertEquals(containerId, restored.starterEntitlement(player).containerId());
            assertFalse(restored.register(player, "Driver", 200L, "Other", MANUFACTURER,
                definition("second")).newlyRegistered());
            assertFalse(restored.save(new CompoundTag(), null)
                .getList("Profiles", net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0)
                .contains("StarterDefinition"));
        }
    }

    @Test void rejectsStarterMappingInRegistrationRewards() {
        var json = JsonParser.parseString("""
            {"schema_version":1,"display_name":"Terminal","license_type":"Agent",
             "initial_license_level":"S","registration_rewards":{
               "starter_container":{"definition":"test:old"},"items":[]},
             "reputation_rewards":{"reputation_rewards":0}}
            """).getAsJsonObject();
        assertTrue(assertThrows(IllegalArgumentException.class, () ->
            RegistrationPointDefinition.fromJson(ResourceLocation.parse("test:legacy"), json))
            .getMessage().contains("configure starter_container on the manufacturer"));
    }
}
