package cn.or15.cargoverse.playertrade;

import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class PlayerTradePointQuotaTest {
    @Test void defaultQuotaAllowsThreeCoresAndRejectsAFourth() {
        int maximum = cn.or15.cargoverse.config.CargoVerseConfig.playerTradePointMaxPerOwner.getDefault();
        assertEquals(3, maximum);
        var data = new PlayerTradePointSavedData();
        UUID owner = UUID.randomUUID();
        for (int i = 0; i < maximum; i++)
            assertTrue(data.register(UUID.randomUUID(), owner, "minecraft:overworld", BlockPos.ZERO.east(i), maximum));
        assertEquals(3, data.countOwned(owner));
        assertFalse(data.register(UUID.randomUUID(), owner, "minecraft:the_end", BlockPos.ZERO, maximum));
    }

    @Test void oneGlobalQuotaCoversDimensionsAndReloadsWithoutLoadingCores() {
        var data = new PlayerTradePointSavedData();
        UUID owner = UUID.randomUUID(), first = UUID.randomUUID();
        assertTrue(data.register(first, owner, "minecraft:overworld", BlockPos.ZERO, 1));
        assertFalse(data.register(UUID.randomUUID(), owner, "minecraft:the_nether", BlockPos.ZERO, 1));
        var restored = PlayerTradePointSavedData.load(data.save(new CompoundTag(), null), null);
        assertEquals(1, restored.countOwned(owner));
        assertFalse(restored.canRegister(null, owner, 1));
        assertTrue(restored.register(first, owner, "minecraft:the_nether", new BlockPos(9, 8, 7), 1));
        assertEquals(1, restored.countOwned(owner), "Relocating/reloading one ID double-counted it");
    }

    @Test void configurableQuotaAndRemovalPermitImmediateReplacement() {
        var data = new PlayerTradePointSavedData();
        UUID owner = UUID.randomUUID(), first = UUID.randomUUID(), second = UUID.randomUUID();
        assertTrue(data.register(first, owner, "minecraft:overworld", BlockPos.ZERO, 2));
        assertTrue(data.register(second, owner, "minecraft:the_end", BlockPos.ZERO, 2));
        assertFalse(data.canRegister(null, owner, 2));
        assertTrue(data.canRegister(null, UUID.randomUUID(), 1));
        data.remove(first);
        data.remove(first);
        assertEquals(1, data.countOwned(owner));
        assertTrue(data.register(UUID.randomUUID(), owner, "minecraft:overworld", BlockPos.ZERO, 2));
        assertEquals(2, data.countOwned(owner));
    }

    @Test void loweringQuotaPreservesRegisteredCoresAndOwnershipChangesDoNotLeakCounts() {
        var data = new PlayerTradePointSavedData();
        UUID owner = UUID.randomUUID(), other = UUID.randomUUID();
        UUID first = UUID.randomUUID(), second = UUID.randomUUID();
        assertTrue(data.register(first, owner, "minecraft:overworld", BlockPos.ZERO, 2));
        assertTrue(data.register(second, owner, "minecraft:overworld", BlockPos.ZERO.east(), 2));
        assertTrue(data.register(second, owner, "minecraft:overworld", BlockPos.ZERO.east(), 1));
        assertFalse(data.canRegister(null, owner, 1));
        assertTrue(data.register(first, other, "minecraft:overworld", BlockPos.ZERO, 1));
        assertEquals(1, data.countOwned(owner));
        assertEquals(1, data.countOwned(other));
        assertFalse(data.register(second, other, "minecraft:overworld", BlockPos.ZERO, 1));
        assertEquals(1, data.countOwned(owner));
    }
    @Test void nearbyIndexUsesDimensionAndRadiusAndSurvivesMoveReloadAndRemoval() {
        var data=new PlayerTradePointSavedData();var owner=UUID.randomUUID();var first=UUID.randomUUID();var foreign=UUID.randomUUID();
        assertTrue(data.register(first,owner,"minecraft:overworld",new BlockPos(-64,20,0),3));
        assertTrue(data.register(foreign,owner,"minecraft:the_nether",new BlockPos(-64,20,0),3));
        assertEquals(java.util.List.of(first),data.nearby("minecraft:overworld",new BlockPos(-1,20,0),63).stream().map(PlayerTradePointSavedData.Entry::id).toList());
        assertTrue(data.nearby("minecraft:overworld",new BlockPos(-1,20,0),62).isEmpty());
        assertTrue(data.register(first,owner,"minecraft:overworld",new BlockPos(128,20,0),3));
        assertTrue(data.nearby("minecraft:overworld",new BlockPos(-64,20,0),1).isEmpty());
        var restored=PlayerTradePointSavedData.load(data.save(new CompoundTag(),null),null);
        assertEquals(1,restored.nearby("minecraft:overworld",new BlockPos(128,20,0),1).size());
        restored.remove(first);assertTrue(restored.nearby("minecraft:overworld",new BlockPos(128,20,0),1).isEmpty());
    }

}
