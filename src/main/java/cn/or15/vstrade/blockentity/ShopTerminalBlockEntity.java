package cn.or15.vstrade.blockentity;

import cn.or15.vstrade.admin.CaroverseAdminModeSavedData;
import cn.or15.vstrade.menu.ShopTerminalMenu;
import cn.or15.vstrade.registry.ModBlockEntities;
import cn.or15.vstrade.shop.ShopDefinition;
import cn.or15.vstrade.shop.ShopDefinitionReloadListener;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class ShopTerminalBlockEntity extends BlockEntity implements MenuProvider {
    private static final String CARRY_ON_LOCK = "cargoverse:terminal";
    private String shopDefinitionId = "";

    public ShopTerminalBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.SHOP_TERMINAL.get(), pos, blockState);
    }

    public void open(ServerPlayer player) {
        ShopDefinition definition = ShopDefinitionReloadListener.INSTANCE.get(this.shopDefinitionId);
        boolean adminMode = CaroverseAdminModeSavedData.get(player.serverLevel()).isEnabled(player.getUUID());
        player.openMenu(this, buf -> ShopTerminalMenu.writeSnapshot(buf, this.worldPosition, this.shopDefinitionId, definition, adminMode));
    }

    public void useOutputSide(ServerPlayer player) {
    }

    public String getShopDefinitionId() {
        return this.shopDefinitionId;
    }

    public void setShopDefinitionId(String shopDefinitionId) {
        this.shopDefinitionId = normalize(shopDefinitionId, 256);
        markUpdated();
    }

    public void markUpdated() {
        setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("Lock", CARRY_ON_LOCK);
        tag.putString("ShopDefinitionId", this.shopDefinitionId);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.shopDefinitionId = normalize(tag.getString("ShopDefinitionId"), 256);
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
}
