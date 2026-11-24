package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.trade.TradePointDefinitionResolver;
import cn.or15.cargoverse.trade.TradePointEconomySavedData;
import cn.or15.cargoverse.trade.TradePointSupplyService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

public final class TradePointProsperityPanelBlockEntity extends TradePointDisplayPanelBlockEntity {
    private static final Display UNBOUND = new Display("", null, 0, 0, false, false, false);
    private Display display = UNBOUND;
    // The aliased chart table block entity could contain a player's filled map.
    private ItemStack legacyMap = ItemStack.EMPTY;

    public TradePointProsperityPanelBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TRADE_POINT_PROSPERITY_PANEL.get(), pos, state);
    }

    public Display display() { return display; }

    public ItemStack takeLegacyMap() {
        ItemStack stack = legacyMap;
        legacyMap = ItemStack.EMPTY;
        return stack;
    }

    @Override protected boolean refreshDisplay(ServerLevel level) {
        Display next = readDisplay(level);
        if (display.equals(next)) return false;
        display = next;
        return true;
    }

    private Display readDisplay(ServerLevel level) {
        String instanceId = boundTradePointInstanceId();
        if (instanceId.isBlank()) return UNBOUND;
        var definition = TradePointDefinitionResolver.resolveBound(level, instanceId).orElse(null);
        if (definition == null) return UNBOUND;
        var state = TradePointEconomySavedData.get(level).currentState(instanceId);
        int prosperity = state == null ? definition.initialProsperityLevel() : state.prosperityLevel();
        boolean maxLevel = prosperity >= definition.maxProsperityLevel();
        double progress = maxLevel ? 1 : state == null ? 0 : TradePointSupplyService.progress(definition, state);
        return new Display(definition.displayName(), definition.manufacturer(), prosperity, progress,
            maxLevel, definition.supplyTable() != null, true);
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!legacyMap.isEmpty()) tag.put("Map", legacyMap.save(registries));
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        legacyMap = ItemStack.parseOptional(registries, tag.getCompound("Map"));
        String manufacturer = tag.getString("Manufacturer");
        display = tag.getBoolean("Bound")
            ? new Display(tag.getString("Name"), manufacturer.isBlank() ? null : ResourceLocation.tryParse(manufacturer),
                tag.getInt("Prosperity"), tag.getDouble("Progress"), tag.getBoolean("MaxLevel"), tag.getBoolean("Supply"), true)
            : UNBOUND;
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        if (display.bound()) {
            tag.putBoolean("Bound", true);
            tag.putString("Name", display.name());
            if (display.manufacturer() != null) tag.putString("Manufacturer", display.manufacturer().toString());
            tag.putInt("Prosperity", display.prosperity());
            tag.putDouble("Progress", display.progress());
            tag.putBoolean("MaxLevel", display.maxLevel());
            tag.putBoolean("Supply", display.hasSupply());
        }
        return tag;
    }

    public record Display(String name, ResourceLocation manufacturer, int prosperity, double progress,
                          boolean maxLevel, boolean hasSupply, boolean bound) {}
}
