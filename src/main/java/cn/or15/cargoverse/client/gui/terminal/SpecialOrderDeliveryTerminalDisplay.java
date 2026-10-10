package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.blockentity.SpecialOrderTerminalBlockEntity.DeliveryOrderView;
import cn.or15.cargoverse.client.gui.instrument.InstrumentInfo;
import cn.or15.cargoverse.client.gui.instrument.InstrumentStateCache;
import cn.or15.cargoverse.client.gui.instrument.MicroficheReader;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRenderLayers;
import cn.or15.cargoverse.client.worldui.terminal.SpecialOrderDeliveryTerminalViewState;
import cn.or15.cargoverse.specialorder.SpecialOrderDefinition;
import cn.or15.cargoverse.worldui.SurfaceRect;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Full-face microfiche page for an order waiting at this delivery point. */
public final class SpecialOrderDeliveryTerminalDisplay {
    private static final MicroficheReader READER = new MicroficheReader(
        InstrumentInfo.localized("special_order_delivery"));
    private static final SurfaceRect BOUNDS = new SurfaceRect(2, 2, 252, 132);
    private final InstrumentStateCache<MicroficheReader.AnimationState> animations =
        new InstrumentStateCache<>(ignored -> READER.createAnimationState());

    public void render(WorldUiRenderContext context,
                       SpecialOrderDeliveryTerminalViewState state) {
        READER.renderAnimated(context, content(state), BOUNDS,
            WorldUiRenderLayers.CONTENT, animations.stateFor(state.animationKey()));
    }

    static MicroficheReader.Content content(SpecialOrderDeliveryTerminalViewState state) {
        if (!state.bound()) return one("display.cargoverse.special_order.unbound");
        DeliveryOrderView order = state.selected();
        if (order == null) return one("display.cargoverse.special_order.delivery_none");
        List<MicroficheReader.TextLine> rows = new ArrayList<>();
        add(rows, order.displayName());
        add(rows, "");
        add(rows, tr("display.cargoverse.special_order.cargo", order.cargoDisplayName()));
        add(rows, tr("display.cargoverse.special_order.container", order.containerDisplayName()));
        add(rows, tr("display.cargoverse.special_order.class", cargoClassName(order.cargoClass())));
        add(rows, tr("display.cargoverse.special_order.mass", number(order.totalMass())));
        add(rows, tr("display.cargoverse.special_order.integrity", number(order.initialIntegrity())));
        add(rows, tr("display.cargoverse.special_order.remaining_time",
            order.remainingTicks() < 0L
                ? tr("display.cargoverse.special_order.unlimited")
                : ProductionLineTerminalMainDisplay.formatTime((int) Math.min(
                    Integer.MAX_VALUE, order.remainingTicks()))));
        add(rows, "");
        add(rows, tr("display.cargoverse.special_order.reward_vb", order.voidBytes()));
        add(rows, tr("display.cargoverse.special_order.reward_xp", order.licenseExperience()));
        add(rows, tr("display.cargoverse.special_order.reward_reputation",
            order.manufacturerReputation()));
        if (!order.itemRewards().isEmpty()) {
            add(rows, tr("display.cargoverse.special_order.reward_items",
                String.join(", ", order.itemRewards().stream()
                    .map(SpecialOrderDeliveryTerminalDisplay::itemRewardName)
                    .toList())));
        }
        add(rows, "");
        add(rows, tr("display.cargoverse.special_order.delivery_page",
            state.selectedOrder() + 1, state.orders().size()));
        return new MicroficheReader.Content(rows, List.of());
    }

    private static MicroficheReader.Content one(String key) {
        return new MicroficheReader.Content(List.of(
            new MicroficheReader.TextLine(Component.translatable(key).getString())), List.of());
    }
    private static void add(List<MicroficheReader.TextLine> rows, String text) {
        rows.add(new MicroficheReader.TextLine(text));
    }
    private static String tr(String key, Object... args) {
        return Component.translatable(key, args).getString();
    }
    private static String cargoClassName(String id) {
        return Component.translatable("cargo_class.cargoverse." + id).getString();
    }
    private static String number(double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }
    private static String itemRewardName(
        SpecialOrderDefinition.ResolvedItemReward reward) {
        if (!BuiltInRegistries.ITEM.containsKey(reward.item())) {
            return reward.item() + " x" + reward.count();
        }
        return new ItemStack(BuiltInRegistries.ITEM.get(reward.item()))
            .getHoverName().getString() + " x" + reward.count();
    }
}
