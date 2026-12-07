package cn.or15.cargoverse.client;

import net.minecraft.network.chat.Component;
import cn.or15.cargoverse.cargo.CargoInspectionView;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CargoPdaTargetTest {
    private static final BlockPos FIRST = BlockPos.ZERO;
    private static final BlockPos ADJACENT = FIRST.east();

    @Test
    void adjacentBlocksKeepTheDisplayedCargoWhileTheNewQueryIsPending() {
        var target = new CargoPdaTarget.Summary();
        var original = view(17, "32");
        assertEquals(FIRST, target.tick(FIRST));
        target.receive(FIRST, original);

        assertNull(target.tick(ADJACENT)); // Still subject to the minimum query interval.
        assertSame(original, target.view());
        assertEquals(ADJACENT, target.tick(ADJACENT));
        assertSame(original, target.view());

        var refreshed = view(17, "64");
        target.receive(ADJACENT, refreshed);
        assertSame(refreshed, target.view());
        for (int i = 0; i < 7; i++) target.tick(ADJACENT);
        assertSame(refreshed, target.view());
    }

    @Test
    void missesAndLateRepliesCannotExtendTheDisplayHold() {
        var target = new CargoPdaTarget.Summary();
        var original = view(17, "32");
        target.tick(FIRST);
        target.receive(FIRST, original);

        assertNull(target.tick(null));
        assertSame(original, target.view());
        for (int i = 0; i < 7; i++) {
            var hit = ADJACENT.above(i);
            target.tick(hit);
            target.receive(FIRST, original);
            target.receive(hit, null);
            assertSame(original, target.view());
        }
        target.tick(null);
        assertNull(target.view());
    }

    @Test
    void aDifferentCargoReplacesTheBufferedSummaryImmediately() {
        var target = new CargoPdaTarget.Summary();
        var original = view(17, "32");
        target.tick(FIRST);
        target.receive(FIRST, original);

        target.tick(ADJACENT);
        assertEquals(ADJACENT, target.tick(ADJACENT));
        target.receive(ADJACENT, null);
        assertSame(original, target.view());

        for (int i = 0; i < 3; i++) assertNull(target.tick(ADJACENT));
        assertEquals(ADJACENT, target.tick(ADJACENT));
        var other = view(42, "16");
        target.receive(ADJACENT, other);
        assertSame(other, target.view());

        target.clear();
        target.receive(ADJACENT, other);
        assertNull(target.view());
    }

    private static CargoInspectionView view(long id, String quantity) {
        return new CargoInspectionView(id, "Container", Component.translatable("block.minecraft.stone"), "minecraft:stone", quantity,
            "Player", null, "", 0, false, List.of(), List.of());
    }
}
