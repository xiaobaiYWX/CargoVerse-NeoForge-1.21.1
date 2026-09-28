package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.client.gui.CargoAffixIcon;
import cn.or15.cargoverse.client.gui.instrument.*;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRenderLayers;
import cn.or15.cargoverse.client.worldui.terminal.CargoManufacturingPlatformViewState;
import cn.or15.cargoverse.worldui.terminal.CargoManufacturingPlatformDisplaySnapshot;
import cn.or15.cargoverse.worldui.terminal.CargoManufacturingPlatformWorldUi;
import cn.or15.cargoverse.worldui.SurfaceRect;
import cn.or15.cargoverse.trade.CargoClass;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Renders each model-named instrument as an independent, reusable canvas. */
public final class CargoManufacturingPlatformDisplay {
    private static final int CLASS_CANVAS_WIDTH = 128;
    private static final int CLASS_CANVAS_HEIGHT = 96;
    private static final double CLASS_ICON_MAX_SIZE = 18.0D;
    private static final double CLASS_ICON_GAP = 2.0D;
    private static final SplitFlapDisplay PAGE = display(8, "recipe_page");
    private static final SplitFlapDisplay NAME = new SplitFlapDisplay(31,
        SplitFlapDisplay.Alignment.LEFT,
        InstrumentInfo.localized("manufacturing_container_name"));
    private static final SplitFlapDisplay CAPACITY = display(11, "maximum_payload");
    private static final SplitFlapDisplay DURABILITY = display(11, "maximum_durability");
    private static final SplitFlapDisplay MASS = display(11, "empty_container_mass");
    private static final SplitFlapDisplay DISPATCH = display(7, "occupied_dispatch_points");
    private static final SplitFlapDisplay STOCK_NAME = new SplitFlapDisplay(15,
        SplitFlapDisplay.Alignment.LEFT, InstrumentInfo.localized("stock_material"));
    private static final SplitFlapDisplay STOCK_PAGE = display(7, "stock_page");
    private static final SplitFlapDisplay CURRENCY = display(16, "manufacturing_price");
    private static final ItemIconMonitor STOCK_ICON = new ItemIconMonitor(
        InstrumentInfo.localized("stock_material_icon"));
    private static final IconMonitor TRANSPORT_REQUIREMENT_ICON = new IconMonitor(
        InstrumentInfo.localized("satisfied_transport_requirements"));
    private static final StatusLight LIGHT = new StatusLight(
        InstrumentInfo.localized("stock_availability"));
    private static final MicroficheReader CARGO_CLASS = new MicroficheReader(
        InstrumentInfo.localized("cargo_class"));
    private static final MicroficheReader DESCRIPTION = new MicroficheReader(
        InstrumentInfo.localized("container_description"));
    private final InstrumentStateCache<AnimationState> animations =
        new InstrumentStateCache<>(ignored -> new AnimationState());

    public void render(WorldUiRenderContext context,
                       CargoManufacturingPlatformViewState state) {
        var animation = animations.stateFor(state.animationKey());
        String id = context.surfaceId();
        var snapshot = state.snapshot();
        boolean populated = state.bound() && snapshot.recipeCount() > 0;
        if (CargoManufacturingPlatformWorldUi.PAGE.equals(id)) {
            PAGE.renderAnimated(context, populated ? (snapshot.recipeIndex()+1)+"/"+snapshot.recipeCount() : "",
                context.canvasBounds(), WorldUiRenderLayers.CONTENT, animation.page);
        } else if (CargoManufacturingPlatformWorldUi.NAME.equals(id)) {
            NAME.renderAnimated(context, populated ? snapshot.displayName() : state.bound() ? "" : TerminalDisplayText.unbound(),
                context.canvasBounds(), WorldUiRenderLayers.CONTENT, animation.name);
        } else if (CargoManufacturingPlatformWorldUi.CLASS.equals(id)) {
            CARGO_CLASS.renderAnimated(context, populated
                    ? compatibleCargoClasses(snapshot.compatibleCargoClasses())
                    : MicroficheReader.Content.empty(),
                context.canvasBounds(), WorldUiRenderLayers.CONTENT, animation.cargoClass);
        } else if (CargoManufacturingPlatformWorldUi.DESCRIPTION.equals(id)) {
            DESCRIPTION.renderAnimated(context, populated ? description(snapshot.description()) : MicroficheReader.Content.empty(),
                context.canvasBounds(), WorldUiRenderLayers.CONTENT, animation.description);
        } else if (CargoManufacturingPlatformWorldUi.CAPACITY.equals(id)) {
            metric(CAPACITY, context, populated ? capacityValue(snapshot.capacity()) : "", animation.capacity);
        } else if (CargoManufacturingPlatformWorldUi.DURABILITY.equals(id)) {
            metric(DURABILITY, context, populated ? compact(snapshot.maxDurability()) : "", animation.durability);
        } else if (CargoManufacturingPlatformWorldUi.MASS.equals(id)) {
            metric(MASS, context, populated ? compact(snapshot.emptyMass())+"Kpg" : "", animation.mass);
        } else if (CargoManufacturingPlatformWorldUi.DISPATCH.equals(id)) {
            DISPATCH.renderAnimated(context, populated ? Integer.toString(snapshot.dispatchPoints()) : "",
                context.canvasBounds(), WorldUiRenderLayers.CONTENT, animation.dispatch);
        } else if (CargoManufacturingPlatformWorldUi.STOCK_PAGE.equals(id)) {
            STOCK_PAGE.renderAnimated(context, populated ? (snapshot.materialPage()+1)+"/"+snapshot.materialPageCount() : "",
                context.canvasBounds(), WorldUiRenderLayers.CONTENT, animation.stockPage);
        } else if (CargoManufacturingPlatformWorldUi.CURRENCY.equals(id)) {
            CURRENCY.renderAnimated(context, populated ? snapshot.price()+snapshot.currencyName() : "",
                context.canvasBounds(), WorldUiRenderLayers.CONTENT, animation.currency);
        } else {
            renderStockOrDesign(context, snapshot, populated, animation);
        }
    }

    private static void renderStockOrDesign(WorldUiRenderContext context,
                                            CargoManufacturingPlatformDisplaySnapshot snapshot,
                                            boolean populated, AnimationState animation) {
        String id = context.surfaceId();
        for (int i=0;i<3;i++) {
            var row = populated && i < snapshot.materialRows().size() ? snapshot.materialRows().get(i) : null;
            if (CargoManufacturingPlatformWorldUi.STOCK_NAMES.get(i).equals(id)) {
                STOCK_NAME.renderAnimated(context, row == null ? "" : row.label()+" x"+row.count(),
                    context.canvasBounds(), WorldUiRenderLayers.CONTENT, animation.stockNames[i]); return;
            }
            if (CargoManufacturingPlatformWorldUi.STOCK_ICONS.get(i).equals(id)) {
                STOCK_ICON.render(context, materialStack(row), context.canvasBounds(),
                    WorldUiRenderLayers.CONTENT);
                return;
            }
            if (CargoManufacturingPlatformWorldUi.STOCK_LIGHTS.get(i).equals(id)) {
                LIGHT.render(context, StatusLight.State.OFF,
                    context.canvasBounds(), WorldUiRenderLayers.CONTENT); return;
            }
        }
        for (int i=0;i<5;i++) if (CargoManufacturingPlatformWorldUi.SPECIAL_DESIGNS.get(i).equals(id)) {
            var icon = populated && i < snapshot.specialDesigns().size()
                ? CargoAffixIcon.monitorIcon(snapshot.specialDesigns().get(i)) : java.util.Optional.<IconMonitor.Icon>empty();
            if (icon.isPresent()) TRANSPORT_REQUIREMENT_ICON.renderAnimated(
                context, icon.get(), context.canvasBounds(),
                WorldUiRenderLayers.CONTENT, animation.transportRequirements[i]);
            else TRANSPORT_REQUIREMENT_ICON.renderEmpty(context,
                context.canvasBounds(), WorldUiRenderLayers.CONTENT,
                animation.transportRequirements[i]);
            return;
        }
    }

    private static ItemStack materialStack(
        CargoManufacturingPlatformDisplaySnapshot.MaterialRow row) {
        if (row == null) return ItemStack.EMPTY;
        ResourceLocation id = ResourceLocation.tryParse(row.itemId());
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) {
            return ItemStack.EMPTY;
        }
        Item item = BuiltInRegistries.ITEM.get(id);
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    private static void metric(SplitFlapDisplay instrument,
                               WorldUiRenderContext context, String value,
                               SplitFlapDisplay.AnimationState animation) {
        instrument.renderAnimated(context, value, context.canvasBounds(),
            WorldUiRenderLayers.CONTENT, animation);
    }

    static MicroficheReader.Content compatibleCargoClasses(
        java.util.List<String> cargoClasses) {
        if (cargoClasses == null || cargoClasses.isEmpty()) {
            return MicroficheReader.Content.empty();
        }
        java.util.List<SurfaceRect> bounds = compatibleCargoIconBounds(cargoClasses.size());
        java.util.List<MicroficheReader.SimpleIcon> icons =
            new java.util.ArrayList<>(cargoClasses.size());
        for (int index = 0; index < cargoClasses.size(); index++) {
            CargoClass cargoClass = CargoClass.from(cargoClasses.get(index));
            icons.add(new MicroficheReader.SimpleIcon(cargoClass.iconTexture(),
                cargoClass.decalWidth(), cargoClass.decalHeight(), bounds.get(index)));
        }
        return new MicroficheReader.Content(java.util.List.of(), icons);
    }

    static java.util.List<SurfaceRect> compatibleCargoIconBounds(int count) {
        if (count <= 0) return java.util.List.of();
        SurfaceRect viewport = MicroficheReader.contentBounds(
            new SurfaceRect(0, 0, CLASS_CANVAS_WIDTH, CLASS_CANVAS_HEIGHT));
        int columns = Math.min(count, Math.max(1, (int)Math.ceil(Math.sqrt(
            count * viewport.width() / viewport.height()))));
        int rows = (count + columns - 1) / columns;
        double cellWidth = viewport.width() / columns;
        double cellHeight = viewport.height() / rows;
        double iconSize = Math.max(1.0D, Math.min(CLASS_ICON_MAX_SIZE,
            Math.min(cellWidth, cellHeight) - CLASS_ICON_GAP));
        java.util.List<SurfaceRect> bounds = new java.util.ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            int row = index / columns;
            int column = index % columns;
            int rowCount = Math.min(columns, count - row * columns);
            double rowOffset = (viewport.width() - rowCount * cellWidth) * 0.5D;
            double x = rowOffset + column * cellWidth + (cellWidth - iconSize) * 0.5D;
            double y = row * cellHeight + (cellHeight - iconSize) * 0.5D;
            bounds.add(new SurfaceRect(x, y, iconSize, iconSize));
        }
        return java.util.List.copyOf(bounds);
    }

    static String capacityValue(int capacity) { return Math.max(0, capacity) + "t"; }

    static MicroficheReader.Content description(String value) {
        if (value == null || value.isBlank()) return MicroficheReader.Content.empty();
        java.util.List<MicroficheReader.TextLine> lines = new java.util.ArrayList<>();
        for (String manualLine : MicroficheReader.manualLines(value)) {
            int[] codePoints = manualLine.codePoints().toArray();
            if (codePoints.length == 0) {
                lines.add(new MicroficheReader.TextLine(""));
            } else {
                for (int start = 0; start < codePoints.length && lines.size() < 8;
                     start += 32) {
                    lines.add(new MicroficheReader.TextLine(new String(codePoints,
                        start, Math.min(32, codePoints.length - start))));
                }
            }
            if (lines.size() >= 8) break;
        }
        return new MicroficheReader.Content(lines, java.util.List.of());
    }

    private static String compact(double value) {
        double safe=Double.isFinite(value)?Math.max(0,value):0;
        return BigDecimal.valueOf(safe).setScale(safe<100?1:0, RoundingMode.HALF_UP)
            .stripTrailingZeros().toPlainString();
    }
    private static SplitFlapDisplay display(int slots, String purpose) {
        return new SplitFlapDisplay(slots, SplitFlapDisplay.Alignment.RIGHT,
            InstrumentInfo.localized(purpose));
    }

    private static final class AnimationState {
        final SplitFlapDisplay.AnimationState page=PAGE.createAnimationState(), name=NAME.createAnimationState();
        final MicroficheReader.AnimationState cargoClass=CARGO_CLASS.createAnimationState(), description=DESCRIPTION.createAnimationState();
        final SplitFlapDisplay.AnimationState capacity=CAPACITY.createAnimationState(), durability=DURABILITY.createAnimationState(), mass=MASS.createAnimationState();
        final SplitFlapDisplay.AnimationState dispatch=DISPATCH.createAnimationState(), stockPage=STOCK_PAGE.createAnimationState(), currency=CURRENCY.createAnimationState();
        final SplitFlapDisplay.AnimationState[] stockNames={STOCK_NAME.createAnimationState(),STOCK_NAME.createAnimationState(),STOCK_NAME.createAnimationState()};
        final IconMonitor.AnimationState[] transportRequirements={
            TRANSPORT_REQUIREMENT_ICON.createAnimationState(),
            TRANSPORT_REQUIREMENT_ICON.createAnimationState(),
            TRANSPORT_REQUIREMENT_ICON.createAnimationState(),
            TRANSPORT_REQUIREMENT_ICON.createAnimationState(),
            TRANSPORT_REQUIREMENT_ICON.createAnimationState()};
    }
}
