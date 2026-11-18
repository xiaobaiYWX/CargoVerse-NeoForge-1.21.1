package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.blockentity.*;
import cn.or15.cargoverse.playertrade.*;
import cn.or15.cargoverse.registry.ModMenus;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;

/** Live-authorized local quotation editor and explicit nearby station selector; no item slots. */
public final class PlayerTradeInventoryMenu extends AbstractContainerMenu implements PlayerTerminalBindingMenu {
    private final BlockPos pos;
    private final BlockEntity device;
    private final Player viewer;
    private List<PlayerWarehouseRow> rows=List.of(),lastRows;
    private PlayerWarehouseType warehouseType=PlayerWarehouseType.SOLID;
    private int connections;
    private boolean received;
    private List<Station> stations=List.of(),lastStations;
    private UUID bound,lastBound;
    public PlayerTradeInventoryMenu(int id,Inventory inventory,FriendlyByteBuf buffer){this(id,inventory,buffer.readBlockPos());}
    private PlayerTradeInventoryMenu(int id,Inventory inventory,BlockPos pos){this(id,inventory,inventory.player.level().getBlockEntity(pos),pos);}
    public PlayerTradeInventoryMenu(int id,Inventory inventory,BlockEntity device){this(id,inventory,device,device.getBlockPos());}
    private PlayerTradeInventoryMenu(int id,Inventory inventory,BlockEntity device,BlockPos pos){
        super(ModMenus.PLAYER_TRADE_INVENTORY.get(),id);this.viewer=inventory.player;this.device=device;this.pos=pos.immutable();
        if(device instanceof PlayerTradePointAuxiliaryBlockEntity aux)warehouseType=aux.warehouseType();
    }
    public static boolean open(ServerPlayer player,BlockEntity device){
        if(player==null||device==null||player.isSpectator()||!player.isAlive()||player.level()!=device.getLevel()||!PlayerTradeStationBinding.canManage(player,device)
            ||player.distanceToSqr(device.getBlockPos().getCenter())>64||!PlayerTradeFacilityAccess.requireStatic(player,device.getBlockPos()))return false;
        var menu=new net.minecraft.world.SimpleMenuProvider((id,inv,p)->new PlayerTradeInventoryMenu(id,inv,device),Component.translatable("screen.cargoverse.player_trade_inventory.title"));
        player.openMenu(menu,device.getBlockPos());
        if(player.containerMenu instanceof PlayerTradeInventoryMenu opened)opened.broadcastChanges();return true;
    }
    public BlockPos blockPos(){return pos;}
    public BlockEntity device(){return device;}
    public PlayerCargoTerminalBlockEntity cargoTerminal(){return device instanceof PlayerCargoTerminalBlockEntity t?t:null;}
    public PlayerTradePointAuxiliaryBlockEntity terminal(){return device instanceof PlayerTradePointAuxiliaryBlockEntity t?t:null;}
    public PlayerTradeInventory inventory(){return device instanceof PlayerCargoTerminalBlockEntity t?t.inventory():device instanceof PlayerTradePointAuxiliaryBlockEntity t?t.inventory():null;}
    public PlayerTradePointBlockEntity core(){return device instanceof PlayerTradePointBoundComponent c&&viewer.level() instanceof net.minecraft.server.level.ServerLevel level?PlayerTradePointSavedData.get(level).resolve(level,c.tradePointId()):null;}
    public boolean saleMode(){return cargoTerminal()!=null&&cargoTerminal().terminalType()==PlayerCargoTerminalType.LOADER;}
    public boolean canEditOffers(){return cargoTerminal()!=null;}
    public List<PlayerWarehouseRow> rows(){return rows;}
    public boolean vaultAvailable(){return warehouseType.connected(connections);}
    public PlayerWarehouseType warehouseType(){return warehouseType;}
    public boolean snapshotReceived(){return received;}
    public boolean warehouseConnected(PlayerWarehouseType type){return type.connected(connections);}
    public boolean editingSolidWarehouse(){return inventory()!=null&&warehouseType==PlayerWarehouseType.SOLID;}
    public boolean editingImplementedWarehouse(){return inventory()!=null;}
    public List<Station> stations(){return stations;}
    public UUID boundStation(){return bound;}
    public void acceptStations(List<Station> stations,UUID bound){if(viewer.level().isClientSide){this.stations=List.copyOf(stations);this.bound=bound;}}
    public void bind(ServerPlayer player,UUID id){
        if(player!=viewer||!stillValid(player))return;
        if(!PlayerTradeStationBinding.bind(player,device,id)) {
            var target=PlayerTradePointSavedData.get(player.serverLevel()).resolve(player.serverLevel(),id);
            String reason=target==null?"unavailable":!target.canManage(player)?"no_permission"
                :!PlayerTradeStationBinding.inRange(target,pos)?"out_of_range":"rejected";
            player.displayClientMessage(Component.translatable("screen.cargoverse.terminal_binding."+reason),false);
        }
        lastRows=null;lastStations=null;broadcastChanges();
    }
    public boolean align(ServerPlayer player,int id) {
        return player==viewer && stillValid(player) && cargoTerminal()!=null && id>=0 && id<PlayerCargoArea.Alignment.values().length
            && cargoTerminal().setAreaAlignment(player,PlayerCargoArea.Alignment.values()[id]);
    }
    public void configure(ServerPlayer player,String key,boolean sale,int price,boolean enabled){
        if(player!=viewer||!stillValid(player)||!canEditOffers()||sale!=saleMode()
            ||cn.or15.cargoverse.cargo.content.CargoSelectors.kind(key)!=warehouseType.cargoKind())return;
        inventory().configureListingOffer(key,sale,price,enabled);lastRows=null;broadcastChanges();
    }
    public void selectWarehouse(ServerPlayer player,PlayerWarehouseType type){if(player!=viewer||!stillValid(player)||type==null)return;
        warehouseType=type;if(terminal()!=null)terminal().selectWarehouse(player,type);lastRows=null;broadcastChanges();}
    public void acceptSnapshot(List<PlayerWarehouseRow> rows,PlayerWarehouseType type,int connections){if(!viewer.level().isClientSide)return;this.rows=List.copyOf(rows);warehouseType=type;this.connections=connections;received=true;}
    @Override public void broadcastChanges(){
        super.broadcastChanges();if(!(viewer instanceof ServerPlayer player)||!stillValid(player)||lastRows!=null&&player.level().getGameTime()%10!=0)return;
        var inv=inventory();int nextConnections=inv==null?0:inv.connectedWarehouses();
        var next=inv==null?List.<PlayerWarehouseRow>of():warehouseType==PlayerWarehouseType.SOLID?inv.listingSnapshot().stream().map(PlayerWarehouseRow::fromListing).filter(row->row.units()>0).toList()
            :warehouseType==PlayerWarehouseType.LIQUID?inv.fluidWarehouseRows().stream().filter(row->row.units()>0).toList():inv.livingWarehouseRows().stream().filter(row->row.units()>0).toList();
        if(lastRows==null||!lastRows.equals(next)||connections!=nextConnections){lastRows=next;connections=nextConnections;PacketDistributor.sendToPlayer(player,new cn.or15.cargoverse.network.PlayerTradeGoodsSnapshotPacket(containerId,next,warehouseType,connections));}
        var nearby=PlayerTradeStationBinding.nearby(player,pos).stream().map(core->new Station(core.tradePointId(),core.tradePointDisplayName(),core.ownerDisplayName(),(int)Math.sqrt(core.getBlockPos().distSqr(pos)))).toList();
        UUID id=device instanceof PlayerTradePointBoundComponent c?c.tradePointId():null;
        if(lastStations==null||!lastStations.equals(nearby)||!Objects.equals(lastBound,id)){lastStations=nearby;lastBound=id;PacketDistributor.sendToPlayer(player,new cn.or15.cargoverse.network.PlayerTerminalStationsPacket(containerId,nearby,id));}
    }
    @Override public boolean stillValid(Player player){return player==viewer&&player.isAlive()&&!player.isSpectator()&&device!=null&&!device.isRemoved()
        &&player.distanceToSqr(pos.getCenter())<=64&&player.level().getBlockEntity(pos)==device
        &&PlayerTradeFacilityAccess.isStatic(player.level(),pos)
        &&(!(device instanceof cn.or15.cargoverse.worldui.WorldUiController ui)||ui.isWorldUiStructureValid())
        &&(player.level().isClientSide||PlayerTradeStationBinding.canManage((ServerPlayer)player,device));}
    @Override public ItemStack quickMoveStack(Player player,int index){return ItemStack.EMPTY;}
}
