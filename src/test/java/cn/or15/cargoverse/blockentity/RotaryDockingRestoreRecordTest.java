package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class RotaryDockingRestoreRecordTest {
    @Test
    void roundTripsStructureIdentityLocalPositionAndPhase() {
        RotaryDockingRestoreRecord original = new RotaryDockingRestoreRecord(
            new RotaryDockingEndpointIdentity(UUID.randomUUID(), new BlockPos(-7, 12, 31)),
            RotaryDockingRestoreRecord.Phase.CONNECTED);

        RotaryDockingRestoreRecord restored = RotaryDockingRestoreRecord.fromTag(original.toTag());

        assertEquals(original, restored);
    }

    @Test
    void rejectsIncompleteRecordsInsteadOfGuessingAWorldPosition() {
        CompoundTag incomplete = new CompoundTag();
        incomplete.putString("Phase", "connected");

        assertNull(RotaryDockingRestoreRecord.fromTag(incomplete));
    }

    @Test
    void preservesCandidateRecoveryPhase() {
        RotaryDockingRestoreRecord original = new RotaryDockingRestoreRecord(
            new RotaryDockingEndpointIdentity(UUID.randomUUID(), BlockPos.ZERO),
            RotaryDockingRestoreRecord.Phase.CANDIDATE);

        assertEquals(original, RotaryDockingRestoreRecord.fromTag(original.toTag()));
    }
}
