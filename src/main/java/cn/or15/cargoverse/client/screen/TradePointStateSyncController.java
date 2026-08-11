package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.ClientTerminalClock;
import cn.or15.cargoverse.network.RequestTradePointStateSyncPacket;
import cn.or15.cargoverse.network.dto.TradePointSnapshot;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.network.PacketDistributor;

final class TradePointStateSyncController {
    private final BlockPos blockPos;
    private final ClientTerminalClock clock = new ClientTerminalClock();
    private TradePointSnapshot snapshot;
    private long syncedTicksToNextDay;
    private int requestCooldown;

    TradePointStateSyncController(BlockPos blockPos, TradePointSnapshot snapshot) {
        this.blockPos = blockPos;
        apply(snapshot);
    }

    void tick() {
        if (this.requestCooldown > 0) this.requestCooldown--;
        if (this.requestCooldown <= 0) request();
    }

    void apply(TradePointSnapshot snapshot) {
        if (snapshot == null) return;
        this.snapshot = snapshot;
        this.syncedTicksToNextDay = Math.max(0L, snapshot.ticksToNextDay());
        this.clock.sync();
    }

    TradePointSnapshot snapshot() { return this.snapshot; }
    long remainingTicks() { return this.clock.remainingTicks(this.syncedTicksToNextDay); }

    private void request() {
        this.requestCooldown = 60;
        PacketDistributor.sendToServer(new RequestTradePointStateSyncPacket(this.blockPos));
    }
}
