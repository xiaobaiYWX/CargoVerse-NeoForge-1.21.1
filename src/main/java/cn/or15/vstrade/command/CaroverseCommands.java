package cn.or15.vstrade.command;

import cn.or15.vstrade.admin.CaroverseAdminModeSavedData;
import cn.or15.vstrade.trade.CargoShippingLicenseSavedData;
import cn.or15.vstrade.trade.PlayerShippingStatsSavedData;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Collection;
import java.util.List;

public final class CaroverseCommands {
    private CaroverseCommands() {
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
                        ))))));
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
        CaroverseAdminModeSavedData data = CaroverseAdminModeSavedData.get(source.getLevel());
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
}
