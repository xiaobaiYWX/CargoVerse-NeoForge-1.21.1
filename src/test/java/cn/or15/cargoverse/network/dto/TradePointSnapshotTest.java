package cn.or15.cargoverse.network.dto;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TradePointSnapshotTest {
    @Test
    void defensivelyCopiesNetworkCollections() {
        List<String> outputs = new ArrayList<>(List.of("ore"));
        TradePointSnapshot snapshot = new TradePointSnapshot("test", 1, 2, 3, 0.5D, 4,
            5, 24_000, 5, 5, List.of(), List.of(), outputs, List.of());

        outputs.add("fuel_resource");
        assertEquals(List.of("ore"), snapshot.outputResources());
        assertThrows(UnsupportedOperationException.class, () -> snapshot.outputResources().add("data"));
    }
}
