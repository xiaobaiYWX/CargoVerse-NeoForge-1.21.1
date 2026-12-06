package cn.or15.cargoverse.client.screen;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CargoTransferReplyStateTest {
    @Test void dismissedConfirmationCannotBeReopenedByAnyLateReply() {
        var state = new CargoTransferReplyState();
        var token = UUID.randomUUID();
        assertTrue(state.mayOpen(token, true));
        state.dismiss(token);
        assertFalse(state.mayOpen(token, true));
        assertFalse(state.mayOpen(token, false));
        assertTrue(state.mayOpen(UUID.randomUUID(), true));
    }

    @Test void orphanResultsNeverOpenScreensAndLogoutResetsTombstones() {
        var state = new CargoTransferReplyState();
        var token = UUID.randomUUID();
        assertFalse(state.mayOpen(token, false));
        state.dismiss(token);
        state.clear();
        assertTrue(state.mayOpen(token, true));
    }

    @Test void historyIsBoundedAndLatestDismissalsAreKept() {
        var state = new CargoTransferReplyState();
        var first = UUID.randomUUID();
        state.dismiss(first);
        for (int i = 0; i < 256; i++) state.dismiss(UUID.randomUUID());
        assertTrue(state.mayOpen(first, true));
        var last = UUID.randomUUID();
        state.dismiss(last);
        assertFalse(state.mayOpen(last, true));
    }
}
