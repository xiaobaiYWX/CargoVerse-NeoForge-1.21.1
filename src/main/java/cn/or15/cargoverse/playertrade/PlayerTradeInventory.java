package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.playertrade.enclosure.EnclosureRegion;
import cn.or15.cargoverse.cargo.item.ItemCargoIdentity;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.playertrade.item.ItemTradeOffer;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import java.util.List;

/** Local quotations and native storage access rooted at a device, independent of any trade point. */
public final class PlayerTradeInventory {
    private final BlockEntity origin;
    private java.util.UUID id=java.util.UUID.randomUUID();
    public java.util.UUID id(){return id;}
    public static PlayerTradeInventory at(BlockEntity entity) {
        return entity instanceof cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity t?t.inventory()
            :entity instanceof cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity t?t.inventory():null;
    }
    private final PlayerTradeVaultInventory warehouseInventory = new PlayerTradeVaultInventory();
    private final PlayerTradeFluidInventory fluidInventory = new PlayerTradeFluidInventory();
    public PlayerTradeInventory(BlockEntity origin) { this.origin=origin; }
    public Level getLevel() { return origin.getLevel(); }
    public net.minecraft.core.BlockPos getBlockPos() { return origin.getBlockPos(); }
    public boolean isAvailable() { return !origin.isRemoved() && getLevel() instanceof ServerLevel && PlayerTradeFacilityAccess.isStatic(getLevel(),getBlockPos()); }
    private void changed() { origin.setChanged(); if(getLevel()!=null) getLevel().sendBlockUpdated(getBlockPos(),origin.getBlockState(),origin.getBlockState(),2); }
    public CompoundTag save() {
        var tag=new CompoundTag();tag.putUUID("DeviceId",id);tag.put("Items",warehouseInventory.writeOffers());tag.put("Fluids",fluidInventory.writeOffers());tag.put("Living",livingInventory.writeOffers());return tag;
    }
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        if(tag.hasUUID("DeviceId"))id=tag.getUUID("DeviceId");
        warehouseInventory.readOffers(tag.getCompound("Items"),registries);fluidInventory.readOffers(tag.getCompound("Fluids"),registries);livingInventory.readOffers(tag.getCompound("Living"));
    }
    public PlayerTradeListing listing(String goodId) {
        if(cn.or15.cargoverse.cargo.content.CargoSelectors.kind(goodId)==cn.or15.cargoverse.cargo.content.CargoKind.LIVING) return livingWarehouseRows().stream()
            .filter(row->row.cargoGoodId().equals(goodId)).map(row->new PlayerTradeListing(row.cargoGoodId(),row.units(),row.capacity(),row.purchasePrice(),row.salePrice(),row.purchasesEnabled(),row.salesEnabled())).findFirst().orElse(null);
        if(cn.or15.cargoverse.cargo.content.CargoSelectors.kind(goodId).isFluid()) return fluidWarehouseRows().stream()
            .filter(row -> row.cargoGoodId().equals(goodId)).map(row -> new PlayerTradeListing(row.cargoGoodId(),row.units(),row.capacity(),row.purchasePrice(),row.salePrice(),row.purchasesEnabled(),row.salesEnabled())).findFirst().orElse(null);
        return listingSnapshot().stream().filter(row -> row.cargoGoodId().equals(goodId)).findFirst().orElse(null);
    }
    public List<PlayerTradeListing> listingSnapshot() {
        return isAvailable() && getLevel() instanceof ServerLevel server
            ? warehouseInventory.snapshot(server, origin.getBlockPos()) : List.of();
    }
    private final cn.or15.cargoverse.playertrade.PlayerTradeLivingInventory livingInventory=new cn.or15.cargoverse.playertrade.PlayerTradeLivingInventory();
    public List<net.minecraft.world.entity.Mob> livingCandidates(ResourceLocation species) { return livingInventory.candidates(this,species); }
    public List<EnclosureRegion> livingAreas() { return livingInventory.regions(this); }
    public boolean livingWarehouseAvailable() { return livingInventory.available(this); }
    public List<PlayerWarehouseRow> livingWarehouseRows() { return livingInventory.snapshot(this); }
    public boolean vaultAvailable() {
        return getLevel() instanceof ServerLevel && isWarehouseInventoryUsable();
    }
    public boolean fluidWarehouseAvailable() {
        return isAvailable() && getLevel() instanceof ServerLevel server
            && !fluidInventory.resolve(server, origin.getBlockPos()).isEmpty();
    }
    public List<PlayerWarehouseRow> fluidWarehouseRows() {
        return isAvailable() && getLevel() instanceof ServerLevel server
            ? fluidInventory.snapshot(server, origin.getBlockPos()) : List.of();
    }
    /** Native fluids share the same Create tank connections. */
    public int connectedWarehouses() {
        return (vaultAvailable() ? PlayerWarehouseType.SOLID.bit() : 0)
            | (fluidWarehouseAvailable() ? PlayerWarehouseType.LIQUID.bit() : 0)
            | (livingWarehouseAvailable() ? PlayerWarehouseType.LIVING.bit() : 0);
    }
    public boolean isWarehouseInventoryUsable() {
        return isAvailable() && getLevel() instanceof ServerLevel server
            && warehouseInventory.error().isEmpty() && warehouseInventory.resolve(server, origin.getBlockPos()) != null;
    }
    public void refreshVaultStock() { warehouseInventory.invalidate(); fluidInventory.invalidate(); livingInventory.invalidate(); }
    public int insertableWarehouseFluid(cn.or15.cargoverse.cargo.fluid.FluidCargoIdentity id,int amount) {
        return fluidWarehouseAvailable() ? fluidInventory.insertable((ServerLevel)getLevel(),origin.getBlockPos(),id,amount) : 0;
    }
    public cn.or15.cargoverse.playertrade.TankFluidTransfer.Receipt transferTankFluid(cn.or15.cargoverse.cargo.fluid.FluidCargoIdentity id,int amount,boolean insert) {
        if(!fluidWarehouseAvailable()) throw new IllegalStateException("Fluid storage unavailable");
        return fluidInventory.transfer((ServerLevel)getLevel(),origin.getBlockPos(),id,amount,insert);
    }
    public int insertableWarehouseItems(ItemCargoIdentity identity, int requested) {
        return isWarehouseInventoryUsable() && getLevel() instanceof ServerLevel server
            ? warehouseInventory.insertable(server, origin.getBlockPos(), identity, requested) : 0;
    }
    public VaultItemTransfer.Receipt transferVaultItems(ItemCargoIdentity identity, int count, boolean insert) {
        if (!isWarehouseInventoryUsable()) throw new IllegalStateException("Vault unavailable");
        return warehouseInventory.transfer((ServerLevel)getLevel(), origin.getBlockPos(), identity, count, insert);
    }
    public void configureWarehouseItemOffer(ItemCargoIdentity identity, ItemTradeOffer offer) {
        if (!isAvailable()) throw new IllegalStateException("No available static inventory device");
        identity.restore(getLevel().registryAccess());
        warehouseInventory.configure(identity, offer);
        changed();

    }
    public void configureListingOffer(String goodId, boolean saleMode, int unitPrice, boolean enabled) {
        if (!isAvailable()) throw new IllegalStateException("No available static inventory device");
        refreshVaultStock();
        PlayerTradeListing current = listing(goodId);
        if (enabled && (current == null || current.units() <= 0))
            throw new IllegalArgumentException("Stock a sample before listing this variant");
        if (current == null) return;
        putListing(saleMode ? current.withSaleOffer(unitPrice, enabled)
            : current.withPurchaseOffer(unitPrice, enabled));
    }
    /** Configures quotations only; all physical items remain owned by Create. */
    public void putListing(PlayerTradeListing listing) {
        if (listing == null || listing.cargoGoodId().isBlank()) return;
        if(cn.or15.cargoverse.cargo.content.CargoSelectors.kind(listing.cargoGoodId())==cn.or15.cargoverse.cargo.content.CargoKind.LIVING) {
            var species=cn.or15.cargoverse.cargo.content.CargoSelectors.entityId(listing.cargoGoodId());
            CargoDataReloadListener.INSTANCE.get().entityProperties(species).orElseThrow();
            livingInventory.configure(species,new ItemTradeOffer(listing.purchasePrice(),listing.salePrice(),listing.purchasesEnabled(),listing.salesEnabled()));changed();return;
        }
        if (cn.or15.cargoverse.cargo.content.CargoSelectors.kind(listing.cargoGoodId()).isFluid()) {
            var identity = CargoDataReloadListener.INSTANCE.get().fluid(ResourceLocation.parse(listing.cargoGoodId())).orElseThrow();
            fluidInventory.configure(identity, new ItemTradeOffer(listing.purchasePrice(), listing.salePrice(), listing.purchasesEnabled(), listing.salesEnabled()));
            changed(); return;
        }
        var option = cn.or15.cargoverse.cargo.data.CargoDataReloadListener.INSTANCE.get()
            .good(net.minecraft.resources.ResourceLocation.parse(listing.cargoGoodId())).orElseThrow();
        configureWarehouseItemOffer(option.identity(), new ItemTradeOffer(listing.purchasePrice(), listing.salePrice(),
            listing.purchasesEnabled(), listing.salesEnabled()));
    }
}
