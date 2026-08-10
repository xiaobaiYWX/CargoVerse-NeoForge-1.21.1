package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.ShopTerminalBlock;
import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.menu.ShopTerminalMenu;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.shop.ShopDefinition;
import cn.or15.cargoverse.shop.ShopDefinitionReloadListener;
import cn.or15.cargoverse.trade.CargoShippingLicense;
import cn.or15.cargoverse.trade.CargoShippingLicenseSavedData;
import cn.or15.cargoverse.trade.TradePointDefinitionReloadListener;
import cn.or15.cargoverse.trade.TradePointEconomyHelper;
import cn.or15.cargoverse.trade.TradePointInventoryService;
import cn.or15.cargoverse.trade.TradePointPricingService;
import cn.or15.cargoverse.trade.TradePointProgressionService;
import cn.or15.cargoverse.trade.TradePointIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.StringTag;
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
    private int appliedListCapacity = -1;
    private final List<String> visibleCommodityIds = new ArrayList<>();
    private final List<ItemStack> pendingOutput = new ArrayList<>();

    public ShopTerminalBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.SHOP_TERMINAL.get(), pos, blockState);
    }

    public void open(ServerPlayer player) {
        ShopDefinition definition = ShopDefinitionReloadListener.INSTANCE.get(this.shopDefinitionId);
        syncTradePointDefinitionCache(player.serverLevel());
        ensureVisibleCommodities(definition);
        boolean adminMode = CargoVerseAdminModeSavedData.get(player.serverLevel()).isEnabled(player.getUUID());
        int licenseExperience = CargoShippingLicenseSavedData.get(player.serverLevel()).getExperience(player.getUUID());
        String licenseLevel = CargoShippingLicense.progress(licenseExperience).currentLevel();
        player.openMenu(this, buf -> ShopTerminalMenu.writeSnapshot(
            buf,
            this.worldPosition,
            this.shopDefinitionId,
            effectiveTradePointId(),
            definition,
            currentVisibleCommodityIds(definition),
            adminMode,
            licenseLevel,
            index -> definition == null ? 0 : availablePurchases(index, definition),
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
        this.shopDefinitionId = normalize(shopDefinitionId, 256);
        clearVisibleCommodities();
        markUpdated();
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

    public void bindGeneratedTradePoint(String tradePointId, String tradePointDefinitionId) {
        String normalized = TradePointIds.normalize(tradePointId);
        if (normalized.isBlank() || (normalized.equals(this.tradePointId) && !this.shopDefinitionId.isBlank())) {
            return;
        }
        this.tradePointId = normalized;
        this.cachedTradePointDefinitionId = normalize(tradePointDefinitionId, 256);
        selectShopDefinition(this.cachedTradePointDefinitionId);
        clearVisibleCommodities();
        setChanged();
    }

    public void setConfig(String tradePointId) {
        this.tradePointId = TradePointIds.normalize(tradePointId);
        syncTradePointDefinitionCache();
        selectShopDefinition(this.cachedTradePointDefinitionId);
        clearVisibleCommodities();
        markUpdated();
    }

    public String pointKey() {
        return this.worldPosition.getX() + "," + this.worldPosition.getY() + "," + this.worldPosition.getZ();
    }

    public int availablePurchases(int commodityIndex, ShopDefinition definition) {
        if (definition == null
            || commodityIndex < 0
            || commodityIndex >= definition.commodities().size()
            || !this.visibleCommodityIds.contains(definition.commodities().get(commodityIndex).id())
            || !(this.level instanceof ServerLevel serverLevel)
            || !hasBoundTradePoint()) {
            return 0;
        }
        ShopDefinition.Commodity commodity = definition.commodities().get(commodityIndex);
        int cargoUnits = Math.max(1, commodity.cargoUnits());
        double availableUnits = TradePointInventoryService.outputUnits(serverLevel, effectiveTradePointId(), commodity.cargoType());
        return (int) Math.min(Integer.MAX_VALUE, Math.floor(Math.max(0.0D, availableUnits) / cargoUnits));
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
        tag.putInt("AppliedListCapacity", this.appliedListCapacity);
        ListTag visibleIds = new ListTag();
        this.visibleCommodityIds.forEach(id -> visibleIds.add(StringTag.valueOf(id)));
        tag.put("VisibleCommodityIds", visibleIds);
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
        this.appliedListCapacity = tag.contains("AppliedListCapacity", Tag.TAG_INT)
            ? Math.max(-1, tag.getInt("AppliedListCapacity"))
            : -1;
        this.visibleCommodityIds.clear();
        ListTag visibleIds = tag.getList("VisibleCommodityIds", Tag.TAG_STRING);
        for (Tag element : visibleIds) {
            String id = element.getAsString();
            if (!id.isBlank() && !this.visibleCommodityIds.contains(id)) this.visibleCommodityIds.add(id);
        }
        if (this.visibleCommodityIds.isEmpty() && tag.contains("VisibleCommodityIndices", Tag.TAG_INT_ARRAY)) {
            ShopDefinition legacyDefinition = ShopDefinitionReloadListener.INSTANCE.get(this.shopDefinitionId);
            if (legacyDefinition != null) {
                for (int index : tag.getIntArray("VisibleCommodityIndices")) {
                    if (index >= 0 && index < legacyDefinition.commodities().size()) {
                        String id = legacyDefinition.commodities().get(index).id();
                        if (!this.visibleCommodityIds.contains(id)) this.visibleCommodityIds.add(id);
                    }
                }
                setChanged();
            }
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
            return;
        }
        double prosperity = currentProsperity();
        int size = definition.commodities().size();
        java.util.Set<String> validIds = definition.commodities().stream().map(ShopDefinition.Commodity::id).collect(java.util.stream.Collectors.toSet());
        boolean changed = this.visibleCommodityIds.removeIf(id -> !validIds.contains(id));
        int currentCapacity = resolvedBaseListCount();
        if (this.appliedListCapacity >= 0 && currentCapacity <= this.appliedListCapacity) {
            if (changed) {
                setChanged();
            }
            return;
        }
        List<Integer> candidates = new ArrayList<>();
        for (int i = 0; i < definition.commodities().size(); i++) {
            if (isProsperityUnlocked(definition.commodities().get(i), prosperity)
                && !this.visibleCommodityIds.contains(definition.commodities().get(i).id())) {
                candidates.add(i);
            }
        }
        int count = Math.min(currentCapacity, this.visibleCommodityIds.size() + candidates.size());
        Random random = new Random(growthSeed(definition, this.visibleCommodityIds.size()));
        while (this.visibleCommodityIds.size() < count && !candidates.isEmpty()) {
            int selectedCandidate = pickWeightedCandidate(definition, candidates, random);
            int commodityIndex = candidates.remove(selectedCandidate).intValue();
            this.visibleCommodityIds.add(definition.commodities().get(commodityIndex).id());
            changed = true;
        }
        this.appliedListCapacity = currentCapacity;
        changed = true;
        if (changed) {
            setChanged();
        }
    }

    private long growthSeed(ShopDefinition definition, int existingCount) {
        long seed = this.worldPosition.asLong();
        seed = seed * 31L + this.tradePointId.hashCode();
        seed = seed * 31L + definition.id().hashCode();
        seed = seed * 31L + existingCount;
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
        this.visibleCommodityIds.clear();
        this.appliedListCapacity = -1;
    }

    public List<String> currentVisibleCommodityIds(ShopDefinition definition) {
        ensureVisibleCommodities(definition);
        return List.copyOf(this.visibleCommodityIds);
    }

    private static int commodityIndex(ShopDefinition definition, String id) {
        if (definition == null || id == null) return -1;
        for (int i = 0; i < definition.commodities().size(); i++) {
            if (id.equals(definition.commodities().get(i).id())) return i;
        }
        return -1;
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
        return Math.max(0, (int) Math.round(commodity.price() * TradePointPricingService.shopPriceModifier(serverLevel, effectiveTradePointId(), commodity.cargoType())));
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
        return TradePointProgressionService.currentProsperity(serverLevel, effectiveTradePointId());
    }

    private boolean hasBoundTradePoint() {
        if (this.tradePointId.isBlank() || !(this.level instanceof ServerLevel serverLevel)) {
            return false;
        }
        return TradePointEconomyHelper.isTradePointActive(serverLevel, effectiveTradePointId());
    }

    private int resolvedBaseListCount() {
        if (!(this.level instanceof ServerLevel serverLevel) || !hasBoundTradePoint()) {
            return 0;
        }
        syncTradePointDefinitionCache(serverLevel);
        return Math.max(0, TradePointProgressionService.initialListCount(serverLevel, effectiveTradePointId()));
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

    private void selectShopDefinition(String tradePointDefinitionId) {
        if (tradePointDefinitionId == null || tradePointDefinitionId.isBlank()) {
            this.shopDefinitionId = "";
            return;
        }
        long seed = this.worldPosition.asLong();
        seed = seed * 31L + this.tradePointId.hashCode();
        seed = seed * 31L + tradePointDefinitionId.hashCode();
        this.shopDefinitionId = normalize(
            TradePointDefinitionReloadListener.INSTANCE.get(tradePointDefinitionId).selectShopDefinition(seed),
            256
        );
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
