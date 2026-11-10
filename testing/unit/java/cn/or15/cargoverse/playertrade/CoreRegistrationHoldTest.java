package cn.or15.cargoverse.playertrade;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static cn.or15.cargoverse.playertrade.CoreRegistrationHold.Operation.*;

class CoreRegistrationHoldTest {
    @Test void threeSecondsIsRequiredAndATokenCanOnlyBeUsedOnce() {
        var hold = new CoreRegistrationHold();
        hold.begin(REGISTER, 100);
        var token = hold.token();
        assertFalse(hold.consume(REGISTER, token, 3099));
        hold.begin(REGISTER, 100);
        token = hold.token();
        assertTrue(hold.consume(REGISTER, token, 3100));
        assertFalse(hold.consume(REGISTER, token, 5000));
    }
    @Test void wrongOperationTokenCancellationAndExpiryCannotMutate() {
        var hold = new CoreRegistrationHold();
        hold.begin(DEREGISTER, 100);
        var token = hold.token();
        assertFalse(hold.consume(REGISTER, token, 4000));
        assertFalse(hold.consume(DEREGISTER, UUID.randomUUID(), 4000));
        hold.clear();
        assertFalse(hold.consume(DEREGISTER, token, 4000));
        hold.begin(REGISTER, 100);
        assertFalse(hold.consume(REGISTER, hold.token(), 15101));
        hold.begin(REGISTER, 100);
        assertFalse(hold.consume(REGISTER, hold.token(), 99));
    }
    @Test void aNewHoldInvalidatesThePreviousRequest() {
        var hold = new CoreRegistrationHold();
        hold.begin(REGISTER, 100); var old = hold.token();
        hold.begin(REGISTER, 200);
        assertNotEquals(old, hold.token());
        assertFalse(hold.consume(REGISTER, old, 4000));
        assertTrue(hold.consume(REGISTER, hold.token(), 4000));
        assertEquals(NONE, hold.operation());
        assertEquals(CoreRegistrationHold.NO_TOKEN, hold.token());
    }
}
