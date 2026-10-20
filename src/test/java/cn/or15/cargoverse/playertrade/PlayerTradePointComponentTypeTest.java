package cn.or15.cargoverse.playertrade;

import static org.junit.jupiter.api.Assertions.assertEquals;

import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import org.junit.jupiter.api.Test;

class PlayerTradePointComponentTypeTest {
    @Test
    void componentBitsAreUniqueAndOptionalTerminalsAreNotRequired() {
        int combined = PlayerTradePointBlockEntity.walletReadinessBit();
        for (PlayerTradePointComponentType type
            : PlayerTradePointComponentType.values()) {
            int bit = PlayerTradePointBlockEntity.componentBit(type);
            assertEquals(0, combined & bit);
            combined |= bit;
        }
        int optional = PlayerTradePointBlockEntity.componentBit(
            PlayerTradePointComponentType.BEACON)
            | PlayerTradePointBlockEntity.componentBit(PlayerTradePointComponentType.INVENTORY_TERMINAL);
        assertEquals(PlayerTradePointBlockEntity.requiredReadinessMask(),
            combined & ~optional);
    }
}
