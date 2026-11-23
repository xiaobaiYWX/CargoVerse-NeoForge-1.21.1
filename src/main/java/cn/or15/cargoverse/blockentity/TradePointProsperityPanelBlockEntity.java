package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.trade.TradePointDefinitionResolver;
import cn.or15.cargoverse.trade.TradePointEconomySavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

public final class TradePointProsperityPanelBlockEntity extends TradePointDisplayPanelBlockEntity {
    private static final Display UNBOUND = new Display("", null, 0, 0, 0, false);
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
        double experience = state == null ? 0 : state.prosperityExperience();
        return new Display(definition.displayName(), definition.manufacturer(), prosperity, experience,
            definition.prosperityRequirementForNextLevel(prosperity), true);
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
                tag.getInt("Prosperity"), tag.getDouble("Experience"), tag.getInt("NextRequirement"), true)
            : UNBOUND;
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        if (display.bound()) {
            tag.putBoolean("Bound", true);
            tag.putString("Name", display.name());
            if (display.manufacturer() != null) tag.putString("Manufacturer", display.manufacturer().toString());
            tag.putInt("Prosperity", display.prosperity());
            tag.putDouble("Experience", display.experience());
            tag.putInt("NextRequirement", display.nextRequirement());
        }
        return tag;
    }

    public record Display(String name, ResourceLocation manufacturer, int prosperity, double experience,
                          int nextRequirement, boolean bound) {
        public boolean maxLevel() {
            return nextRequirement == Integer.MAX_VALUE;
        }

        public double progress() {
            return maxLevel() ? 1 : nextRequirement <= 0 ? 0 : Math.clamp(experience / nextRequirement, 0, 1);
        }
    }
}
