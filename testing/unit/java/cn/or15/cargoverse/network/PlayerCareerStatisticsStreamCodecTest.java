package cn.or15.cargoverse.network;

import cn.or15.cargoverse.player.PlayerCareerStatisticsViewData;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class PlayerCareerStatisticsStreamCodecTest {
    @Test
    void roundTripsGroupedStatisticsSnapshot() {
        var expected = new PlayerCareerStatisticsViewData(
            new PlayerCareerStatisticsViewData.Totals(12L, 24.0D, 10L,
                20.0D, 2L, 0.125D, 300L, 180L, 120L, 220L, 3),
            new PlayerCareerStatisticsViewData.FavoriteCargoClass(
                "raw_resource", 12L, 24.0D),
            List.of(new PlayerCareerStatisticsViewData.RecentDelivery(
                1_700_000_000_000L, "test:raw_resource/iron", 40L)));
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());

        PlayerCareerStatisticsStreamCodec.write(buffer, expected);

        assertEquals(expected,
            PlayerCareerStatisticsStreamCodec.read(buffer));
    }
}
