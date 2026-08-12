package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CargoDockingEndpointIdentityTest {
    @Test
    void serializedIdentityPreservesStructureAndLocalPosition() {
        CargoDockingEndpointIdentity identity = new CargoDockingEndpointIdentity(
            UUID.fromString("12345678-1234-5678-9abc-def012345678"),
            new BlockPos(-17, 4, 29));

        assertEquals(identity, CargoDockingEndpointIdentity.fromTag(identity.toTag()));
    }

    @Test
    void incompleteIdentityIsRejected() {
        assertNull(CargoDockingEndpointIdentity.fromTag(new net.minecraft.nbt.CompoundTag()));
    }
}
