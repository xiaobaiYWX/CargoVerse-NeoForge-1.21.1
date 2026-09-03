package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.client.gui.instrument.InstrumentInfo;
import cn.or15.cargoverse.client.gui.instrument.InstrumentStateCache;
import cn.or15.cargoverse.client.gui.instrument.ItemIconMonitor;
import cn.or15.cargoverse.client.gui.instrument.SplitFlapDisplay;
import cn.or15.cargoverse.client.gui.instrument.StatusLight;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRenderLayers;
import cn.or15.cargoverse.client.worldui.terminal.ItemVendingMachineViewState;
import cn.or15.cargoverse.worldui.terminal.ItemVendingMachineWorldUi;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Draws the five-row vending catalog and its summary instruments. */
public final class ItemVendingMachineDisplay {
    private static final SplitFlapDisplay ITEM_NAME = new SplitFlapDisplay(13,
        SplitFlapDisplay.Alignment.LEFT,
        InstrumentInfo.localized("vending_item_name"));
    private static final SplitFlapDisplay STOCK_REMAINING = new SplitFlapDisplay(7,
       SplitFlapDisplay.Alignment.RIGHT,
        InstrumentInfo.localized("vending_stock_remaining"));
    private static final SplitFlapDisplay PRICE = new SplitFlapDisplay(17,
        SplitFlapDisplay.Alignment.RIGHT,
        InstrumentInfo.localized("vending_price"));
    private static final SplitFlapDisplay PAGE = new SplitFlapDisplay(10,
        SplitFlapDisplay.Alignment.RIGHT,
        InstrumentInfo.localized("vending_page"));
    private static final StatusLight SELECTED = new StatusLight(
        InstrumentInfo.localized("vending_selection"));
    private static final ItemIconMonitor ITEM_ICON = new ItemIconMonitor(
        InstrumentInfo.localized("vending_item_icon"));
    private final InstrumentStateCache<AnimationState> animations =
        new InstrumentStateCache<>(ignored -> new AnimationState());

    public void render(WorldUiRenderContext context,
                       ItemVendingMachineViewState state) {
        String surface = context.surfaceId();
        var snapshot = state.snapshot();
        var animation = animations.stateFor(state.animationKey());
        boolean populated = state.bound() && snapshot.offerCount() > 0;
        if (ItemVendingMachineWorldUi.PRICE.equals(surface)) {
            PRICE.renderAnimated(context, populated
                    ? snapshot.totalPrice() + snapshot.currencyName() : "",
                context.canvasBounds(), WorldUiRenderLayers.CONTENT,
                animation.price);
            return;
        }
        if (ItemVendingMachineWorldUi.PAGE.equals(surface)) {
            PAGE.renderAnimated(context, populated
                    ? (snapshot.page() + 1) + "/" + snapshot.pageCount() : "",
                context.canvasBounds(), WorldUiRenderLayers.CONTENT,
                animation.page);
            return;
        }
        for (int index = 0; index < 5; index++) {
            var row = populated && index < snapshot.rows().size()
                ? snapshot.rows().get(index) : null;
            if (ItemVendingMachineWorldUi.ITEM_NAMES.get(index).equals(surface)) {
                String text = row == null
                    ? (!state.bound() && index == 0
                        ? TerminalDisplayText.unbound() : "")
                    : row.itemName();
                ITEM_NAME.renderAnimated(context, text, context.canvasBounds(),
                    WorldUiRenderLayers.CONTENT, animation.names[index]);
                return;
            }
            if (ItemVendingMachineWorldUi.STOCK_REMAINING.get(index).equals(surface)) {
                STOCK_REMAINING.renderAnimated(context,
                    row == null ? "" : row.remainingStock(), context.canvasBounds(),
                    WorldUiRenderLayers.CONTENT, animation.costs[index]);
                return;
            }
            if (ItemVendingMachineWorldUi.SELECTED_LIGHTS.get(index).equals(surface)) {
                StatusLight.State light = row == null || !row.selected()
                    ? StatusLight.State.OFF
                    : row.stockAvailable() ? StatusLight.State.GREEN
                    : StatusLight.State.RED;
                SELECTED.render(context, light, context.canvasBounds(),
                    WorldUiRenderLayers.CONTENT);
                return;
            }
            if (ItemVendingMachineWorldUi.ITEM_ICONS.get(index).equals(surface)) {
                ITEM_ICON.render(context, itemStack(row), context.canvasBounds(),
                    WorldUiRenderLayers.CONTENT);
                return;
            }
        }
    }

    private static ItemStack itemStack(
        cn.or15.cargoverse.worldui.terminal.ItemVendingMachineDisplaySnapshot.Row row) {
        if (row == null) return ItemStack.EMPTY;
        ResourceLocation id = ResourceLocation.tryParse(row.itemId());
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) {
            return ItemStack.EMPTY;
        }
        Item item = BuiltInRegistries.ITEM.get(id);
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    private static final class AnimationState {
        final SplitFlapDisplay.AnimationState[] names = states(ITEM_NAME);
        final SplitFlapDisplay.AnimationState[] costs = states(STOCK_REMAINING);
        final SplitFlapDisplay.AnimationState price = PRICE.createAnimationState();
        final SplitFlapDisplay.AnimationState page = PAGE.createAnimationState();

        private static SplitFlapDisplay.AnimationState[] states(
            SplitFlapDisplay display) {
            return new SplitFlapDisplay.AnimationState[] {
                display.createAnimationState(), display.createAnimationState(),
                display.createAnimationState(), display.createAnimationState(),
                display.createAnimationState()
            };
        }
    }
}
