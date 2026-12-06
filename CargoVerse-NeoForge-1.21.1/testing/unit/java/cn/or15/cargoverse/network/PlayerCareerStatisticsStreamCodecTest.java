package cn.or15.cargoverse.network;

import cn.or15.cargoverse.player.PlayerCareerStatisticsSavedData.StationTotal;
import cn.or15.cargoverse.player.PlayerCareerStatisticsViewData;
import cn.or15.cargoverse.player.RecentNaturalTrade;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class PlayerCareerStatisticsStreamCodecTest {
    @Test
    void roundTripsTotalsAndStationDataWithLongNames() {
        String name = "Station ".repeat(12);
        var expected = new PlayerCareerStatisticsViewData(
            new PlayerCareerStatisticsViewData.Totals(24.5, 12, 2, 180, 300, 3),
            new StationTotal("test:station", name, 4, 200),
            List.of(new RecentNaturalTrade("test:station", name,
                ResourceLocation.withDefaultNamespace("overworld"), new BlockPos(-77, 90, 136),
                1_700_000_000_001L)));
        var buffer = new FriendlyByteBuf(Unpooled.buffer());

        PlayerCareerStatisticsStreamCodec.write(buffer, expected);

        assertEquals(expected, PlayerCareerStatisticsStreamCodec.read(buffer));
        assertEquals(0, buffer.readableBytes());
    }
}
