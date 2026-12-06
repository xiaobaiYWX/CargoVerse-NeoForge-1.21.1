package cn.or15.cargoverse.client;

import static org.junit.jupiter.api.Assertions.*;

import cn.or15.cargoverse.cargo.data.ItemCargoClassifications;
import cn.or15.cargoverse.cargo.transport.ItemAdmissionPolicy;
import cn.or15.cargoverse.cargo.transport.ItemTransportMassTier;
import cn.or15.cargoverse.cargo.transport.model.TransportPresentation;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

class ItemCargoClassificationTooltipTest {
    @Test void blockedItemsOnlyShowTheRejectionWithoutClassOrRequirements() {
        var lines = lines(new ItemCargoClassifications.Detail(ItemAdmissionPolicy.BLOCKED, 4095,
            ItemTransportMassTier.MASSLESS));
        assertEquals(List.of("tooltip.cargoverse.transport_blocked"), keys(lines));
        assertEquals(ChatFormatting.RED.getColor(), lines.getFirst().getStyle().getColor().getValue());
    }

    @Test void emptyStoragePolicyAddsNoSeparateHint() {
        var lines = lines(new ItemCargoClassifications.Detail(ItemAdmissionPolicy.EMPTY_STORAGE, 0,
            ItemTransportMassTier.LIGHT));
        assertEquals(List.of("tooltip.cargoverse.transport_mass"), keys(lines));
    }

    @Test void transportRequirementsGroupAllTraitNamesUnderOneLabel() {
        var lines = lines(new ItemCargoClassifications.Detail(ItemAdmissionPolicy.STANDARD, TransportPresentation.ALL_TRAITS,
            ItemTransportMassTier.MEDIUM));
        assertEquals(List.of("tooltip.cargoverse.transport_protection", "tooltip.cargoverse.transport_mass"), keys(lines));
        var group = (TranslatableContents) lines.getFirst().getContents();
        assertEquals(1, group.getArgs().length);
        var expected = TransportPresentation.traitKeys(TransportPresentation.ALL_TRAITS).stream()
            .map(key -> Component.translatable(key).getString())
            .collect(Collectors.joining(Component.translatable("tooltip.cargoverse.transport_separator").getString()));
        assertEquals(expected, ((Component) group.getArgs()[0]).getString());
    }

    @Test void unavailableMetadataDoesNotShowAnyLines() {
        assertTrue(lines(null).isEmpty());
    }

    @Test void ordinaryItemsShowDefaultMassWithoutRequirements() {
        var lines = lines(ItemCargoClassifications.Detail.DEFAULT);
        assertEquals(List.of("tooltip.cargoverse.transport_mass"), keys(lines));
        var arguments = ((TranslatableContents) lines.getFirst().getContents()).getArgs();
        assertEquals(ItemTransportMassTier.LIGHT.translationKey(),
            ((TranslatableContents) ((Component) arguments[0]).getContents()).getKey());
        assertEquals("0.01", arguments[1]);
    }

    @Test void localizedLabelsDoNotRestoreTheRemovedExplanations() throws Exception {
        Path root = Path.of(System.getProperty("cargoverse.projectDir"), "src/main/resources/assets/cargoverse/lang");
        var chinese = JsonParser.parseString(Files.readString(root.resolve("zh_cn.json"))).getAsJsonObject();
        assertFalse(chinese.has("tooltip.cargoverse.transport_class"));
        assertFalse(chinese.has("tooltip.cargoverse.transport_default"));
        assertEquals("无法装载", chinese.get("tooltip.cargoverse.transport_blocked").getAsString());
        assertFalse(chinese.has("tooltip.cargoverse.transport_empty_storage"));
        assertEquals("运输需求：%s", chinese.get("tooltip.cargoverse.transport_protection").getAsString());
        assertEquals("、", chinese.get("tooltip.cargoverse.transport_separator").getAsString());
        assertEquals("运输质量：%1$s（%2$sKpg/Kps）", chinese.get("tooltip.cargoverse.transport_mass").getAsString());
        var english = JsonParser.parseString(Files.readString(root.resolve("en_us.json"))).getAsJsonObject();
        assertFalse(english.has("tooltip.cargoverse.transport_class"));
        assertFalse(english.has("tooltip.cargoverse.transport_default"));
        assertEquals("Cannot load", english.get("tooltip.cargoverse.transport_blocked").getAsString());
        assertFalse(english.has("tooltip.cargoverse.transport_empty_storage"));
        assertEquals("Transport requirements: %s", english.get("tooltip.cargoverse.transport_protection").getAsString());
        assertEquals(", ", english.get("tooltip.cargoverse.transport_separator").getAsString());
        assertEquals("Transport mass: %1$s (%2$sKpg/Kps)", english.get("tooltip.cargoverse.transport_mass").getAsString());
        for (var tier : ItemTransportMassTier.values()) {
            assertTrue(chinese.has(tier.translationKey()));
            assertTrue(english.has(tier.translationKey()));
        }
    }

    private static List<Component> lines(ItemCargoClassifications.Detail detail) {
        var lines = new ArrayList<Component>();
        ItemCargoClassificationTooltip.appendTo(lines, detail);
        return lines;
    }

    private static List<String> keys(List<Component> lines) {
        return lines.stream().map(line -> ((TranslatableContents) line.getContents()).getKey()).toList();
    }
}
