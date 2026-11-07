package cn.or15.cargoverse.command;

import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.blockentity.CargoDockingPhysicsMonitor;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoContainerSnapshot;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoLoad;
import cn.or15.cargoverse.cargo.CargoLevel;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.player.PlayerProfileDefinition;
import cn.or15.cargoverse.player.PlayerProfileDefinitionReloadListener;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import cn.or15.cargoverse.ship.CargoContainerSpawner;
import cn.or15.cargoverse.ship.CargoContainerSpawnResult;
import cn.or15.cargoverse.trade.CargoContainerOfferService;
import cn.or15.cargoverse.trade.CargoLoadingService;
import cn.or15.cargoverse.trade.CargoShippingLicenseSavedData;
import cn.or15.cargoverse.trade.PlayerShippingStyleSavedData;
import cn.or15.cargoverse.trade.TradePointDayProcessor;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.ryanhcode.sable.api.command.SubLevelArgumentType;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class CargoVerseCommands {
    private CargoVerseCommands() {
    }

    public static void register(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("cargoverse")
            .requires(source -> source.hasPermission(2))
            .then(Commands.literal("logistics")
                .executes(context -> logisticsDiagnostics(context.getSource())))
            .then(Commands.literal("license")
                .then(Commands.literal("reset")
                    .executes(context -> reset(
                        context.getSource(),
                        List.of(context.getSource().getPlayerOrException())
                    ))
                    .then(Commands.argument("targets", EntityArgument.players())
                        .executes(context -> reset(
                            context.getSource(),
                            EntityArgument.getPlayers(context, "targets")
                        ))))
                .then(Commands.literal("set")
                    .then(Commands.argument("level", StringArgumentType.word())
                        .suggests((context, builder) ->
                            suggestLicenseLevels(builder))
                        .executes(context -> setLicenseLevel(
                            context.getSource(),
                            List.of(context.getSource().getPlayerOrException()),
                            StringArgumentType.getString(context, "level")
                        ))
                        .then(Commands.argument("targets",
                                EntityArgument.players())
                            .executes(context -> setLicenseLevel(
                                context.getSource(),
                                EntityArgument.getPlayers(context, "targets"),
                                StringArgumentType.getString(context,
                                    "level")
                            ))))))
            .then(Commands.literal("shipping_stats")
                .then(Commands.literal("reset")
                    .executes(context -> resetShippingStats(
                        context.getSource(),
                        List.of(context.getSource().getPlayerOrException())
                    ))
                    .then(Commands.argument("targets", EntityArgument.players())
                        .executes(context -> resetShippingStats(
                            context.getSource(),
                            EntityArgument.getPlayers(context, "targets")
                        )))))
            .then(Commands.literal("admin_mode")
                .then(Commands.literal("on")
                    .executes(context -> setAdminMode(
                        context.getSource(),
                        List.of(context.getSource().getPlayerOrException()),
                        true
                    ))
                    .then(Commands.argument("targets", EntityArgument.players())
                        .executes(context -> setAdminMode(
                            context.getSource(),
                            EntityArgument.getPlayers(context, "targets"),
                            true
                        ))))
                .then(Commands.literal("off")
                    .executes(context -> setAdminMode(
                        context.getSource(),
                        List.of(context.getSource().getPlayerOrException()),
                        false
                    ))
                    .then(Commands.argument("targets", EntityArgument.players())
                        .executes(context -> setAdminMode(
                            context.getSource(),
                            EntityArgument.getPlayers(context, "targets"),
                            false
                        )))))
            .then(Commands.literal("trade_point")
                .then(Commands.literal("advance")
                    .then(Commands.argument("tradePointId", StringArgumentType.word())
                        .executes(context -> advanceTradePoint(
                            context.getSource(),
                            StringArgumentType.getString(context, "tradePointId"),
                            1
                        ))
                        .then(Commands.argument("days", IntegerArgumentType.integer(1, 10_000))
                            .executes(context -> advanceTradePoint(
                                context.getSource(),
                                StringArgumentType.getString(context, "tradePointId"),
                                IntegerArgumentType.getInteger(context, "days")
                            ))))))
            .then(Commands.literal("physics")
                .then(Commands.literal("monitor")
                    .then(Commands.argument("structure", SubLevelArgumentType.singleSubLevel())
                        .then(Commands.argument("time", IntegerArgumentType.integer(1, 3600))
                            .executes(context -> monitorPhysics(
                                context.getSource(),
                                SubLevelArgumentType.getSingleSubLevel(context, "structure"),
                                IntegerArgumentType.getInteger(context, "time")
                            ))))))
            .then(Commands.literal("summon")
                .then(Commands.argument("containerDefinitionId", ResourceLocationArgument.id())
                    .suggests((context, builder) -> suggestCargoDefinitions(builder))
                    .then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .executes(context -> summonContainer(
                            context.getSource(),
                            ResourceLocationArgument.getId(context, "containerDefinitionId"),
                            BlockPosArgument.getLoadedBlockPos(context, "pos")
                        )))))
            .then(Commands.literal("container")
                .then(Commands.literal("add_cargo")
                    .then(Commands.argument("containerId",
                            LongArgumentType.longArg(1L))
                        .then(Commands.argument("cargoGoodId",
                                ResourceLocationArgument.id())
                            .suggests((context, builder) ->
                                suggestCargoGoods(builder))
                            .then(Commands.argument("units",
                                    IntegerArgumentType.integer(1, 1_000_000))
                                .executes(context -> addCargo(
                                    context.getSource(),
                                    LongArgumentType.getLong(context,
                                        "containerId"),
                                    ResourceLocationArgument.getId(context,
                                        "cargoGoodId"),
                                    IntegerArgumentType.getInteger(context,
                                        "units")
                                ))))))));
    }

    private static int logisticsDiagnostics(CommandSourceStack source) {
        for (var level : source.getServer().getAllLevels()) {
            var data = cn.or15.cargoverse.playertrade.PlayerTradeLogisticsNetwork.get(level).diagnostics(level);
            source.sendSuccess(() -> Component.literal(String.format(java.util.Locale.ROOT,
                "%s | networks=%d checking=%d drafts=%d visualQueue=%d | events=%d merged=%d ignored=%d | rebuilds=%d/%d stale=%d failed=%d | visited=%d work=%.3fms peakSlice=%.3fms | indexUpdates=%d claimDeltas=%d | serverTick=%d/%d peak=%d time=%.3fms peakTime=%.3fms lastTick=%d/%.3fms | local=%d/%d fallback=%d localVisits=%d full=%d",
                level.dimension().location(), data.networks(), data.paused(), data.rebuilding(), data.pendingVisuals(),
                data.changeEvents(), data.mergedEvents(), data.ignoredEvents(), data.rebuildsCompleted(), data.rebuildsStarted(),
                data.staleDrafts(), data.failedRebuilds(), data.visitedCandidates(), data.workNanos() / 1_000_000.0,
                data.maxSliceNanos() / 1_000_000.0, data.networkIndexUpdates(), data.changedClaimEntries(),
                data.serverTickWork(), data.serverTickBudget(), data.peakTickWork(),
                data.serverTickNanos() / 1_000_000.0, data.serverPeakNanos() / 1_000_000.0,
                data.previousTickWork(), data.previousTickNanos() / 1_000_000.0,
                data.localCompletions(), data.localAttempts(), data.localFallbacks(), data.localVisitedCandidates(), data.fullSearches())), false);
        }
        return 1;
    }

    private static int monitorPhysics(CommandSourceStack source, ServerSubLevel structure, int seconds)
        throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        CargoDockingPhysicsMonitor.start(player, structure.getUniqueId(), seconds);
        return 1;
    }

    private static int reset(CommandSourceStack source, Collection<ServerPlayer> targets) {
        CargoShippingLicenseSavedData data = CargoShippingLicenseSavedData.get(source.getLevel());
        for (ServerPlayer player : targets) {
            data.resetExperience(player.getUUID());
        }

        if (targets.size() == 1) {
            ServerPlayer player = targets.iterator().next();
            source.sendSuccess(
                () -> Component.translatable("command.cargoverse.license.reset.success", player.getDisplayName()),
                true
            );
        } else {
            source.sendSuccess(
                () -> Component.translatable("command.cargoverse.license.reset.multiple", targets.size()),
                true
            );
        }
        return targets.size();
    }

    private static int setLicenseLevel(CommandSourceStack source,
                                       Collection<ServerPlayer> targets,
                                       String rawLevel) {
        String level = CargoLevel.normalize(rawLevel);
        PlayerProfileDefinition.LicenseLevel definition =
            PlayerProfileDefinitionReloadListener.INSTANCE.get().license()
                .levels().stream()
                .filter(candidate -> candidate.level().equals(level))
                .findFirst().orElse(null);
        if (!CargoLevel.isValid(rawLevel)
            || !PlayerProfileDefinition.STANDARD_LEVELS.contains(level)
            || definition == null) {
            source.sendFailure(Component.translatable(
                "command.cargoverse.license.set.invalid_level", rawLevel));
            return 0;
        }

        PlayerShippingProfileSavedData profiles =
            PlayerShippingProfileSavedData.get(source.getLevel());
        CargoShippingLicenseSavedData licenses =
            CargoShippingLicenseSavedData.get(source.getLevel());
        int updated = 0;
        int unregistered = 0;
        ServerPlayer updatedPlayer = null;
        for (ServerPlayer player : targets) {
            if (!profiles.isRegistered(player.getUUID())) {
                unregistered++;
                continue;
            }
            licenses.setExperience(player.getUUID(),
                definition.requiredExperience());
            updated++;
            updatedPlayer = player;
        }

        if (updated == 0) {
            source.sendFailure(Component.translatable(
                "command.cargoverse.license.set.no_registered_targets"));
            return 0;
        }
        if (updated == 1 && targets.size() == 1) {
            ServerPlayer player = updatedPlayer;
            source.sendSuccess(() -> Component.translatable(
                "command.cargoverse.license.set.success",
                player.getDisplayName(), level), true);
        } else {
            int updatedCount = updated;
            int unregisteredCount = unregistered;
            source.sendSuccess(() -> Component.translatable(
                "command.cargoverse.license.set.multiple", updatedCount,
                level, unregisteredCount), true);
        }
        return updated;
    }

    private static int resetShippingStats(CommandSourceStack source, Collection<ServerPlayer> targets) {
        PlayerShippingStyleSavedData data =
            PlayerShippingStyleSavedData.get(source.getLevel());
        for (ServerPlayer player : targets) {
            data.reset(player.getUUID());
        }

        if (targets.size() == 1) {
            ServerPlayer player = targets.iterator().next();
            source.sendSuccess(
                () -> Component.translatable("command.cargoverse.shipping_stats.reset.success", player.getDisplayName()),
                true
            );
        } else {
            source.sendSuccess(
                () -> Component.translatable("command.cargoverse.shipping_stats.reset.multiple", targets.size()),
                true
            );
        }
        return targets.size();
    }

    private static int setAdminMode(CommandSourceStack source, Collection<ServerPlayer> targets, boolean enabled) {
        CargoVerseAdminModeSavedData data = CargoVerseAdminModeSavedData.get(source.getLevel());
        for (ServerPlayer player : targets) {
            data.setEnabled(player.getUUID(), enabled);
        }

        String state = enabled ? "启用" : "关闭";
        if (targets.size() == 1) {
            ServerPlayer player = targets.iterator().next();
            source.sendSuccess(
                () -> Component.literal("已为 " + player.getDisplayName().getString() + " " + state + "通商惠工管理员模式"),
                true
            );
        } else {
            source.sendSuccess(
                () -> Component.literal("已为 " + targets.size() + " 名玩家" + state + "通商惠工管理员模式"),
                true
            );
        }
        return targets.size();
    }

    private static int advanceTradePoint(CommandSourceStack source, String tradePointId, int days) {
        int safeDays = Math.max(1, Math.min(10_000, days));
        if (!TradePointDayProcessor.advanceTradeDays(source.getLevel(), tradePointId, safeDays)) {
            source.sendFailure(Component.translatable("command.cargoverse.trade_point.advance.not_found", tradePointId));
            return 0;
        }
        source.sendSuccess(
            () -> Component.translatable("command.cargoverse.trade_point.advance.success", tradePointId, safeDays),
            true
        );
        return safeDays;
    }

    private static int summonContainer(CommandSourceStack source, ResourceLocation containerDefinitionId,
                                       BlockPos pos) {
        ServerLevel level = source.getLevel();
        CargoContainerOfferService.Offer offer = CargoContainerOfferService.resolve(containerDefinitionId.toString())
            .orElse(null);
        if (offer == null) {
            source.sendFailure(Component.translatable(
                "command.cargoverse.summon.definition_not_found",
                containerDefinitionId.toString()
            ));
            return 0;
        }
        UUID ownerId = source.getEntity() instanceof ServerPlayer player
            ? player.getUUID()
            : new UUID(0L, 0L);
        String runtimeId = UUID.randomUUID().toString();
        CargoInstanceRepository repository = CargoInstanceRepository.get(level);
        if (offer.container().isStarter() && repository.ownsStarterContainer(ownerId)) {
            source.sendFailure(Component.translatable("message.cargoverse.builder.starter_owned"));
            return 0;
        }
        long containerId = repository.allocateId();
        CargoContainerSnapshot equipment = new CargoContainerSnapshot(
            offer.displayName(), offer.description(), offer.container().template().toString(),
            offer.manufacturer().id().toString(), offer.container().sizeClass().name(),
            offer.container().dispatchPoints(), offer.stats().capacity(),
            offer.stats().emptyMass(),
            offer.allowedCargoClasses(), offer.capacityProfiles(), "", 0);
        CargoContainerInstance asset = new CargoContainerInstance(
            containerId, ownerId, runtimeId, containerDefinitionId.toString(), equipment,
            CargoLoad.EMPTY, null, "active", "", level.getGameTime(),
            System.currentTimeMillis(), pos, offer.container().isStarter());
        CargoContainerSpawnResult result = CargoContainerSpawner.spawn(
            level, offer, asset, pos);
        if (!result.success()) {
            source.sendFailure(Component.translatable(
                "command.cargoverse.summon.failed",
                result.message()
            ));
            return 0;
        }

        source.sendSuccess(
            () -> Component.translatable(
                "command.cargoverse.summon.success",
                containerDefinitionId.toString(),
                pos.getX(),
                pos.getY(),
                pos.getZ(),
                result.containerId()
            ),
            true
        );
        return 1;
    }

    private static int addCargo(CommandSourceStack source, long containerId,
                                ResourceLocation cargoGoodId, int units) {
        CargoLoadingService.Result result = CargoLoadingService.addCargoAsAdmin(
            source.getLevel(), containerId, cargoGoodId.toString(), units);
        if (!result.success()) {
            source.sendFailure(result.message());
            return 0;
        }
        source.sendSuccess(() -> result.message(), true);
        return result.transferredUnits();
    }

    private static CompletableFuture<Suggestions> suggestCargoDefinitions(SuggestionsBuilder builder) {
        return SharedSuggestionProvider.suggest(
            CargoContainerOfferService.containerIds(),
            builder
        );
    }

    private static CompletableFuture<Suggestions> suggestCargoGoods(
        SuggestionsBuilder builder) {
        return SharedSuggestionProvider.suggest(
            CargoDataReloadListener.INSTANCE.get().goods().stream()
                .map(value -> value.id().toString()),
            builder
        );
    }

    private static CompletableFuture<Suggestions> suggestLicenseLevels(
        SuggestionsBuilder builder) {
        return SharedSuggestionProvider.suggest(
            PlayerProfileDefinitionReloadListener.INSTANCE.get().license()
                .levels().stream()
                .map(PlayerProfileDefinition.LicenseLevel::level),
            builder);
    }
}
