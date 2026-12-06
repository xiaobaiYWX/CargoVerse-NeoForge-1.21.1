package cn.or15.cargoverse.client;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.cargo.CargoInfoAccess;
import cn.or15.cargoverse.cargo.CargoInspectionView;
import cn.or15.cargoverse.network.CargoInspectionPacket;
import cn.or15.cargoverse.network.RequestCargoInfoPacket;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Client-side PDA target and its cached summary, shared with the first-person display. */
@EventBusSubscriber(modid = CargoVerseMod.MOD_ID, value = Dist.CLIENT)
public final class CargoPdaTarget {
    private static final Summary SUMMARY = new Summary();
    private static ClientLevel level;

    private CargoPdaTarget() {}

    public static void receive(CargoInspectionPacket packet) {
        var mc = Minecraft.getInstance();
        var active = activeLevel(mc);
        if (active == null || active != level || !packet.dimension().equals(active.dimension().location())
            || !packet.pos().equals(hitPosition(mc))) return;
        SUMMARY.receive(packet.pos(), packet.view());
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        var active = activeLevel(mc);
        if (level != active) SUMMARY.clear();
        level = active;
        if (active == null) return;

        var requested = SUMMARY.tick(hitPosition(mc));
        if (requested != null) PacketDistributor.sendToServer(new RequestCargoInfoPacket(requested));
    }

    public static CargoInspectionView currentView() {
        return level != null && level == activeLevel(Minecraft.getInstance()) ? SUMMARY.view() : null;
    }

    private static ClientLevel activeLevel(Minecraft mc) {
        return mc.screen == null && CargoInfoAccess.isHoldingPda(mc.player) ? mc.level : null;
    }

    private static BlockPos hitPosition(Minecraft mc) {
        return mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
            ? hit.getBlockPos() : null;
    }

    static final class Summary {
        private static final int HOLD_TICKS = 8;
        private static final int CACHE_TICKS = 80;
        private static final int MIN_QUERY_TICKS = 2;
        private static final int RETRY_TICKS = 4;
        private static final int REFRESH_TICKS = 10;

        private CargoInspectionView view;
        private BlockPos aimed;
        private boolean confirmed;
        private int remaining;
        private int queryTicks;
        private int refreshTicks;

        BlockPos tick(BlockPos hit) {
            if (remaining > 0 && --remaining == 0) {
                view = null;
                confirmed = false;
            }
            if (queryTicks > 0) queryTicks--;
            if (refreshTicks > 0) refreshTicks--;
            if (!Objects.equals(hit, aimed)) {
                aimed = hit == null ? null : hit.immutable();
                confirmed = false;
                // Moving over unconfirmed blocks does not extend the hold.
                remaining = Math.min(remaining, HOLD_TICKS);
                refreshTicks = 0;
            }
            if (aimed == null || queryTicks > 0 || refreshTicks > 0) return null;
            queryTicks = MIN_QUERY_TICKS;
            refreshTicks = confirmed ? REFRESH_TICKS : RETRY_TICKS;
            return aimed;
        }

        void receive(BlockPos pos, CargoInspectionView reply) {
            if (!pos.equals(aimed)) return;
            confirmed = reply != null;
            if (confirmed) {
                // The renderer keeps its scroll phase when this reply carries the displayed cargo ID.
                view = reply;
                remaining = CACHE_TICKS;
            } else {
                remaining = Math.min(remaining, HOLD_TICKS);
                refreshTicks = Math.min(refreshTicks, RETRY_TICKS);
            }
        }

        CargoInspectionView view() {
            return view;
        }

        void clear() {
            view = null;
            aimed = null;
            confirmed = false;
            remaining = queryTicks = refreshTicks = 0;
        }
    }
}
