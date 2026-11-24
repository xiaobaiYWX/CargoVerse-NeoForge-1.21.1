package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.cargo.content.CargoMeasure;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.trade.TradePointDayProcessor;
import cn.or15.cargoverse.trade.TradePointDefinition;
import cn.or15.cargoverse.trade.TradePointDefinitionResolver;
import cn.or15.cargoverse.trade.TradePointEconomySavedData;
import cn.or15.cargoverse.trade.TradePointPricingService;
import cn.or15.cargoverse.trade.TradePointState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** A read-only public quotation. Clients only receive the card currently on the screen. */
public final class TradePointCommodityPanelBlockEntity extends TradePointDisplayPanelBlockEntity {
    private static final int CARD_DURATION_TICKS = 100;
    private static final Display UNBOUND = new Display(false, null, null);
    private Display display = UNBOUND;
    private Slide slide;

    public TradePointCommodityPanelBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TRADE_POINT_COMMODITY_PANEL.get(), pos, state);
    }

    public Display display() {
        return display;
    }

    public Slide slide() {
        return slide;
    }

    @Override protected boolean refreshDisplay(ServerLevel level) {
        Display next = readDisplay(level);
        if (display.equals(next)) return false;
        display = next;
        return true;
    }

    private Display readDisplay(ServerLevel level) {
        String id = boundTradePointInstanceId();
        if (id.isBlank()) return UNBOUND;
        var definition = TradePointDefinitionResolver.resolveBound(level, id).orElse(null);
        if (definition == null) return UNBOUND;

        long time = level.getGameTime();
        var state = TradePointEconomySavedData.get(level).currentState(id);
        if (state == null || state.lastActivityDay() < time / definition.ticksPerDay()) {
            state = TradePointDayProcessor.recoveredState(level, id);
        }
        return new Display(true, definition.manufacturer(), currentOffer(state, definition, time));
    }

    private static Offer currentOffer(TradePointState state, TradePointDefinition definition, long gameTime) {
        var sales = state.sales();
        var acquisitions = state.acquisitions();
        int salesCount = sales.size();
        int offerCount = salesCount + acquisitions.size();
        if (offerCount == 0) return null;

        int index = Math.floorMod(gameTime / CARD_DURATION_TICKS, offerCount);
        if (index < salesCount) {
            var row = sales.get(index);
            double modifier = TradePointPricingService.currentBuyModifier(state, definition, row.cargoGood().toString());
            return new Offer(row.cargoGood(), false, publicPrice(row.unitPrice(), modifier));
        }
        var row = acquisitions.get(index - salesCount);
        double modifier = TradePointPricingService.currentSellModifier(state, definition, row.cargoGood().toString());
        return new Offer(row.cargoGood(), true, publicPrice(row.unitPrice(), modifier));
    }

    private static int publicPrice(int basePrice, double marketModifier) {
        try {
            // A complete operation has the same denominator and numerator for every cargo medium.
            return CargoMeasure.ITEMS.priceFor(1, basePrice, marketModifier);
        } catch (ArithmeticException overflow) {
            return Integer.MAX_VALUE;
        }
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        if (!display.bound()) return tag;
        tag.putBoolean("Bound", true);
        if (display.manufacturer() != null) tag.putString("Manufacturer", display.manufacturer().toString());
        if (display.offer() != null) {
            tag.putString("CargoGood", display.offer().cargoGood().toString());
            tag.putBoolean("Acquisition", display.offer().acquisition());
            tag.putInt("Price", display.offer().price());
        }
        return tag;
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (!tag.getBoolean("Bound")) {
            receiveDisplay(UNBOUND);
            return;
        }
        var manufacturer = parseOptionalId(tag.getString("Manufacturer"));
        var cargoGood = parseOptionalId(tag.getString("CargoGood"));
        var offer = cargoGood == null ? null : new Offer(cargoGood, tag.getBoolean("Acquisition"), tag.getInt("Price"));
        receiveDisplay(new Display(true, manufacturer, offer));
    }

    private void receiveDisplay(Display next) {
        if (level != null && level.isClientSide) {
            Offer oldOffer = display.offer();
            Offer newOffer = next.offer();
            if (oldOffer == null || newOffer == null) {
                slide = null;
            } else if (!oldOffer.cargoGood().equals(newOffer.cargoGood())
                || oldOffer.acquisition() != newOffer.acquisition()) {
                slide = new Slide(display, level.getGameTime());
            }
        }
        display = next;
    }

    private static ResourceLocation parseOptionalId(String id) {
        return id.isEmpty() ? null : ResourceLocation.tryParse(id);
    }

    public record Slide(Display previous, long startTick) {}
    public record Display(boolean bound, ResourceLocation manufacturer, Offer offer) {}
    public record Offer(ResourceLocation cargoGood, boolean acquisition, int price) {}
}
