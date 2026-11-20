package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.playertrade.enclosure.EnclosureRegion;
import cn.or15.cargoverse.blockentity.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import java.util.*;
/** A transfer's explicit local inventory plus optional commercial account. Never chooses a station warehouse. */
public record PlayerTradeContext(PlayerTradeInventory inventory,PlayerTradePointBlockEntity station) {
    public static PlayerTradeContext of(BlockEntity device) {
        if(device instanceof PlayerCargoTerminalBlockEntity terminal)return new PlayerTradeContext(terminal.inventory(),terminal.core());
        if(device instanceof PlayerTradePointAuxiliaryBlockEntity terminal)return new PlayerTradeContext(terminal.inventory(),terminal.core());
        throw new IllegalArgumentException("Not an inventory device");
    }
    public boolean isAvailable(){return inventory.isAvailable();}
    public boolean isOperational(){return station!=null&&station.isOperational();}
    public UUID ownerId(){return station==null?null:station.ownerId();}
    public boolean fluidWarehouseAvailable(){return inventory.fluidWarehouseAvailable();}
    public boolean livingWarehouseAvailable(){return inventory.livingWarehouseAvailable();}
    public boolean vaultAvailable(){return inventory.vaultAvailable();}
    public List<PlayerTradeListing> listingSnapshot(){return inventory.listingSnapshot();}
    public PlayerTradeListing listing(String id){return inventory.listing(id);}
    public List<PlayerWarehouseRow> fluidWarehouseRows(){return inventory.fluidWarehouseRows();}
    public List<PlayerWarehouseRow> livingWarehouseRows(){return inventory.livingWarehouseRows();}
    public List<net.minecraft.world.entity.Mob> livingCandidates(net.minecraft.resources.ResourceLocation id){return inventory.livingCandidates(id);}
    public List<EnclosureRegion> livingAreas(){return inventory.livingAreas();}
    public int insertableWarehouseItems(cn.or15.cargoverse.cargo.item.ItemCargoIdentity id,int amount){return inventory.insertableWarehouseItems(id,amount);}
    public VaultItemTransfer.Receipt transferVaultItems(cn.or15.cargoverse.cargo.item.ItemCargoIdentity id,int amount,boolean insert){return inventory.transferVaultItems(id,amount,insert);}
    public int insertableWarehouseFluid(cn.or15.cargoverse.cargo.fluid.FluidCargoIdentity id,int amount){return inventory.insertableWarehouseFluid(id,amount);}
    public TankFluidTransfer.Receipt transferTankFluid(cn.or15.cargoverse.cargo.fluid.FluidCargoIdentity id,int amount,boolean insert){return inventory.transferTankFluid(id,amount,insert);}
    public void refreshVaultStock(){inventory.refreshVaultStock();}
    public long walletBalance(){return station==null?0:station.walletBalance();}
    public boolean canCreditWallet(long value){return station!=null&&station.canCreditWallet(value);}
    public boolean creditWallet(long value){return station!=null&&station.creditWallet(value);}
    public boolean debitWallet(long value){return station!=null&&station.debitWallet(value);}
    public void recordTrade(long value,long profit,int amount){station.recordTrade(value,profit,amount);}
    public Runnable tradeStatisticsCompensation(){return station.tradeStatisticsCompensation();}
}
