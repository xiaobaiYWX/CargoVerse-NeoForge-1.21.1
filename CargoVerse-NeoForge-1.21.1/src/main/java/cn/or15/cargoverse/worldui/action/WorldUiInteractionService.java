package cn.or15.cargoverse.worldui.action;

import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.WorldUiDefinitionRegistry;
import cn.or15.cargoverse.worldui.WorldUiHitResolver;
import cn.or15.cargoverse.worldui.WorldUiPart;
import cn.or15.cargoverse.worldui.WorldUiResolvedHit;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.button.WorldUiButtonFeedbackService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Objects;
import java.util.Optional;
import java.util.ArrayList;
import java.util.List;

/**
 * Server-authoritative entry point for direct world interaction. It deliberately
 * does not inspect an open menu and never trusts client-supplied canvas coordinates.
 */
public final class WorldUiInteractionService {
    public static final double DEFAULT_MAX_REACH_SQUARED = 64.0D;
    public static final double DEFAULT_PLANE_TOLERANCE = 1.0D / 16.0D + 1.0E-5D;
    /** Standard gameplay dispatcher shared by every World UI part block. */
    public static final WorldUiInteractionService GLOBAL =
        new WorldUiInteractionService(WorldUiDefinitionRegistry.GLOBAL,
            WorldUiActionRegistry.GLOBAL);
    private static final List<PendingAction> PENDING = new ArrayList<>();

    public static void registerGameEvents(IEventBus bus) {
        bus.addListener((ServerStoppedEvent event) -> PENDING.removeIf(action -> action.server() == event.getServer()));
    }

    public static void tick(MinecraftServer server) {
        for (int i = 0; i < PENDING.size();) {
            var action = PENDING.get(i);
            if (action.server() == server && action.tick() <= server.getTickCount()) {
                PENDING.remove(i).callback().run();
            } else {
                i++;
            }
        }
    }

    private record PendingAction(MinecraftServer server, int tick, Runnable callback) {}

    private final WorldUiDefinitionRegistry definitions;
    private final WorldUiActionRegistry actions;
    private final double maxReachSquared;
    private final double planeTolerance;
    private final cn.or15.cargoverse.worldui.button.WorldUiButtonCooldowns buttonCooldowns =
        new cn.or15.cargoverse.worldui.button.WorldUiButtonCooldowns();
    private final WorldUiActionDeduplicator deduplicator =
        new WorldUiActionDeduplicator();

    public WorldUiInteractionService(WorldUiDefinitionRegistry definitions,
                                     WorldUiActionRegistry actions) {
        this(definitions, actions, DEFAULT_MAX_REACH_SQUARED,
            DEFAULT_PLANE_TOLERANCE);
    }

    public WorldUiInteractionService(WorldUiDefinitionRegistry definitions,
                                     WorldUiActionRegistry actions,
                                     double maxReachSquared,
                                     double planeTolerance) {
        this.definitions = Objects.requireNonNull(definitions, "definitions");
        this.actions = Objects.requireNonNull(actions, "actions");
        if (!Double.isFinite(maxReachSquared) || maxReachSquared <= 0.0D) {
            throw new IllegalArgumentException("maxReachSquared must be finite and positive");
        }
        if (!Double.isFinite(planeTolerance) || planeTolerance < 0.0D) {
            throw new IllegalArgumentException("planeTolerance must be finite and non-negative");
        }
        this.maxReachSquared = maxReachSquared;
        this.planeTolerance = planeTolerance;
    }

    public WorldUiDispatchResult dispatch(ServerPlayer player,
                                           BlockPos clickedPart,
                                           BlockHitResult blockHit) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(clickedPart, "clickedPart");
        Objects.requireNonNull(blockHit, "blockHit");
        ServerLevel level = player.serverLevel();
        if (!blockHit.getBlockPos().equals(clickedPart)) {
            return WorldUiDispatchResult.rejected();
        }
        if (!isLoaded(level, clickedPart)
            || player.distanceToSqr(blockHit.getLocation()) > this.maxReachSquared) {
            return WorldUiDispatchResult.rejected();
        }
        BlockState partState = level.getBlockState(clickedPart);
        if (!(partState.getBlock() instanceof WorldUiPart part)) {
            return WorldUiDispatchResult.pass();
        }
        Optional<BlockPos> controllerResult = part.resolveWorldUiController(
            level, clickedPart, partState);
        if (controllerResult.isEmpty()) return WorldUiDispatchResult.pass();
        BlockPos controllerPos = controllerResult.get();
        if (!isLoaded(level, controllerPos)) {
            return WorldUiDispatchResult.rejected();
        }
        BlockEntity blockEntity = level.getBlockEntity(controllerPos);
        if (!(blockEntity instanceof WorldUiController controller)
            || !controller.isWorldUiStructureValid()
            || !controller.isWorldUiInteractionAllowed(player)) {
            return WorldUiDispatchResult.rejected();
        }
        WorldUiTargetSnapshot target = controller.worldUiTargetSnapshot();
        if (!target.controllerPos().equals(controllerPos)) {
            return WorldUiDispatchResult.rejected();
        }
        Optional<WorldUiResolvedHit> resolved = WorldUiHitResolver.resolveRay(
            this.definitions, target, player.getEyePosition(), player.getLookAngle(),
            Math.sqrt(this.maxReachSquared) + this.planeTolerance);
        if (resolved.isEmpty()) return WorldUiDispatchResult.pass();
        WorldUiActionDeduplicator.Key requestKey =
            new WorldUiActionDeduplicator.Key(player.getUUID(),
                level.dimension().location(), controllerPos,
                resolved.get().region().actionId());
        long gameTime = level.getGameTime();
        if (this.deduplicator.wasAccepted(requestKey, gameTime)) {
            return WorldUiDispatchResult.handled();
        }
        var hit = resolved.get();
        var buttonKey = new cn.or15.cargoverse.worldui.button.WorldUiButtonKey(
            level.dimension().location(), target.definitionId(), controllerPos,
            hit.surface().id(), hit.region().elementId());
        var button = cn.or15.cargoverse.worldui.button.WorldUiButtonRegistry.GLOBAL.get(buttonKey).orElse(null);
        if (button != null && !buttonCooldowns.tryPress(controller, button, gameTime))
            return WorldUiDispatchResult.handled();
        WorldUiButtonFeedbackService.broadcast(level, target, resolved.get());
        var context = new WorldUiActionContext(level, player, clickedPart.immutable(), controller, hit);
        int delay = button == null ? 0 : button.animation().actionDelayTicks();
        WorldUiActionResult result;
        if (delay > 0) {
            var menu = player.containerMenu;
            PENDING.add(new PendingAction(level.getServer(), level.getServer().getTickCount() + delay, () -> {
                if (player.containerMenu == menu && stillValid(context)) actions.execute(context);
            }));
            result = WorldUiActionResult.success();
        } else {
            result = this.actions.execute(context);
        }
        if (result.accepted()) {
            this.deduplicator.markAccepted(requestKey, gameTime);
        }
        // A resolved region is a correctly pressed button even when its domain
        // action has no effect. Sound acknowledges the physical hit, not success.
        player.playNotifySound(button != null && button.animation().pressSound() != null
                ? net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.get(button.animation().pressSound())
                : SoundEvents.UI_BUTTON_CLICK.value(),
            SoundSource.BLOCKS, 0.65F, 1.0F);
        return result.accepted() ? WorldUiDispatchResult.handled()
            : WorldUiDispatchResult.rejected();
    }

    /** A press remains committed when the player looks away, but cannot act on a replaced or inaccessible terminal. */
    private boolean stillValid(WorldUiActionContext context) {
        var player = context.player();
        var level = context.level();
        var pos = context.resolvedHit().hit().controllerPos();
        if (player.isRemoved() || !player.isAlive() || player.isSpectator() || player.level() != level
            || !isLoaded(level, pos) || !isLoaded(level, context.clickedPart())
            || player.distanceToSqr(context.resolvedHit().hit().worldLocation()) > maxReachSquared
            || level.getBlockEntity(pos) != context.controller()
            || !context.controller().isWorldUiStructureValid()
            || !context.controller().isWorldUiInteractionAllowed(player)) return false;
        return true;
    }

    private static boolean isLoaded(ServerLevel level, BlockPos pos) {
        return level.hasChunk(SectionPos.blockToSectionCoord(pos.getX()),
            SectionPos.blockToSectionCoord(pos.getZ()));
    }
}
