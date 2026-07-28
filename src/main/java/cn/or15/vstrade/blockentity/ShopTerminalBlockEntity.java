package cn.or15.vstrade.blockentity;

import cn.or15.vstrade.block.ShopTerminalBlock;
import cn.or15.vstrade.admin.CaroverseAdminModeSavedData;
import cn.or15.vstrade.menu.ShopTerminalMenu;
import cn.or15.vstrade.registry.ModBlockEntities;
import cn.or15.vstrade.shop.ShopDefinition;
import cn.or15.vstrade.shop.ShopDefinitionReloadListener;
import cn.or15.vstrade.trade.CargoShippingLicense;
import cn.or15.vstrade.trade.CargoShippingLicenseSavedData;
import cn.or15.vstrade.trade.TradePointDefinition;
import cn.or15.vstrade.trade.TradePointEconomyHelper;
import cn.or15.vstrade.trade.TradePointIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class ShopTerminalBlockEntity extends BlockEntity implements MenuProvider {
    private static final String CARRY_ON_LOCK = "cargoverse:terminal";
    private String shopDefinitionId = "";
    private String tradePointId = "";
    private String cachedTradePointDefinitionId = "";
    private String stockedDefinitionId = "";
    private String stockedTradePointId = "";
    private int stockedListRefreshTime = 0;
    private int stockedRestockTime = 0;
    private int stockedListCount = -1;
    private int stockedCommoditySignature = 0;
    private int stockedProsperityUnlockSignature = 0;
    private long nextListRefreshGameTime = 0L;
    private long nextRestockGameTime = 0L;
    private final List<Integer> visibleCommodityIndices = new ArrayList<>();
    private final List<Integer> visibleCommodityStock = new ArrayList<>();
    private final List<ItemStack> pendingOutput = new ArrayList<>();

    public ShopTerminalBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.SHOP_TERMINAL.get(), pos, blockState);
    }

    public void open(ServerPlayer player) {
        ShopDefinition definition = ShopDefinitionReloadListener.INSTANCE.get(this.shopDefinitionId);
        syncTradePointDefinitionCache(player.serverLevel());
        ensureVisibleCommodities(definition);
        boolean adminMode = CaroverseAdminModeSavedData.get(player.serverLevel()).isEnabled(player.getUUID());
        int licenseExperience = CargoShippingLicenseSavedData.get(player.serverLevel()).getExperience(player.getUUID());
        String licenseLevel = CargoShippingLicense.progress(licenseExperience).currentLevel();
        player.openMenu(this, buf -> ShopTerminalMenu.writeSnapshot(
            buf,
            this.worldPosition,
            this.shopDefinitionId,
            effectiveTradePointId(),
            definition,
            this.visibleCommodityIndices,
            adminMode,
            licenseLevel,
            index -> definition == null ? 0 : remainingStock(index),
            index -> definition == null ? 0 : resolvedPrice(index, definition)
        ));
    }

    public void useOutputSide(ServerPlayer player) {
        if (this.pendingOutput.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.cargoverse.shop.output.empty"), true);
            return;
        }
        for (ItemStack stack : this.pendingOutput) {
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack remaining = stack.copy();
            if (!player.getInventory().add(remaining) && !remaining.isEmpty()) {
                player.drop(remaining, false);
            } else if (!remaining.isEmpty()) {
                player.drop(remaining, false);
            }
        }
        this.pendingOutput.clear();
        markUpdated();
        player.displayClientMessage(Component.translatable("message.cargoverse.shop.output.claimed"), true);
    }

    public String getShopDefinitionId() {
        return this.shopDefinitionId;
    }

    public void setShopDefinitionId(String shopDefinitionId) {
        setConfig(shopDefinitionId, this.tradePointId);
    }

    public String getTradePointId() {
        return this.tradePointId;
    }

    public String effectiveTradePointId() {
        return this.tradePointId;
    }

    public boolean isTradePointBound() {
        return hasBoundTradePoint();
    }

    public void bindGeneratedTradePoint(String tradePointId) {
        String normalized = TradePointIds.normalize(tradePointId);
        if (normalized.isBlank() || normalized.equals(this.tradePointId)) {
            return;
        }
        this.tradePointId = normalized;
        this.stockedTradePointId = "";
        this.cachedTradePointDefinitionId = "";
        clearVisibleCommodities();
        setChanged();
    }

    public void setConfig(String shopDefinitionId, String tradePointId) {
        this.shopDefinitionId = normalize(shopDefinitionId, 256);
        this.tradePointId = TradePointIds.normalize(tradePointId);
        syncTradePointDefinitionCache();
        clearVisibleCommodities();
        markUpdated();
    }

    public String pointKey() {
        return this.worldPosition.getX() + "," + this.worldPosition.getY() + "," + this.worldPosition.getZ();
    }

    public List<Integer> currentVisibleCommodityIndices(ShopDefinition definition) {
        if (!hasBoundTradePoint()) {
            return List.of();
        }
        ensureVisibleCommodities(definition);
        return List.copyOf(this.visibleCommodityIndices);
    }

    public int remainingStock(int commodityIndex) {
        int listIndex = this.visibleCommodityIndices.indexOf(commodityIndex);
        if (listIndex < 0 || listIndex >= this.visibleCommodityStock.size()) {
            return 0;
        }
        return Math.max(0, this.visibleCommodityStock.get(listIndex));
    }

    public boolean consumeStock(int commodityIndex, int units) {
        if (units <= 0) {
            return true;
        }
        int listIndex = this.visibleCommodityIndices.indexOf(commodityIndex);
        if (listIndex < 0 || listIndex >= this.visibleCommodityStock.size()) {
            return false;
        }
        int stock = Math.max(0, this.visibleCommodityStock.get(listIndex));
        if (stock <= 0) {
            return true;
        }
        if (units > stock) {
            return false;
        }
        this.visibleCommodityStock.set(listIndex, stock - units);
        setChanged();
        return true;
    }

    public boolean hasPendingOutput() {
        return this.pendingOutput.stream().anyMatch(stack -> !stack.isEmpty());
    }

    public void setPendingOutput(List<ItemStack> stacks) {
        this.pendingOutput.clear();
        if (stacks != null) {
            stacks.stream()
                .filter(stack -> stack != null && !stack.isEmpty())
                .map(ItemStack::copy)
                .forEach(this.pendingOutput::add);
        }
        markUpdated();
    }

    public void markUpdated() {
        setChanged();
        if (this.level != null) {
            syncOutputState();
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("Lock", CARRY_ON_LOCK);
        tag.putString("ShopDefinitionId", this.shopDefinitionId);
        tag.putString("TradePointId", this.tradePointId);
        syncTradePointDefinitionCache();
        tag.putString("CachedTradePointDefinitionId", this.cachedTradePointDefinitionId);
        tag.putString("StockedDefinitionId", this.stockedDefinitionId);
        tag.putString("StockedTradePointId", this.stockedTradePointId);
        tag.putInt("StockedListRefreshTime", this.stockedListRefreshTime);
        tag.putInt("StockedRestockTime", this.stockedRestockTime);
        tag.putInt("StockedListCount", this.stockedListCount);
        tag.putInt("StockedCommoditySignature", this.stockedCommoditySignature);
        tag.putInt("StockedProsperityUnlockSignature", this.stockedProsperityUnlockSignature);
        tag.putLong("NextListRefreshGameTime", this.nextListRefreshGameTime);
        tag.putLong("NextRestockGameTime", this.nextRestockGameTime);
        tag.putIntArray("VisibleCommodityIndices", this.visibleCommodityIndices.stream().mapToInt(Integer::intValue).toArray());
        tag.putIntArray("VisibleCommodityStock", this.visibleCommodityStock.stream().mapToInt(Integer::intValue).toArray());
        ListTag outputTag = new ListTag();
        for (ItemStack stack : this.pendingOutput) {
            if (!stack.isEmpty()) {
                outputTag.add(stack.save(registries));
            }
        }
        tag.put("PendingOutput", outputTag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.shopDefinitionId = normalize(tag.getString("ShopDefinitionId"), 256);
        this.tradePointId = TradePointIds.normalize(tag.getString("TradePointId"));
        this.cachedTradePointDefinitionId = normalize(tag.getString("CachedTradePointDefinitionId"), 256);
        this.stockedDefinitionId = normalize(tag.getString("StockedDefinitionId"), 256);
        this.stockedTradePointId = TradePointIds.normalize(tag.getString("StockedTradePointId"));
        this.stockedListRefreshTime = tag.getInt("StockedListRefreshTime");
        this.stockedRestockTime = tag.getInt("StockedRestockTime");
        this.stockedListCount = tag.getInt("StockedListCount");
        this.stockedCommoditySignature = tag.getInt("StockedCommoditySignature");
        this.stockedProsperityUnlockSignature = tag.getInt("StockedProsperityUnlockSignature");
        this.nextListRefreshGameTime = tag.getLong("NextListRefreshGameTime");
        this.nextRestockGameTime = tag.getLong("NextRestockGameTime");
        this.visibleCommodityIndices.clear();
        for (int index : tag.getIntArray("VisibleCommodityIndices")) {
            if (index >= 0) {
                this.visibleCommodityIndices.add(index);
            }
        }
        this.visibleCommodityStock.clear();
        for (int stock : tag.getIntArray("VisibleCommodityStock")) {
            this.visibleCommodityStock.add(Math.max(0, stock));
        }
        this.pendingOutput.clear();
        ListTag outputTag = tag.getList("PendingOutput", Tag.TAG_COMPOUND);
        for (Tag element : outputTag) {
            if (element instanceof CompoundTag stackTag) {
                ItemStack.parse(registries, stackTag).ifPresent(this.pendingOutput::add);
            }
        }
        syncOutputState();
    }

    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        syncOutputState();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.cargoverse.shop_terminal");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new ShopTerminalMenu(containerId, inventory, this.worldPosition, this.shopDefinitionId, effectiveTradePointId(), java.util.List.of(), false, "S");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private static String normalize(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() > maxLength ? trimmed.substring(0, maxLength) : trimmed;
    }

    private void ensureVisibleCommodities(ShopDefinition definition) {
        if (!hasBoundTradePoint() || definition == null || definition.commodities().isEmpty()) {
            clearVisibleCommodities();
            return;
        }
        long now = this.level == null ? 0L : this.level.getGameTime();
        double prosperity = currentProsperity();
        String definitionId = definition.id().toString();
        if (definitionId.equals(this.stockedDefinitionId)
            && effectiveTradePointId().equals(this.stockedTradePointId)
            && resolvedListRefreshTime() == this.stockedListRefreshTime
            && resolvedBaseRestockTime() == this.stockedRestockTime
            && resolvedBaseListCount() == this.stockedListCount
            && commoditySignature(definition) == this.stockedCommoditySignature
            && prosperityUnlockSignature(definition, prosperity) == this.stockedProsperityUnlockSignature
            && !this.visibleCommodityIndices.isEmpty()
            && visibleIndicesStillValid(definition, prosperity)) {
            if (now >= this.nextListRefreshGameTime) {
                refreshVisibleCommodities(definition, now, prosperity);
            } else if (now >= this.nextRestockGameTime) {
                restockVisibleCommodities(definition, now);
            }
            return;
        }
        refreshVisibleCommodities(definition, now, prosperity);
    }

    private boolean visibleIndicesStillValid(ShopDefinition definition, double prosperity) {
        if (this.visibleCommodityIndices.size() != this.visibleCommodityStock.size()) {
            return false;
        }
        int size = definition.commodities().size();
        for (int index : this.visibleCommodityIndices) {
            if (index < 0 || index >= size) {
                return false;
            }
            if (!isProsperityUnlocked(definition.commodities().get(index), prosperity)) {
                return false;
            }
        }
        return true;
    }

    private void refreshVisibleCommodities(ShopDefinition definition, long now, double prosperity) {
        this.visibleCommodityIndices.clear();
        this.visibleCommodityStock.clear();
        List<Integer> candidates = new ArrayList<>();
        List<String> candidateCargoTypes = new ArrayList<>();
        for (int i = 0; i < definition.commodities().size(); i++) {
            if (isProsperityUnlocked(definition.commodities().get(i), prosperity)) {
                candidates.add(i);
                candidateCargoTypes.add(definition.commodities().get(i).cargoType());
            }
        }
        int count = Math.min(resolvedBaseListCount() + resolvedDisplayCountBonus(candidateCargoTypes), candidates.size());
        Random random = new Random(refreshSeed(definition, now));
        while (this.visibleCommodityIndices.size() < count && !candidates.isEmpty()) {
            int selectedCandidate = pickWeightedCandidate(definition, candidates, random);
            int commodityIndex = candidates.remove(selectedCandidate).intValue();
            this.visibleCommodityIndices.add(commodityIndex);
            this.visibleCommodityStock.add(resolvedStock(definition.commodities().get(commodityIndex)));
        }
        this.stockedDefinitionId = definition.id().toString();
        this.stockedTradePointId = effectiveTradePointId();
        this.stockedListRefreshTime = (int) Math.min(Integer.MAX_VALUE, resolvedListRefreshTime());
        this.stockedRestockTime = resolvedBaseRestockTime();
        this.stockedListCount = resolvedBaseListCount();
        this.stockedCommoditySignature = commoditySignature(definition);
        this.stockedProsperityUnlockSignature = prosperityUnlockSignature(definition, prosperity);
        this.nextListRefreshGameTime = now + resolvedListRefreshTime(definition);
        this.nextRestockGameTime = now + resolvedRestockTime(definition);
        setChanged();
    }

    private void restockVisibleCommodities(ShopDefinition definition, long now) {
        for (int i = 0; i < this.visibleCommodityIndices.size(); i++) {
            int commodityIndex = this.visibleCommodityIndices.get(i);
            if (commodityIndex < 0 || commodityIndex >= definition.commodities().size()) {
                refreshVisibleCommodities(definition, now, currentProsperity());
                return;
            }
            this.visibleCommodityStock.set(i, resolvedStock(definition.commodities().get(commodityIndex)));
        }
        this.stockedRestockTime = resolvedBaseRestockTime();
        this.nextRestockGameTime = now + resolvedRestockTime(definition);
        setChanged();
    }

    private int commoditySignature(ShopDefinition definition) {
        int hash = 1;
        for (ShopDefinition.Commodity commodity : definition.commodities()) {
            hash = 31 * hash + commodity.itemId().hashCode();
            hash = 31 * hash + commodity.cargoType().hashCode();
            hash = 31 * hash + commodity.displayName().hashCode();
            hash = 31 * hash + commodity.count();
            hash = 31 * hash + commodity.price();
            hash = 31 * hash + commodity.currencyId().hashCode();
            hash = 31 * hash + commodity.requiredLicense().hashCode();
            hash = 31 * hash + Double.hashCode(commodity.requiredProsperity());
            hash = 31 * hash + commodity.maxPurchase();
            hash = 31 * hash + commodity.weight();
        }
        return hash;
    }

    private int prosperityUnlockSignature(ShopDefinition definition, double prosperity) {
        int hash = 1;
        for (ShopDefinition.Commodity commodity : definition.commodities()) {
            hash = 31 * hash + (isProsperityUnlocked(commodity, prosperity) ? 1 : 0);
        }
        return hash;
    }

    private long refreshSeed(ShopDefinition definition, long now) {
        long refreshIndex = now / Math.max(1L, resolvedListRefreshTime());
        long seed = this.worldPosition.asLong();
        seed = seed * 31L + definition.id().hashCode();
        seed = seed * 31L + refreshIndex;
        return seed;
    }

    private int pickWeightedCandidate(ShopDefinition definition, List<Integer> candidates, Random random) {
        int totalWeight = 0;
        for (int index : candidates) {
            totalWeight += appearanceTickets(definition.commodities().get(index).weight());
        }
        int roll = random.nextInt(Math.max(1, totalWeight));
        for (int i = 0; i < candidates.size(); i++) {
            roll -= appearanceTickets(definition.commodities().get(candidates.get(i)).weight());
            if (roll < 0) {
                return i;
            }
        }
        return candidates.size() - 1;
    }

    private int appearanceTickets(int weight) {
        return Math.max(1, 1000 / Math.max(1, weight));
    }

    private void clearVisibleCommodities() {
        this.stockedDefinitionId = "";
        this.stockedTradePointId = "";
        this.stockedListRefreshTime = 0;
        this.stockedRestockTime = 0;
        this.stockedListCount = -1;
        this.stockedCommoditySignature = 0;
        this.stockedProsperityUnlockSignature = 0;
        this.nextListRefreshGameTime = 0L;
        this.nextRestockGameTime = 0L;
        this.visibleCommodityIndices.clear();
        this.visibleCommodityStock.clear();
    }

    public int resolvedPrice(int commodityIndex, ShopDefinition definition) {
        if (definition == null || commodityIndex < 0 || commodityIndex >= definition.commodities().size()) {
            return 0;
        }
        ShopDefinition.Commodity commodity = definition.commodities().get(commodityIndex);
        if (!(this.level instanceof ServerLevel serverLevel)) {
            return commodity.price();
        }
        syncTradePointDefinitionCache(serverLevel);
        return Math.max(0, (int) Math.round(commodity.price() * TradePointEconomyHelper.shopPriceModifier(serverLevel, effectiveTradePointId(), commodity.cargoType())));
    }

    private int resolvedStock(ShopDefinition.Commodity commodity) {
        int baseStock = Math.max(0, commodity.maxPurchase());
        if (baseStock <= 0 || !(this.level instanceof ServerLevel serverLevel)) {
            return baseStock;
        }
        syncTradePointDefinitionCache(serverLevel);
        return Math.max(1, (int) Math.round(baseStock * TradePointEconomyHelper.shopStockModifier(serverLevel, effectiveTradePointId(), commodity.cargoType())));
    }

    private int resolvedListRefreshTime(ShopDefinition definition) {
        return (int) Math.min(Integer.MAX_VALUE, resolvedListRefreshTime());
    }

    private int resolvedRestockTime(ShopDefinition definition) {
        if (!(this.level instanceof ServerLevel serverLevel)) {
            return resolvedBaseRestockTime();
        }
        syncTradePointDefinitionCache(serverLevel);
        return Math.max(1, resolvedBaseRestockTime());
    }

    private int resolvedDisplayCountBonus(List<String> cargoTypes) {
        if (!(this.level instanceof ServerLevel serverLevel)) {
            return 0;
        }
        syncTradePointDefinitionCache(serverLevel);
        return TradePointEconomyHelper.displayCountBonus(serverLevel, effectiveTradePointId(), cargoTypes);
    }

    public boolean isProsperityUnlocked(ShopDefinition.Commodity commodity) {
        return isProsperityUnlocked(commodity, currentProsperity());
    }

    private boolean isProsperityUnlocked(ShopDefinition.Commodity commodity, double prosperity) {
        return commodity != null && prosperity >= commodity.requiredProsperity();
    }

    private double currentProsperity() {
        if (!(this.level instanceof ServerLevel serverLevel)) {
            return 0.0D;
        }
        if (!hasBoundTradePoint()) {
            return 0.0D;
        }
        syncTradePointDefinitionCache(serverLevel);
        return TradePointEconomyHelper.currentProsperity(serverLevel, effectiveTradePointId());
    }

    private boolean hasBoundTradePoint() {
        if (this.tradePointId.isBlank() || !(this.level instanceof ServerLevel serverLevel)) {
            return false;
        }
        return TradePointEconomyHelper.isTradePointActive(serverLevel, effectiveTradePointId());
    }

    private long resolvedListRefreshTime() {
        if (!(this.level instanceof ServerLevel serverLevel) || !hasBoundTradePoint()) {
            return TradePointDefinition.DEFAULT_TICKS_PER_DAY;
        }
        syncTradePointDefinitionCache(serverLevel);
        return Math.max(1L, TradePointEconomyHelper.listRefreshTime(serverLevel, effectiveTradePointId()));
    }

    private int resolvedBaseRestockTime() {
        if (!(this.level instanceof ServerLevel serverLevel) || !hasBoundTradePoint()) {
            return (int) TradePointDefinition.DEFAULT_TICKS_PER_DAY;
        }
        syncTradePointDefinitionCache(serverLevel);
        return (int) Math.min(Integer.MAX_VALUE, Math.max(1L, TradePointEconomyHelper.listRefreshTime(serverLevel, effectiveTradePointId())));
    }

    private int resolvedBaseListCount() {
        if (!(this.level instanceof ServerLevel serverLevel) || !hasBoundTradePoint()) {
            return 0;
        }
        syncTradePointDefinitionCache(serverLevel);
        return Math.max(0, TradePointEconomyHelper.initialListCount(serverLevel, effectiveTradePointId()));
    }

    private void syncTradePointDefinitionCache() {
        if (this.level instanceof ServerLevel serverLevel) {
            syncTradePointDefinitionCache(serverLevel);
        }
    }

    private void syncTradePointDefinitionCache(ServerLevel serverLevel) {
        if (this.tradePointId.isBlank()) {
            return;
        }
        String resolved = TradePointEconomyHelper.registeredDefinitionId(serverLevel, effectiveTradePointId());
        if (!resolved.equals(this.cachedTradePointDefinitionId)) {
            this.cachedTradePointDefinitionId = resolved;
            setChanged();
        }
    }

    private void syncOutputState() {
        if (this.level == null || this.level.isClientSide) {
            return;
        }
        BlockState state = this.level.getBlockState(this.worldPosition);
        if (!state.hasProperty(ShopTerminalBlock.HAS_OUTPUT)) {
            return;
        }
        boolean hasOutput = hasPendingOutput();
        if (state.getValue(ShopTerminalBlock.HAS_OUTPUT) != hasOutput) {
            this.level.setBlock(this.worldPosition, state.setValue(ShopTerminalBlock.HAS_OUTPUT, hasOutput), Block.UPDATE_CLIENTS);
        }
        BlockPos extensionPos = this.worldPosition.relative(state.getValue(ShopTerminalBlock.FACING).getClockWise());
        BlockState extensionState = this.level.getBlockState(extensionPos);
        if (extensionState.hasProperty(ShopTerminalBlock.EXTENSION)
            && extensionState.getValue(ShopTerminalBlock.EXTENSION)
            && extensionState.hasProperty(ShopTerminalBlock.HAS_OUTPUT)
            && extensionState.getValue(ShopTerminalBlock.HAS_OUTPUT) != hasOutput) {
            this.level.setBlock(extensionPos, extensionState.setValue(ShopTerminalBlock.HAS_OUTPUT, hasOutput), Block.UPDATE_CLIENTS);
        }
    }
}
