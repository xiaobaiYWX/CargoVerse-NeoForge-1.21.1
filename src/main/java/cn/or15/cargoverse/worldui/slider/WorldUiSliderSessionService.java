package cn.or15.cargoverse.worldui.slider;

import cn.or15.cargoverse.network.WorldUiSliderSessionPacket;
import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.action.WorldUiActionContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Server-authoritative lifetime and validation for slider value boards. */
public final class WorldUiSliderSessionService {
    private static final double MAX_DISTANCE_SQUARED = 64.0D;
    private static final long TIMEOUT_TICKS = 40L;
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    static synchronized <C extends WorldUiController> boolean begin(
        WorldUiActionContext context, ResourceLocation definitionId,
        Class<C> controllerType, WorldUiSliderInstance instance,
        WorldUiSliderSet.ValueGetter<C> getter,
        WorldUiSliderSet.ValueSetter<C> setter, C controller) {
        double value = getter.get(controller);
        if (!Double.isFinite(value)) return false;
        long token = ThreadLocalRandom.current().nextLong();
        if (token == 0L) token = 1L;
        BlockPos controllerPos = controller.worldUiTargetSnapshot()
            .controllerPos().immutable();
        Session session = new Session(token, context.level().dimension().location(),
            definitionId, controllerPos, instance,
            new TypedBinding<>(controllerType, getter, setter),
            context.level().getGameTime());
        SESSIONS.put(context.player().getUUID(), session);
        PacketDistributor.sendToPlayer(context.player(),
            new WorldUiSliderSessionPacket(token, instance.normalize(value),
                instance.minimum(), instance.maximum(), instance.step()));
        return true;
    }

    public static synchronized void update(ServerPlayer player, long token,
                                           double normalized,
                                           boolean finished) {
        Session session = SESSIONS.get(player.getUUID());
        if (session == null || session.token() != token) return;
        long now = player.serverLevel().getGameTime();
        WorldUiController controller = resolveController(player, session, now);
        if (!Double.isFinite(normalized) || controller == null) {
            end(player);
            return;
        }
        WorldUiTargetSnapshot target = controller.worldUiTargetSnapshot();
        if (!target.controllerPos().equals(session.controllerPos())
            || !target.definitionId().equals(session.definitionId())
            || target.surfaces().stream().noneMatch(surface ->
                surface.surfaceId().equals(session.instance().sliderId()))) {
            end(player);
            return;
        }
        if (!finished) {
            SESSIONS.put(player.getUUID(), session.withLastUpdateTick(now));
            return;
        }
        if (!session.binding().apply(player, controller,
            session.instance().valueAt(normalized))) {
            end(player);
            return;
        }
        end(player);
    }

    /** Clears dropped releases, disconnected players and dimension changes. */
    public static synchronized void tick(MinecraftServer server) {
        SESSIONS.entrySet().removeIf(entry -> {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null) return true;
            Session session = entry.getValue();
            return !session.dimensionId().equals(
                player.serverLevel().dimension().location())
                || player.serverLevel().getGameTime()
                    - session.lastUpdateTick()
                    > TIMEOUT_TICKS;
        });
    }

    private static boolean isLoaded(ServerLevel level, BlockPos pos) {
        return level.hasChunk(SectionPos.blockToSectionCoord(pos.getX()),
            SectionPos.blockToSectionCoord(pos.getZ()));
    }

    private static WorldUiController resolveController(ServerPlayer player,
                                                       Session session,
                                                       long now) {
        ServerLevel level = player.serverLevel();
        if (now - session.lastUpdateTick() > TIMEOUT_TICKS
            || !session.dimensionId().equals(level.dimension().location())
            || !isLoaded(level, session.controllerPos())
            || player.distanceToSqr(Vec3.atCenterOf(session.controllerPos()))
                > MAX_DISTANCE_SQUARED) {
            return null;
        }
        BlockEntity blockEntity = level.getBlockEntity(session.controllerPos());
        return blockEntity instanceof WorldUiController controller
            && controller.isWorldUiStructureValid()
            && controller.isWorldUiInteractionAllowed(player) ? controller : null;
    }

    private static void end(ServerPlayer player) {
        SESSIONS.remove(player.getUUID());
    }

    private interface StoredBinding {
        boolean apply(ServerPlayer player, WorldUiController controller,
                      double value);
    }

    private record TypedBinding<C extends WorldUiController>(
        Class<C> controllerType, WorldUiSliderSet.ValueGetter<C> getter,
        WorldUiSliderSet.ValueSetter<C> setter) implements StoredBinding {
        @Override
        public boolean apply(ServerPlayer player, WorldUiController controller,
                             double value) {
            if (!this.controllerType.isInstance(controller)) return false;
            C typed = this.controllerType.cast(controller);
            double oldValue = this.getter.get(typed);
            if (!Double.isFinite(oldValue)) return false;
            return Math.abs(oldValue - value) < 1.0E-9D
                || this.setter.set(player, typed, value);
        }
    }

    private record Session(long token, ResourceLocation dimensionId,
                           ResourceLocation definitionId,
                           BlockPos controllerPos,
                           WorldUiSliderInstance instance,
                           StoredBinding binding, long lastUpdateTick) {
        private Session withLastUpdateTick(long tick) {
            return new Session(this.token, this.dimensionId, this.definitionId,
                this.controllerPos, this.instance, this.binding, tick);
        }
    }

    private WorldUiSliderSessionService() {
    }
}
