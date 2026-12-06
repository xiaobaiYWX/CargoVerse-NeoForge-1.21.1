package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.player.PlayerShippingProfileViewData;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerShippingProfileStatisticsPageTest {
    @Test
    void chapterFourUsesOneStatisticsSpread() {
        var content = PlayerShippingProfileContentCatalog.create(
            PlayerShippingProfileViewData.unregistered(UUID.randomUUID(),
                "Player"));

        assertEquals(1, content.subPageCount(3));
    }

    @Test
    void bothLanguagesProvideTheStatisticsLabels() throws IOException {
        Path languages = Path.of("src", "main", "resources", "assets",
            "cargoverse", "lang");
        for (String language : List.of("zh_cn.json", "en_us.json")) {
            String json = Files.readString(languages.resolve(language));
            assertTrue(json.contains(
                "screen.cargoverse.player_shipping_profile.statistics.title"));
            assertTrue(json.contains(
                "screen.cargoverse.player_shipping_profile.statistics.preferred_trade_point"));
            assertTrue(json.contains(
                "screen.cargoverse.player_shipping_profile.statistics.recent_visits"));
        }
    }
}
