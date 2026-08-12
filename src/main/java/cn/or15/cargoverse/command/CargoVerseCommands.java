package cn.or15.cargoverse.command;

import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.blockentity.CargoDockingPhysicsMonitor;
import cn.or15.cargoverse.cargo.CargoAffixHelper;
import cn.or15.cargoverse.cargo.CargoDefinition;
import cn.or15.cargoverse.cargo.CargoDefinitionReloadListener;
import cn.or15.cargoverse.cargo.CargoRuntimeSavedData;
import cn.or15.cargoverse.cargo.CargoInstanceSnapshot;
import cn.or15.cargoverse.ship.CargoDefinitionSpawner;
import cn.or15.cargoverse.trade.CargoShippingLicenseSavedData;
import cn.or15.cargoverse.trade.PlayerShippingStatsSavedData;
import cn.or15.cargoverse.trade.CargoType;
import cn.or15.cargoverse.trade.TradePointDayProcessor;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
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
import net.minecraft.nbt.CompoundTag;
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
                        )))))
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
                .then(Commands.argument("cargoDefinitionId", ResourceLocationArgument.id())
                    .suggests((context, builder) -> suggestCargoDefinitions(builder))
                    .then(Commands.argument("cargoType", StringArgumentType.word())
                        .suggests((context, builder) -> suggestCargoTypes(
                            ResourceLocationArgument.getId(context, "cargoDefinitionId"),
                            builder
                        ))
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                            .executes(context -> summonCargo(
                                context.getSource(),
                                ResourceLocationArgument.getId(context, "cargoDefinitionId"),
                                StringArgumentType.getString(context, "cargoType"),
                                BlockPosArgument.getLoadedBlockPos(context, "pos")
                            )))))));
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

    private static int resetShippingStats(CommandSourceStack source, Collection<ServerPlayer> targets) {
        PlayerShippingStatsSavedData data = PlayerShippingStatsSavedData.get(source.getLevel());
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

    private static int summonCargo(CommandSourceStack source,
                                   ResourceLocation cargoDefinitionId,
                                   String cargoTypeRaw,
                                   BlockPos pos) {
        ServerLevel level = source.getLevel();
        CargoDefinition definition = CargoDefinitionReloadListener.INSTANCE.get(cargoDefinitionId);
        if (definition == null) {
            source.sendFailure(Component.translatable(
                "command.cargoverse.summon.definition_not_found",
                cargoDefinitionId.toString()
            ));
            return 0;
        }

        String cargoType = CargoType.normalize(cargoTypeRaw);
        if (!definition.cargoTypes().containsKey(cargoType)) {
            source.sendFailure(Component.translatable(
                "command.cargoverse.summon.invalid_cargo_type",
                cargoType,
                cargoDefinitionId.toString()
            ));
            return 0;
        }

        CargoDefinition.CargoTypeVariant variant = definition.cargoTypes().get(cargoType);
        String affixes = CargoAffixHelper.serializeAffixIds(variant.affixes());
        UUID ownerId = source.getEntity() instanceof ServerPlayer player
            ? player.getUUID()
            : new UUID(0L, 0L);
        String runtimeId = UUID.randomUUID().toString();

        CargoDefinitionSpawner.SpawnResult result = CargoDefinitionSpawner.spawn(
            level,
            cargoDefinitionId.toString(),
            pos,
            "",
            cargoType,
            runtimeId,
            ownerId.toString(),
            affixes,
            BlockPos.ZERO
        );
        if (!result.success()) {
            source.sendFailure(Component.translatable(
                "command.cargoverse.summon.failed",
                result.message()
            ));
            return 0;
        }

        boolean hasIntegrity = !variant.affixes().isEmpty();
        double initialIntegrity = hasIntegrity ? definition.maxIntegrity() : 0.0D;
        cn.or15.cargoverse.cargo.CargoInstanceRepository.get(level).saveRuntime(new CargoRuntimeSavedData.Entry(
            ownerId, runtimeKey(runtimeId), runtimeId, cargoDefinitionId.toString(), result.shipId(), "active", "",
            level.getGameTime(), System.currentTimeMillis(), new CompoundTag(), initialIntegrity, initialIntegrity,
            CargoInstanceSnapshot.capture(definition, cargoType, result.mass(), "", 0),
            pos.getX(), pos.getY(), pos.getZ()
        ));

        source.sendSuccess(
            () -> Component.translatable(
                "command.cargoverse.summon.success",
                cargoDefinitionId.toString(),
                cargoType,
                pos.getX(),
                pos.getY(),
                pos.getZ(),
                result.shipId()
            ),
            true
        );
        return 1;
    }

    private static CompletableFuture<Suggestions> suggestCargoDefinitions(SuggestionsBuilder builder) {
        return SharedSuggestionProvider.suggest(
            CargoDefinitionReloadListener.INSTANCE.ids(),
            builder
        );
    }

    private static CompletableFuture<Suggestions> suggestCargoTypes(ResourceLocation cargoDefinitionId,
                                                                     SuggestionsBuilder builder) {
        CargoDefinition definition = CargoDefinitionReloadListener.INSTANCE.get(cargoDefinitionId);
        return SharedSuggestionProvider.suggest(
            definition == null ? List.of() : definition.cargoTypes().keySet(),
            builder
        );
    }

    private static long runtimeKey(String runtimeId) {
        try {
            return UUID.fromString(runtimeId).getMostSignificantBits() & Long.MAX_VALUE;
        } catch (IllegalArgumentException ignored) {
            return Math.max(1L, runtimeId.hashCode() & 0x7FFFFFFFL);
        }
    }
}
