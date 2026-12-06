package cn.or15.cargoverse.playertrade;
import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;
class PlayerTradePointIndexTest {
    @Test void refusesToLoadMalformedOwnershipRowsOrUnknownVersions() {
        var data = new PlayerTradePointSavedData();
        assertTrue(data.register(UUID.randomUUID(), UUID.randomUUID(), "minecraft:overworld", BlockPos.ZERO));
        var saved = data.save(new CompoundTag(), null);
        saved.getList("Entries", Tag.TAG_COMPOUND).getCompound(0).remove("Owner");
        assertThrows(IllegalArgumentException.class, () -> PlayerTradePointSavedData.load(saved, null));
        var unsupported = data.save(new CompoundTag(), null);
        unsupported.putInt("DataVersion", 2);
        assertThrows(IllegalArgumentException.class, () -> PlayerTradePointSavedData.load(unsupported, null));
    }

    @Test void registrationHasNoPerOwnerQuotaAcrossDimensionsAndReloads() {
        var data = new PlayerTradePointSavedData(); var owner = UUID.randomUUID();
        for (int i=0;i<20;i++) assertTrue(data.register(UUID.randomUUID(), owner,
            i%2==0 ? "minecraft:overworld" : "minecraft:the_nether", new BlockPos(i,1,0)));
        var restored=PlayerTradePointSavedData.load(data.save(new CompoundTag(),null),null);
        assertEquals(20,restored.countOwned(owner));
        var entry=restored.entries().getFirst();
        assertTrue(restored.register(entry.id(),owner,"minecraft:the_end",BlockPos.ZERO));
        assertEquals(20,restored.countOwned(owner));
        restored.remove(entry.id()); restored.remove(entry.id()); assertEquals(19,restored.countOwned(owner));
    }
    @Test void nearbyIndexUsesDimensionAndRadiusAndSurvivesMoveReloadAndRemoval() {
        var data=new PlayerTradePointSavedData();var owner=UUID.randomUUID();var first=UUID.randomUUID();var foreign=UUID.randomUUID();
        assertTrue(data.register(first,owner,"minecraft:overworld",new BlockPos(-64,20,0)));
        assertTrue(data.register(foreign,owner,"minecraft:the_nether",new BlockPos(-64,20,0)));
        assertEquals(java.util.List.of(first),data.nearby("minecraft:overworld",new BlockPos(-1,20,0),63).stream().map(PlayerTradePointSavedData.Entry::id).toList());
        assertTrue(data.nearby("minecraft:overworld",new BlockPos(-1,20,0),62).isEmpty());
        assertTrue(data.register(first,owner,"minecraft:overworld",new BlockPos(128,20,0)));
        assertTrue(data.nearby("minecraft:overworld",new BlockPos(-64,20,0),1).isEmpty());
        var restored=PlayerTradePointSavedData.load(data.save(new CompoundTag(),null),null);
        assertEquals(1,restored.nearby("minecraft:overworld",new BlockPos(128,20,0),1).size());
        restored.remove(first);assertTrue(restored.nearby("minecraft:overworld",new BlockPos(128,20,0),1).isEmpty());
    }

}
