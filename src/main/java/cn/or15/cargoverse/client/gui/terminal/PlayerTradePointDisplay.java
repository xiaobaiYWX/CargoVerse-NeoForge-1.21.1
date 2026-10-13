package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.client.gui.instrument.CompactPercentageBar;
import cn.or15.cargoverse.client.gui.instrument.DeltaIndicator;
import cn.or15.cargoverse.client.gui.instrument.InstrumentInfo;
import cn.or15.cargoverse.client.gui.instrument.InstrumentStateCache;
import cn.or15.cargoverse.client.gui.instrument.SplitFlapDisplay;
import cn.or15.cargoverse.client.gui.instrument.StatusLight;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRenderLayers;
import cn.or15.cargoverse.client.worldui.terminal.PlayerTradePointViewState;
import cn.or15.cargoverse.item.VoidSettlementUnitItem;
import cn.or15.cargoverse.playertrade.PlayerTradePointComponentType;
import cn.or15.cargoverse.worldui.terminal.PlayerTradePointWorldUi;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/** Draws the core name, readiness, ownership and financial instruments. */
public final class PlayerTradePointDisplay {
    private static final SplitFlapDisplay STATUS = flap(16,
        "player_trade_point_status");
    private static final SplitFlapDisplay THROUGHPUT = flap(19,
        "player_trade_point_throughput");
    private static final SplitFlapDisplay TOTAL_TRADE = flap(19,
        "player_trade_point_total_trade");
    private static final SplitFlapDisplay OWNER = flap(19,
        "player_trade_point_owner");
    private static final SplitFlapDisplay BALANCE = flap(19,
        "player_trade_point_balance");
    private static final StatusLight COMPONENT = new StatusLight(
        InstrumentInfo.localized("player_trade_point_component"));
    private static final CompactPercentageBar BALANCE_PERCENT =
        new CompactPercentageBar(InstrumentInfo.localized(
            "player_trade_point_balance_percent"));
    private static final DeltaIndicator PROFIT = new DeltaIndicator(7, 2,
        InstrumentInfo.localized("player_trade_point_net_profit"));
    private final InstrumentStateCache<AnimationState> animations =
        new InstrumentStateCache<>(ignored -> new AnimationState());

    public void render(WorldUiRenderContext context,
                       PlayerTradePointViewState state) {
        String surface = context.surfaceId();
        AnimationState animation = animations.stateFor(state.animationKey());
        if (PlayerTradePointWorldUi.STATUS.equals(surface)) {
            STATUS.renderAnimated(context, tradePointStatus(state),
                context.canvasBounds(), WorldUiRenderLayers.CONTENT,
                animation.status);
            return;
        }
        PlayerTradePointComponentType type = PlayerTradePointWorldUi.COMPONENTS
            .stream().filter(component -> component.surfaceId().equals(surface))
            .map(PlayerTradePointWorldUi.ComponentInstrument::type)
            .findFirst().orElse(null);
        if (type != null) {
            boolean ready = (state.readinessMask()
                & PlayerTradePointBlockEntity.componentBit(type)) != 0;
            COMPONENT.render(context, componentLabel(type), ready
                    ? StatusLight.State.GREEN : StatusLight.State.RED,
                context.canvasBounds(), WorldUiRenderLayers.CONTENT);
            return;
        }
        if (PlayerTradePointWorldUi.THROUGHPUT.equals(surface)) {
            THROUGHPUT.renderAnimated(context,
                throughputValue(state.totalCargoThroughput()),
                context.canvasBounds(), WorldUiRenderLayers.CONTENT,
                animation.throughput);
            return;
        }
        if (PlayerTradePointWorldUi.TOTAL_TRADE.equals(surface)) {
            TOTAL_TRADE.renderAnimated(context, value(state.totalTradeValue()),
                context.canvasBounds(), WorldUiRenderLayers.CONTENT,
                animation.totalTrade);
            return;
        }
        if (PlayerTradePointWorldUi.OWNER.equals(surface)) {
            OWNER.renderAnimated(context, state.ownerName().isBlank()
                    ? "---" : state.ownerName(), context.canvasBounds(),
                WorldUiRenderLayers.CONTENT, animation.owner);
            return;
        }
        if (PlayerTradePointWorldUi.BALANCE.equals(surface)) {
            BALANCE.renderAnimated(context, value(state.walletBalance()),
                context.canvasBounds(), WorldUiRenderLayers.CONTENT,
                animation.balance);
            return;
        }
        if (PlayerTradePointWorldUi.BALANCE_PERCENT.equals(surface)) {
            BALANCE_PERCENT.render(context,
                state.walletBalance() / (double)VoidSettlementUnitItem.MAX_BALANCE,
                context.canvasBounds(), WorldUiRenderLayers.CONTENT);
            return;
        }
        if (PlayerTradePointWorldUi.NET_PROFIT.equals(surface)) {
            double normalized = Math.clamp(state.netProfit()
                / (double)VoidSettlementUnitItem.MAX_BALANCE, -1.0D, 1.0D);
            PROFIT.renderAnimated(context, normalized, state.netProfit(), "VB",
                context.canvasBounds(), WorldUiRenderLayers.CONTENT,
                animation.profit);
        }
    }

    private static SplitFlapDisplay flap(int slots, String purpose) {
        return new SplitFlapDisplay(slots, SplitFlapDisplay.Alignment.LEFT,
            InstrumentInfo.localized(purpose));
    }

    private static String value(long value) {
        if (value > 999_999_999L) return "999999999+";
        return String.format(Locale.ROOT, "%d VB", value);
    }

    private static String throughputValue(long value) {
        return String.format(Locale.ROOT, "%d", Math.max(0L, value));
    }

    private static Component componentLabel(PlayerTradePointComponentType type) {
        return Component.translatable(
            "instrument.cargoverse.player_trade_point.component."
                + type.serializedName());
    }

    private static String tradePointStatus(PlayerTradePointViewState state) {
        String key = !PlayerTradePointBlockEntity.hasRequiredComponents(
            state.readinessMask())
            ? "construction" : state.open() ? "trading" : "paused";
        return Component.translatable(
            "instrument.cargoverse.player_trade_point.status." + key).getString();
    }

    private static final class AnimationState {
        final SplitFlapDisplay.AnimationState status = STATUS.createAnimationState();
        final SplitFlapDisplay.AnimationState throughput =
            THROUGHPUT.createAnimationState();
        final SplitFlapDisplay.AnimationState totalTrade =
            TOTAL_TRADE.createAnimationState();
        final SplitFlapDisplay.AnimationState owner = OWNER.createAnimationState();
        final SplitFlapDisplay.AnimationState balance = BALANCE.createAnimationState();
        final DeltaIndicator.AnimationState profit = PROFIT.createAnimationState();
    }
}
