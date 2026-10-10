package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.blockentity.ProductionLineTerminalBlockEntity.SpecialOrderView;
import cn.or15.cargoverse.client.gui.instrument.InstrumentInfo;
import cn.or15.cargoverse.client.gui.instrument.InstrumentStateCache;
import cn.or15.cargoverse.client.gui.instrument.MicroficheReader;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRenderLayers;
import cn.or15.cargoverse.client.worldui.terminal.ProductionLineTerminalViewState;
import cn.or15.cargoverse.specialorder.SpecialOrderDefinition;
import cn.or15.cargoverse.worldui.SurfaceRect;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** A single large microfiche page for the selected special order. */
public final class ProductionLineTerminalMainDisplay {
    private static final MicroficheReader DETAILS = new MicroficheReader(
        InstrumentInfo.localized("special_order_details"));
    private static final SurfaceRect BOUNDS = new SurfaceRect(2, 2, 252, 156);
    private final InstrumentStateCache<MicroficheReader.AnimationState> animations =
        new InstrumentStateCache<>(ignored -> DETAILS.createAnimationState());

    public void render(WorldUiRenderContext context,
                       ProductionLineTerminalViewState state) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(state, "state");
        DETAILS.renderAnimated(context, content(state), BOUNDS,
            WorldUiRenderLayers.CONTENT,
            this.animations.stateFor(state.animationKey()));
    }

    static MicroficheReader.Content content(ProductionLineTerminalViewState state) {
        if (!state.bound()) return lines(Component.translatable(
            "display.cargoverse.special_order.unbound").getString());
        SpecialOrderView order = state.selected();
        if (order == null) return lines(Component.translatable(
            "display.cargoverse.special_order.none").getString());
        List<MicroficheReader.TextLine> rows = new ArrayList<>();
        add(rows, order.displayName());
        add(rows, "");
        add(rows, tr("display.cargoverse.special_order.cargo",
            order.cargoDisplayName()));
        add(rows, tr("display.cargoverse.special_order.container",
            order.containerDisplayName()));
        add(rows, tr("display.cargoverse.special_order.class",
            cargoClassName(order.cargoClass())));
        add(rows, tr("display.cargoverse.special_order.destination",
            order.destinationName()));
        add(rows, tr("display.cargoverse.special_order.distance",
            Math.round(order.distance())));
        add(rows, tr("display.cargoverse.special_order.time",
            order.timeLimitTicks() <= 0
                ? tr("display.cargoverse.special_order.unlimited")
                : formatTime(order.timeLimitTicks())));
        add(rows, tr("display.cargoverse.special_order.mass",
            number(order.totalMass())));
        add(rows, tr("display.cargoverse.special_order.integrity",
            number(order.initialIntegrity())));
        add(rows, "");
        add(rows, tr("display.cargoverse.special_order.reward_vb",
            order.voidBytes()));
        add(rows, tr("display.cargoverse.special_order.reward_xp",
            order.licenseExperience()));
        add(rows, tr("display.cargoverse.special_order.reward_reputation",
            order.manufacturerReputation()));
        if (!order.itemRewards().isEmpty()) {
            add(rows, tr("display.cargoverse.special_order.reward_items",
                String.join(", ", order.itemRewards().stream()
                    .map(ProductionLineTerminalMainDisplay::itemRewardName)
                    .toList())));
        }
        if (!order.constraints().isEmpty()) {
            add(rows, "");
            add(rows, tr("display.cargoverse.special_order.constraints",
                String.join(", ", order.constraints().stream()
                    .map(ProductionLineTerminalMainDisplay::constraintName).toList())));
        }
        return new MicroficheReader.Content(rows, List.of());
    }

    private static MicroficheReader.Content lines(String value) {
        return new MicroficheReader.Content(List.of(
            new MicroficheReader.TextLine(value)), List.of());
    }

    private static void add(List<MicroficheReader.TextLine> rows, String value) {
        rows.add(new MicroficheReader.TextLine(value));
    }

    private static String tr(String key, Object... args) {
        return Component.translatable(key, args).getString();
    }

    private static String cargoClassName(String id) {
        return Component.translatable("cargo_class.cargoverse." + id).getString();
    }

    private static String constraintName(String id) {
        int separator = id.indexOf(':');
        String namespace = separator < 0 ? "cargoverse" : id.substring(0, separator);
        String path = separator < 0 ? id : id.substring(separator + 1);
        return Component.translatable("constraint." + namespace + '.' + path + ".name")
            .getString();
    }

    private static String itemRewardName(
        SpecialOrderDefinition.ResolvedItemReward reward) {
        if (!BuiltInRegistries.ITEM.containsKey(reward.item())) {
            return reward.item() + " x" + reward.count();
        }
        return new ItemStack(BuiltInRegistries.ITEM.get(reward.item()))
            .getHoverName().getString() + " x" + reward.count();
    }

    static String formatTime(int ticks) {
        long seconds = Math.max(0L, ticks / 20L);
        return "%02d:%02d".formatted(seconds / 60L, seconds % 60L);
    }

    static String number(double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }
}
