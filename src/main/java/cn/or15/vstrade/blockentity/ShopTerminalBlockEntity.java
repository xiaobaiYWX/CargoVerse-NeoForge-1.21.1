package cn.or15.vstrade.blockentity;

import cn.or15.vstrade.block.ShopTerminalBlock;
import cn.or15.vstrade.admin.CaroverseAdminModeSavedData;
import cn.or15.vstrade.menu.ShopTerminalMenu;
import cn.or15.vstrade.registry.ModBlockEntities;
import cn.or15.vstrade.shop.ShopDefinition;
import cn.or15.vstrade.shop.ShopDefinitionReloadListener;
import cn.or15.vstrade.trade.CargoShippingLicense;
import cn.or15.vstrade.trade.CargoShippingLicenseSavedData;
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
    private String stockedDefinitionId = "";
    private int stockedRefreshTime = 0;
    private int stockedListCount = -1;
    private int stockedCommoditySignature = 0;
    private long nextRefreshGameTime = 0L;
    private final List<Integer> visibleCommodityIndices = new ArrayList<>();
    private final List<Integer> visibleCommodityStock = new ArrayList<>();
    private final List<ItemStack> pendingOutput = new ArrayList<>();

    public ShopTerminalBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.SHOP_TERMINAL.get(), pos, blockState);
    }

    public void open(ServerPlayer player) {
        ShopDefinition definition = ShopDefinitionReloadListener.INSTANCE.get(this.shopDefinitionId);
        ensureVisibleCommodities(definition);
        boolean adminMode = CaroverseAdminModeSavedData.get(player.serverLevel()).isEnabled(player.getUUID());
        int licenseExperience = CargoShippingLicenseSavedData.get(player.serverLevel()).getExperience(player.getUUID());
        String licenseLevel = CargoShippingLicense.progress(licenseExperience).currentLevel();
        player.openMenu(this, buf -> ShopTerminalMenu.writeSnapshot(
            buf,
            this.worldPosition,
            this.shopDefinitionId,
            definition,
            this.visibleCommodityIndices,
            adminMode,
            licenseLevel,
            index -> definition == null ? 0 : remainingStock(index)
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

    public List<Integer> currentVisibleCommodityIndices(ShopDefinition definition) {
        if (definition == null || definition.commodities().isEmpty()) {
            clearVisibleCommodities();
        } else if (!definition.id().toString().equals(this.stockedDefinitionId)
            || definition.refreshTime() != this.stockedRefreshTime
            || definition.listCount() != this.stockedListCount
            || commoditySignature(definition) != this.stockedCommoditySignature
            || this.visibleCommodityIndices.isEmpty()
            || !visibleIndicesStillValid(definition)) {
            ensureVisibleCommodities(definition);
        }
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
        tag.putString("StockedDefinitionId", this.stockedDefinitionId);
        tag.putInt("StockedRefreshTime", this.stockedRefreshTime);
        tag.putInt("StockedListCount", this.stockedListCount);
        tag.putInt("StockedCommoditySignature", this.stockedCommoditySignature);
        tag.putLong("NextRefreshGameTime", this.nextRefreshGameTime);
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
        this.stockedDefinitionId = normalize(tag.getString("StockedDefinitionId"), 256);
        this.stockedRefreshTime = tag.getInt("StockedRefreshTime");
        this.stockedListCount = tag.getInt("StockedListCount");
        this.stockedCommoditySignature = tag.getInt("StockedCommoditySignature");
        this.nextRefreshGameTime = tag.getLong("NextRefreshGameTime");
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
        return new ShopTerminalMenu(containerId, inventory, this.worldPosition, this.shopDefinitionId, java.util.List.of());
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
        if (definition == null || definition.commodities().isEmpty()) {
            clearVisibleCommodities();
            return;
        }
        long now = this.level == null ? 0L : this.level.getGameTime();
        String definitionId = definition.id().toString();
        if (definitionId.equals(this.stockedDefinitionId)
            && definition.refreshTime() == this.stockedRefreshTime
            && definition.listCount() == this.stockedListCount
            && commoditySignature(definition) == this.stockedCommoditySignature
            && !this.visibleCommodityIndices.isEmpty()
            && now < this.nextRefreshGameTime
            && visibleIndicesStillValid(definition)) {
            return;
        }
        refreshVisibleCommodities(definition, now);
    }

    private boolean visibleIndicesStillValid(ShopDefinition definition) {
        if (this.visibleCommodityIndices.size() != this.visibleCommodityStock.size()) {
            return false;
        }
        int size = definition.commodities().size();
        for (int index : this.visibleCommodityIndices) {
            if (index < 0 || index >= size) {
                return false;
            }
        }
        return true;
    }

    private void refreshVisibleCommodities(ShopDefinition definition, long now) {
        this.visibleCommodityIndices.clear();
        this.visibleCommodityStock.clear();
        int count = Math.min(Math.max(0, definition.listCount()), definition.commodities().size());
        List<Integer> candidates = new ArrayList<>();
        for (int i = 0; i < definition.commodities().size(); i++) {
            candidates.add(i);
        }
        Random random = new Random(refreshSeed(definition, now));
        while (this.visibleCommodityIndices.size() < count && !candidates.isEmpty()) {
            int selectedCandidate = pickWeightedCandidate(definition, candidates, random);
            int commodityIndex = candidates.remove(selectedCandidate).intValue();
            this.visibleCommodityIndices.add(commodityIndex);
            this.visibleCommodityStock.add(Math.max(0, definition.commodities().get(commodityIndex).maxPurchase()));
        }
        this.stockedDefinitionId = definition.id().toString();
        this.stockedRefreshTime = definition.refreshTime();
        this.stockedListCount = definition.listCount();
        this.stockedCommoditySignature = commoditySignature(definition);
        this.nextRefreshGameTime = now + Math.max(1, definition.refreshTime());
        setChanged();
    }

    private int commoditySignature(ShopDefinition definition) {
        int hash = 1;
        for (ShopDefinition.Commodity commodity : definition.commodities()) {
            hash = 31 * hash + commodity.itemId().hashCode();
            hash = 31 * hash + commodity.displayName().hashCode();
            hash = 31 * hash + commodity.count();
            hash = 31 * hash + commodity.price();
            hash = 31 * hash + commodity.currencyId().hashCode();
            hash = 31 * hash + commodity.requiredLicense().hashCode();
            hash = 31 * hash + commodity.maxPurchase();
            hash = 31 * hash + commodity.weight();
        }
        return hash;
    }

    private long refreshSeed(ShopDefinition definition, long now) {
        long refreshIndex = now / Math.max(1, definition.refreshTime());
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
        this.stockedRefreshTime = 0;
        this.stockedListCount = -1;
        this.stockedCommoditySignature = 0;
        this.nextRefreshGameTime = 0L;
        this.visibleCommodityIndices.clear();
        this.visibleCommodityStock.clear();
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
