package cn.or15.cargoverse.trademap;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;

/**
 * Common-side bridge used by the chart table block. The client installs the
 * real screen opener during client bootstrap, while a dedicated server keeps
 * the no-op handler and never loads client classes.
 */
public final class TradeMapScreenDispatcher {
    private static volatile Consumer<BlockPos> opener = ignored -> {};

    public static void bind(Consumer<BlockPos> clientOpener) {
        opener = clientOpener == null ? ignored -> {} : clientOpener;
    }

    public static void open(BlockPos controllerPos) {
        opener.accept(controllerPos.immutable());
    }

    private TradeMapScreenDispatcher() {
    }
}
