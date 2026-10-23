package cn.or15.cargoverse.playertrade;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Fluid offers and bounded observations/transfers of native Create tanks; never shadow fluid storage. */
public final class PlayerTradeFluidInventory {
    private List<IFluidHandler> sampledHandlers = List.of();
    private List<PlayerWarehouseRow> sampledRows = List.of();
    private final java.util.Map<cn.or15.cargoverse.cargo.fluid.FluidCargoIdentity, cn.or15.cargoverse.playertrade.item.ItemTradeOffer> offers = new LinkedHashMap<>();
    private net.minecraft.nbt.CompoundTag invalidOffers;
    public void invalidate() { sampledAt=Long.MIN_VALUE; }
    public void configure(cn.or15.cargoverse.cargo.fluid.FluidCargoIdentity identity, cn.or15.cargoverse.playertrade.item.ItemTradeOffer offer) {
        if(invalidOffers!=null) throw new IllegalStateException("Invalid fluid offers");
        if(offer.equals(cn.or15.cargoverse.playertrade.item.ItemTradeOffer.DISABLED)) offers.remove(identity);
        else {
            if(!offers.containsKey(identity) && offers.size()>=512) throw new IllegalStateException("Too many fluid offers");
            long bytes=identity.components().sizeInBytes();
            for(var other:offers.keySet()) if(!other.equals(identity)) bytes+=other.components().sizeInBytes();
            if(bytes>2097152) throw new IllegalStateException("Fluid offer metadata budget exceeded");
            offers.put(identity,offer);
        }
        invalidate();
    }
    public net.minecraft.nbt.CompoundTag writeOffers() {
        if(invalidOffers!=null) return invalidOffers.copy();
        var result=new net.minecraft.nbt.CompoundTag(); var list=new net.minecraft.nbt.ListTag();
        offers.forEach((id,offer) -> { var row=new net.minecraft.nbt.CompoundTag(); row.putString("Fluid",id.fluidId().toString()); row.put("Components",id.components());
            row.putInt("Buy",offer.purchasePrice()); row.putInt("Sell",offer.salePrice()); row.putBoolean("Buying",offer.purchasesEnabled()); row.putBoolean("Selling",offer.salesEnabled()); list.add(row); });
        result.put("Offers",list); return result;
    }
    public void readOffers(net.minecraft.nbt.CompoundTag saved, net.minecraft.core.HolderLookup.Provider registries) {
        offers.clear(); invalidOffers=null; invalidate();
        try { var list=saved.getList("Offers",net.minecraft.nbt.Tag.TAG_COMPOUND); if(list.size()>512) throw new IllegalArgumentException("Too many fluid offers");
            for(int i=0;i<list.size();i++) {var row=list.getCompound(i); var id=new cn.or15.cargoverse.cargo.fluid.FluidCargoIdentity(net.minecraft.resources.ResourceLocation.parse(row.getString("Fluid")),row.getCompound("Components"));
                id.restore(registries); cn.or15.cargoverse.cargo.data.CargoDataReloadListener.INSTANCE.get().registerFluid(id);
                configure(id,new cn.or15.cargoverse.playertrade.item.ItemTradeOffer(row.getInt("Buy"),row.getInt("Sell"),row.getBoolean("Buying"),row.getBoolean("Selling"))); }
        } catch(RuntimeException failure) { offers.clear(); invalidOffers=saved.copy(); }
    }
    public int insertable(ServerLevel level, UUID core, cn.or15.cargoverse.cargo.fluid.FluidCargoIdentity id, int amount) {
        int accepted=0; var sample=id.restore(level.registryAccess());
        for(var handler: resolve(level,core)) {accepted+=handler.fill(sample.copyWithAmount(amount-accepted),IFluidHandler.FluidAction.SIMULATE); if(accepted==amount) break;}
        return accepted;
    }
    public TankFluidTransfer.Receipt transfer(ServerLevel level,UUID core,cn.or15.cargoverse.cargo.fluid.FluidCargoIdentity id,int amount,boolean insert) {
        if(invalidOffers!=null) throw new IllegalStateException("Invalid fluid configuration");
        var receipt=TankFluidTransfer.execute(resolve(level,core),id.restore(level.registryAccess()),amount,insert); invalidate(); return receipt;
    }
    private long sampledAt = Long.MIN_VALUE;

    public List<IFluidHandler> resolve(ServerLevel level, UUID core) {
        var handlers = new ArrayList<IFluidHandler>();
        for (var tank : PlayerTradeStorageSavedData.get(level).resolve(level, core, PlayerWarehouseType.LIQUID)) {
            var handler = tank instanceof com.simibubi.create.content.fluids.tank.FluidTankBlockEntity nativeTank ? nativeTank.getTankInventory() : null;
            if (handler instanceof net.neoforged.neoforge.fluids.capability.templates.FluidTank && handler.getTanks() == 1) handlers.add(handler);
        }
        return List.copyOf(handlers);
    }
    public List<PlayerWarehouseRow> snapshot(ServerLevel level, UUID core) {
        var handlers = resolve(level, core);
        long now = level.getGameTime();
        if (sampledAt != Long.MIN_VALUE && now - sampledAt < 10 && handlers.equals(sampledHandlers)) return sampledRows;
        var stock = new LinkedHashMap<Key, Long>();
        var capacity = new LinkedHashMap<Key, Long>();
        long emptyCapacity = 0;
        for (var handler : handlers) for (int i = 0; i < handler.getTanks(); i++) {
            var fluid = handler.getFluidInTank(i);
            int size = Math.max(0, handler.getTankCapacity(i));
            if (fluid.isEmpty()) { emptyCapacity += size; continue; }
            var key = new Key(fluid.copyWithAmount(1));
            stock.merge(key, (long)fluid.getAmount(), Long::sum);
            capacity.merge(key, (long)size, Long::sum);
        }
        for (var identity : offers.keySet()) { var key=new Key(identity.restore(level.registryAccess())); stock.putIfAbsent(key,0L); capacity.putIfAbsent(key,0L); }
        var rows = new ArrayList<PlayerWarehouseRow>();
        for (var entry : stock.entrySet()) {
            var fluid = entry.getKey().fluid;
            cn.or15.cargoverse.cargo.fluid.FluidCargoIdentity identity;
            try { identity=cn.or15.cargoverse.cargo.fluid.FluidCargoIdentity.capture(fluid,level.registryAccess()); }
            catch(RuntimeException unsupported) { continue; } // Leave unsupported native tank contents untouched.
            cn.or15.cargoverse.cargo.data.CargoDataReloadListener.INSTANCE.get().registerFluid(identity);
            String id=identity.key().toString();
            var offer=offers.getOrDefault(identity,cn.or15.cargoverse.playertrade.item.ItemTradeOffer.DISABLED);
            String name = fluid.getHoverName().getString();
            if (name.length() > 256) name = name.substring(0, 256);
            rows.add(new PlayerWarehouseRow(id, bounded(entry.getValue()),
                bounded(capacity.get(entry.getKey()) + emptyCapacity), offer.purchasePrice(), offer.salePrice(), offer.purchasesEnabled(), offer.salesEnabled(), name));
            if(rows.size()>=512) break;
        }
        sampledRows = List.copyOf(rows); sampledAt = now; sampledHandlers = handlers;
        return sampledRows;
    }
    private static int bounded(long amount) { return (int)Math.clamp(amount, 0L, Integer.MAX_VALUE); }
    private record Key(FluidStack fluid) {
        @Override public int hashCode() { return FluidStack.hashFluidAndComponents(fluid); }
        @Override public boolean equals(Object other) {
            return other instanceof Key key && FluidStack.isSameFluidSameComponents(fluid, key.fluid);
        }
    }
}
