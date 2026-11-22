package cn.or15.cargoverse.client;

import static org.junit.jupiter.api.Assertions.*;

import cn.or15.cargoverse.cargo.data.ItemCargoClassifications;
import cn.or15.cargoverse.cargo.transport.ItemAdmissionPolicy;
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
        var lines = lines(new ItemCargoClassifications.Detail(ItemAdmissionPolicy.BLOCKED, 4095));
        assertEquals(List.of("tooltip.cargoverse.transport_blocked"), keys(lines));
        assertEquals(ChatFormatting.RED.getColor(), lines.getFirst().getStyle().getColor().getValue());
    }

    @Test void emptyContainersOnlyShowTheShortAdmissionHint() {
        var lines = lines(new ItemCargoClassifications.Detail(ItemAdmissionPolicy.EMPTY_STORAGE, 0));
        assertEquals(List.of("tooltip.cargoverse.transport_empty_storage"), keys(lines));
        assertEquals(ChatFormatting.YELLOW.getColor(), lines.getFirst().getStyle().getColor().getValue());
    }

    @Test void transportRequirementsGroupAllTraitNamesUnderOneLabel() {
        var lines = lines(new ItemCargoClassifications.Detail(ItemAdmissionPolicy.STANDARD, TransportPresentation.ALL_TRAITS));
        assertEquals(List.of("tooltip.cargoverse.transport_protection"), keys(lines));
        var group = (TranslatableContents) lines.getFirst().getContents();
        assertEquals(1, group.getArgs().length);
        var expected = TransportPresentation.traitKeys(TransportPresentation.ALL_TRAITS).stream()
            .map(key -> Component.translatable(key).getString())
            .collect(Collectors.joining(Component.translatable("tooltip.cargoverse.transport_separator").getString()));
        assertEquals(expected, ((Component) group.getArgs()[0]).getString());
    }

    @Test void unavailableOrFallbackMetadataDoesNotShowAFormLabel() {
        assertTrue(lines(null).isEmpty());
    }

    @Test void ordinaryItemsWithNoRequirementsAddNoTransportLines() {
        assertTrue(lines(new ItemCargoClassifications.Detail(ItemAdmissionPolicy.STANDARD, 0)).isEmpty());
    }

    @Test void localizedLabelsDoNotRestoreTheRemovedExplanations() throws Exception {
        Path root = Path.of(System.getProperty("cargoverse.projectDir"), "src/main/resources/assets/cargoverse/lang");
        var chinese = JsonParser.parseString(Files.readString(root.resolve("zh_cn.json"))).getAsJsonObject();
        assertFalse(chinese.has("tooltip.cargoverse.transport_class"));
        assertFalse(chinese.has("tooltip.cargoverse.transport_default"));
        assertEquals("无法装载", chinese.get("tooltip.cargoverse.transport_blocked").getAsString());
        assertEquals("仅允许空容器", chinese.get("tooltip.cargoverse.transport_empty_storage").getAsString());
        assertEquals("运输需求：%s", chinese.get("tooltip.cargoverse.transport_protection").getAsString());
        assertEquals("、", chinese.get("tooltip.cargoverse.transport_separator").getAsString());
        var english = JsonParser.parseString(Files.readString(root.resolve("en_us.json"))).getAsJsonObject();
        assertFalse(english.has("tooltip.cargoverse.transport_class"));
        assertFalse(english.has("tooltip.cargoverse.transport_default"));
        assertEquals("Cannot load", english.get("tooltip.cargoverse.transport_blocked").getAsString());
        assertEquals("Empty containers only", english.get("tooltip.cargoverse.transport_empty_storage").getAsString());
        assertEquals("Transport requirements: %s", english.get("tooltip.cargoverse.transport_protection").getAsString());
        assertEquals(", ", english.get("tooltip.cargoverse.transport_separator").getAsString());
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
