package cn.or15.vstrade.blockentity;

import cn.or15.vstrade.block.ShopTerminalBlock;
import cn.or15.vstrade.admin.CaroverseAdminModeSavedData;
import cn.or15.vstrade.menu.ShopTerminalMenu;
import cn.or15.vstrade.registry.ModBlockEntities;
import cn.or15.vstrade.shop.ShopDefinition;
import cn.or15.vstrade.shop.ShopDefinitionReloadListener;
import cn.or15.vstrade.shop.ShopPurchaseSavedData;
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

public class ShopTerminalBlockEntity extends BlockEntity implements MenuProvider {
    private static final String CARRY_ON_LOCK = "cargoverse:terminal";
    private String shopDefinitionId = "";
    private final List<ItemStack> pendingOutput = new ArrayList<>();

    public ShopTerminalBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.SHOP_TERMINAL.get(), pos, blockState);
    }

    public void open(ServerPlayer player) {
        ShopDefinition definition = ShopDefinitionReloadListener.INSTANCE.get(this.shopDefinitionId);
        boolean adminMode = CaroverseAdminModeSavedData.get(player.serverLevel()).isEnabled(player.getUUID());
        int licenseExperience = CargoShippingLicenseSavedData.get(player.serverLevel()).getExperience(player.getUUID());
        String licenseLevel = CargoShippingLicense.progress(licenseExperience).currentLevel();
        ShopPurchaseSavedData purchases = ShopPurchaseSavedData.get(player.serverLevel());
        player.openMenu(this, buf -> ShopTerminalMenu.writeSnapshot(
            buf,
            this.worldPosition,
            this.shopDefinitionId,
            definition,
            adminMode,
            licenseLevel,
            index -> definition == null ? 0 : purchases.getPurchased(player.getUUID(), definition.id(), index)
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
        markUpdated();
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
