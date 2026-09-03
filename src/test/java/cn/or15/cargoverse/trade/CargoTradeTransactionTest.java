package cn.or15.cargoverse.trade;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CargoTradeTransactionTest {
    @Test
    void failureRunsEveryCompensationInReverseMutationOrder() throws Exception {
        List<String> state = new ArrayList<>();
        try (AutoCloseable ignored = CargoTradeTransaction.failAtForTesting("asset_saved")) {
            assertThrows(CargoTradeTransaction.InjectedFailure.class, () -> {
                try (CargoTradeTransaction transaction = new CargoTradeTransaction()) {
                    transaction.apply("payment_taken",
                        () -> state.add("payment"),
                        () -> state.add("refund"));
                    transaction.apply("stock_changed",
                        () -> state.add("stock"),
                        () -> state.add("restore_stock"));
                    transaction.apply("asset_saved",
                        () -> state.add("asset"),
                        () -> state.add("restore_asset"));
                }
            });
        }
        assertEquals(List.of("payment", "stock", "asset", "restore_asset",
            "restore_stock", "refund"), state);
    }

    @Test
    void commitDiscardsCompensations() {
        List<String> state = new ArrayList<>();
        try (CargoTradeTransaction transaction = new CargoTradeTransaction()) {
            transaction.apply("asset_saved", () -> state.add("asset"),
                () -> state.add("restore_asset"));
            transaction.commit();
        }
        assertEquals(List.of("asset"), state);
    }

    @Test
    void everyInjectedCheckpointRestoresAllMutationsReachedSoFar() throws Exception {
        List<String> checkpoints = List.of("payment", "stock", "asset", "accounting");
        for (int failed = 0; failed < checkpoints.size(); failed++) {
            List<String> state = new ArrayList<>();
            String failure = checkpoints.get(failed);
            try (AutoCloseable ignored = CargoTradeTransaction.failAtForTesting(failure)) {
                assertThrows(CargoTradeTransaction.InjectedFailure.class, () -> {
                    try (CargoTradeTransaction transaction = new CargoTradeTransaction()) {
                        for (String checkpoint : checkpoints) {
                            transaction.apply(checkpoint,
                                () -> state.add(checkpoint),
                                () -> state.remove(checkpoint));
                        }
                    }
                });
            }
            assertEquals(List.of(), state, failure);
        }
    }

    @Test
    void oneBrokenCompensationDoesNotPreventTheRemainingRollbacks() {
        List<String> state = new ArrayList<>();
        try (CargoTradeTransaction transaction = new CargoTradeTransaction()) {
            transaction.apply("first", () -> state.add("first"),
                () -> state.add("restore_first"));
            transaction.apply("broken", () -> state.add("broken"), () -> {
                state.add("restore_broken");
                throw new IllegalStateException("expected rollback failure");
            });
        }
        assertEquals(List.of("first", "broken", "restore_broken",
            "restore_first"), state);
    }
}
