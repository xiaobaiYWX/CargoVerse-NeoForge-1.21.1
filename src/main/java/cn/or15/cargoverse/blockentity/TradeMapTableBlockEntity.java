package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.trademap.TradeMapWorldPosition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** One map item and its quarter-turn rotation. Map pixels remain in vanilla SavedData. */
public final class TradeMapTableBlockEntity extends BlockEntity {
    public static final int VIEW_DISTANCE = 24;
    private ItemStack map = ItemStack.EMPTY;
    private int rotation;

    public TradeMapTableBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TRADE_MAP_TABLE.get(), pos, state);
    }

    /** Read-only to callers: inventory mutations must go through place/remove. */
    public ItemStack map() { return map; }
    public int rotation() { return rotation; }

    public static boolean isDisplayMap(ItemStack stack) {
        return !stack.isEmpty() && stack.is(Items.FILLED_MAP) && stack.has(DataComponents.MAP_ID);
    }

    public boolean placeMap(ItemStack stack, Player player) {
        if (!map.isEmpty() || !isDisplayMap(stack)) return false;
        map = stack.copyWithCount(1);
        stack.consume(1, player);
        rotation = 0;
        changed();
        return true;
    }

    public ItemStack removeMap() {
        ItemStack removed = map;
        if (removed.isEmpty()) return ItemStack.EMPTY;
        map = ItemStack.EMPTY;
        rotation = 0;
        changed();
        return removed;
    }

    public void rotateMap() {
        if (map.isEmpty()) return;
        rotation = (rotation + 1) % 4;
        changed();
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, TradeMapTableBlockEntity table) {
        if (!(level instanceof ServerLevel server) || table.map.isEmpty()
                || Math.floorMod(level.getGameTime() + pos.asLong(), 10) != 0) return;
        var data = MapItem.getSavedData(table.map, server);
        var id = table.map.get(DataComponents.MAP_ID);
        if (data == null || id == null) return;
        // Vanilla dirty-rectangle/decorations packets; never explores terrain or ticks the map item.
        Vec3 center = TradeMapWorldPosition.project(level, Vec3.atCenterOf(pos));
        for (var player : server.players()) {
            if (player.distanceToSqr(center) > VIEW_DISTANCE * VIEW_DISTANCE) continue;
            data.getHoldingPlayer(player);
            var packet = data.getUpdatePacket(id, player);
            if (packet != null) player.connection.send(packet);
        }
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!map.isEmpty()) tag.put("Map", map.save(registries));
        tag.putInt("MapRotation", rotation);
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ItemStack loaded = ItemStack.parseOptional(registries, tag.getCompound("Map"));
        map = isDisplayMap(loaded) ? loaded.copyWithCount(1) : ItemStack.EMPTY;
        rotation = map.isEmpty() ? 0 : Math.floorMod(tag.getInt("MapRotation"), 4);
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
