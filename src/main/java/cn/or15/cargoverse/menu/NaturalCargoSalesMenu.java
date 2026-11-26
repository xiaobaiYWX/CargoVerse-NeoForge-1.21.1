package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.blockentity.ContainerLoaderBlockEntity;
import cn.or15.cargoverse.network.NaturalCargoSalesSnapshotPacket;
import cn.or15.cargoverse.registry.ModMenus;
import cn.or15.cargoverse.trade.TradePointDayProcessor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

/** Selection only. Fixed identity ordering prevents a stale card click selecting another product. */
public final class NaturalCargoSalesMenu extends AbstractContainerMenu {
    private final BlockPos pos;
    private final Player viewer;
    private final ContainerLoaderBlockEntity terminal;
    private final String point;
    private final List<String> keys;
    private List<NaturalCargoSalesRow> rows=List.of(),lastRows;
    private List<NaturalCargoSalesRow> catalogueRows = List.of();
    private String selected="",lastSelected="";
    private long refreshed=Long.MIN_VALUE;
    public NaturalCargoSalesMenu(int id,Inventory inventory,FriendlyByteBuf data) {
        super(ModMenus.NATURAL_CARGO_SALES.get(),id);
        pos=data.readBlockPos();viewer=inventory.player;terminal=null;point="";keys=List.of();
    }
    public NaturalCargoSalesMenu(int id,Inventory inventory,ContainerLoaderBlockEntity terminal) {
        super(ModMenus.NATURAL_CARGO_SALES.get(),id);
        this.terminal=terminal;pos=terminal.getBlockPos();viewer=inventory.player;point=terminal.tradePointId();
        keys=TradePointDayProcessor.recoveredState(((ServerPlayer)viewer).serverLevel(),point)
            .resourceCatalog().saleGoods().stream().sorted().limit(NaturalCargoSalesSnapshotPacket.MAX_ROWS).toList();
    }
    public List<NaturalCargoSalesRow> rows() {return rows;}
    public List<NaturalCargoSalesRow> catalogueRows() { return catalogueRows; }
    public String selected() {return selected;}

    public int selectionButton(NaturalCargoSalesRow row) {
        // The server interprets buttons using the original snapshot order.
        return rows.indexOf(row) + 1;
    }

    public void acceptSnapshot(List<NaturalCargoSalesRow> rows,String selected) {
        if(!viewer.level().isClientSide)return;
        this.rows = List.copyOf(rows);
        this.catalogueRows = this.rows.stream()
            .sorted(Comparator.comparingInt(NaturalCargoSalesRow::unlockProsperityLevel))
            .toList();
        this.selected = selected;
    }
    @Override public boolean stillValid(Player player) {
        if(player!=viewer || player.isSpectator() || player.distanceToSqr(pos.getCenter())>64 || !player.level().isLoaded(pos))return false;
        if(player.level().isClientSide)return true;
        return player.level().getBlockEntity(pos)==terminal && terminal.isWorldUiStructureValid()
            && point.equals(terminal.tradePointId())
            && cn.or15.cargoverse.trade.TradePointRegistrationService.isActive(((ServerPlayer)player).serverLevel(),point);
    }
    @Override public void broadcastChanges() {
        super.broadcastChanges();
        if(!(viewer instanceof ServerPlayer player) || !stillValid(player))return;
        long tick=player.level().getGameTime();
        if(lastRows!=null && tick-refreshed<10)return;
        refreshed=tick;
        rows=NaturalCargoSalesRow.projectAll(player.serverLevel(),terminal,keys,player.getUUID());
        selected=terminal.selectedCargoKey(player.serverLevel());
        if(rows.equals(lastRows)&&selected.equals(lastSelected))return;
        lastRows=rows;lastSelected=selected;
        PacketDistributor.sendToPlayer(player,new NaturalCargoSalesSnapshotPacket(containerId,rows,selected));
    }
    @Override public boolean clickMenuButton(Player player,int button) {
        if(player.level().isClientSide || !stillValid(player) || button<1 || button>keys.size())return false;
        if(!terminal.selectCargo(keys.get(button-1)))return false;
        lastRows=null;broadcastChanges();return true;
    }
    @Override public ItemStack quickMoveStack(Player player,int slot) {return ItemStack.EMPTY;}
}
