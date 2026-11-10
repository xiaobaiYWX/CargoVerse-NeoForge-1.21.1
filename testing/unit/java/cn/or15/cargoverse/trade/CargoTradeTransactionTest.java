package cn.or15.cargoverse.trade;

import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class CargoTradeTransactionTest {
    @Test void failureRunsEveryCompensationInReverseMutationOrder() {
        List<String> state = new ArrayList<>();
        assertThrows(InjectedFailure.class, () -> {
            try (var transaction = new CargoTradeTransaction()) {
                transaction.apply("payment_taken", () -> state.add("payment"), () -> state.add("refund"));
                transaction.apply("stock_changed", () -> state.add("stock"), () -> state.add("restore_stock"));
                transaction.apply("asset_saved", () -> { state.add("asset"); throw new InjectedFailure(); },
                    () -> state.add("restore_asset"));
            }
        });
        assertEquals(List.of("payment", "stock", "asset", "restore_asset", "restore_stock", "refund"), state);
    }

    @Test void commitDiscardsCompensations() {
        List<String> state = new ArrayList<>();
        try (var transaction = new CargoTradeTransaction()) {
            transaction.apply("asset_saved", () -> state.add("asset"), () -> state.add("restore_asset"));
            transaction.commit();
        }
        assertEquals(List.of("asset"), state);
    }

    @Test void failureAtEveryMutationRestoresAllChangesReachedSoFar() {
        var checkpoints = List.of("payment", "stock", "asset", "accounting");
        for (String failure : checkpoints) {
            List<String> state = new ArrayList<>();
            assertThrows(InjectedFailure.class, () -> {
                try (var transaction = new CargoTradeTransaction()) {
                    for (String checkpoint : checkpoints)
                        transaction.apply(checkpoint, () -> {
                            state.add(checkpoint);
                            if (failure.equals(checkpoint)) throw new InjectedFailure();
                        }, () -> state.remove(checkpoint));
                }
            });
            assertEquals(List.of(), state, failure);
        }
    }
    @Test void oneBrokenCompensationDoesNotPreventTheRemainingRollbacks() {
        List<String> state = new ArrayList<>();
        try (var transaction = new CargoTradeTransaction()) {
            transaction.apply("first", () -> state.add("first"), () -> state.add("restore_first"));
            transaction.apply("broken", () -> state.add("broken"), () -> {
                state.add("restore_broken");
                throw new IllegalStateException("expected rollback failure");
            });
        }
        assertEquals(List.of("first", "broken", "restore_broken", "restore_first"), state);
    }
    private static final class InjectedFailure extends RuntimeException {}
}
