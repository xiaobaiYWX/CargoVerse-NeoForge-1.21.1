package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.blockentity.*;
import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.content.*;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.fluid.*;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import cn.or15.cargoverse.playertrade.*;
import cn.or15.cargoverse.worldui.terminal.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import java.util.*;

/** Native liquid/gas business adapter. All physical mutations use native mB; quotes and UI controls use buckets. */
public final class FluidCargoService {
    private static final CargoMeasure MEASURE=CargoMeasure.LIQUID;
    public static boolean handles(CargoContainerInstance asset) {
        return asset!=null && (asset.load().content() instanceof FluidCargoLoad
            || kind(asset).isFluid());
    }
    public static CargoKind kind(CargoContainerInstance asset) {
        if(asset==null) return CargoKind.LIQUID;
        if(asset.load().content()!=null) return asset.load().content().kind();
        var forms=CargoLoadingRules.equipment(asset).allowedCargoClasses();
        return java.util.Arrays.stream(CargoKind.values()).filter(k->forms.size()==1 && forms.getFirst().equals(k.id())).findFirst().orElse(CargoKind.SOLID);
    }
    public static Selection select(ServerLevel level, cn.or15.cargoverse.playertrade.PlayerTradeContext core, String point,
                                    CargoContainerInstance asset, boolean unloading, int preferred, boolean management) {
        var data=CargoDataReloadListener.INSTANCE.get();
        List<FluidCargoIdentity> choices;
        if(unloading) choices=asset!=null && !asset.load().isInvalid() && asset.load().content() instanceof FluidCargoLoad fluid ? List.of(fluid.identity()):List.of();
        else if(core!=null) choices=core.fluidWarehouseRows().stream().filter(row -> row.units()>0 && (management || row.salesEnabled()))
            .map(row -> data.fluid(ResourceLocation.tryParse(row.cargoGoodId())).orElse(null)).filter(Objects::nonNull).toList();
        else choices=TradePointDayProcessor.recoveredState(level,point).resourceCatalog().sales().stream()
            .map(row -> data.fluid(row.cargoGood()).orElse(null)).filter(Objects::nonNull).toList();
        if(!unloading && asset!=null && asset.hasCargo()) choices=choices.stream().filter(id -> id.equals(asset.load().identity())).toList();
        choices=choices.stream().sorted(Comparator.comparing(id -> id.key().toString())).toList();
        int index=choices.isEmpty()?0:Math.floorMod(preferred,choices.size());
        return new Selection(asset,choices.isEmpty()?null:choices.get(index),index,choices.size());
    }
    public record Selection(CargoContainerInstance asset,FluidCargoIdentity identity,int index,int count) {}
    public static Preview preview(ServerLevel level, ServerPlayer player, cn.or15.cargoverse.playertrade.PlayerTradeContext core,
                                   String point, CargoContainerInstance asset, FluidCargoIdentity id,
                                   boolean unloading,int requested,boolean management) {
        var data=CargoDataReloadListener.INSTANCE.get();
        int current=asset!=null && asset.hasCargo()?asset.load().units():0;
        int capacity=asset==null?0:CargoLoadingRules.equipment(asset).capacityForForm(kind(asset).form());
        if(core!=null)core.refreshVaultStock();
        var listing=core==null||id==null?null:core.listing(id.key().toString());
        var state=core==null?TradePointDayProcessor.recoveredState(level,point):null;
        String key=id==null?"":id.key().toString();
        var sale=state==null?null:state.resourceCatalog().sale(key).orElse(null);
        var acquisition=state==null?null:state.resourceCatalog().acquisition(key).orElse(null);
        int stock=core!=null?(listing==null?0:listing.units()):sale!=null && !sale.createInventory()?Integer.MAX_VALUE
            : bounded(TradePointInventoryService.outputUnits(level,point,key)*1000.0);
        int stockCapacity=core!=null?(listing==null?0:listing.capacity()):sale==null?0:bounded(sale.capacityPerGood()*1000.0);
        int available=unloading?current:stock;
        int space=unloading?core==null?Integer.MAX_VALUE:id==null?0:core.insertableWarehouseFluid(id,Integer.MAX_VALUE):Math.max(0,capacity-current);
        if(unloading && core==null && acquisition!=null)
            space=Math.min(space,TradePointAcquisitionLimit.remainingNative(state,key,MEASURE));
        String reason=null;
        if(asset==null) reason="not_found";
        else if(!handles(asset) || capacity==0) reason="incompatible_container";
        else if(!asset.isActive() || asset.isInvalid() || asset.load().isInvalid()) reason="invalid";
        else if(id!=null && id.kind()!=kind(asset)) reason="incompatible_container";
        else if(id==null) reason=unloading?"empty":"stock_empty";
        else if(asset.hasCargo() && !id.equals(asset.load().identity())) reason="other_cargo_loaded";
        else if(requested<=0 || requested>Integer.MAX_VALUE/1000) reason="invalid_amount";
        if(reason==null && !unloading) {
            try {
                var definition=data.container(ResourceLocation.tryParse(asset.containerDefinitionId())).orElse(null);
                if(definition==null) reason="incompatible_container";
                else {
                    var rules=data.fluidTransport(id.fluidId());
                    if(rules.cargoClass()!=id.kind().form()
                        || asset.hasCargo() && (!asset.load().content().transport().equals(rules)
                            || !cn.or15.cargoverse.cargo.transport.CargoTransportService.compatible(asset,definition,rules.properties())))
                        reason="transport_changed";
                }
            } catch(IllegalArgumentException changed) { reason="transport_changed"; }
        }
        int amount=reason==null?MEASURE.transferableAmount(requested,available,space):0;
        if(reason==null && amount==0) reason=unloading?space<=0?"stock_full":"invalid_amount":stock<=0?"stock_empty":"overload";
        if(reason==null && core!=null && (!core.isAvailable() || !core.fluidWarehouseAvailable())) reason="warehouse_disconnected";
        if(reason==null && !management && core!=null) {
            if(!core.isOperational()) reason="closed";
            else if(listing==null) reason="not_listed";
            else if(unloading?!listing.purchasesEnabled():!listing.salesEnabled()) reason=unloading?"purchases_disabled":"sales_disabled";
        }
        if(reason==null && core==null) {
            if(!TradePointRegistrationService.isActive(level,point)) reason="unbound";
            else if(unloading?acquisition==null:sale==null) reason=unloading?"not_demanded":"not_sold";
            else if(unloading && !TradePointAcquisitionLimit.accepts(state,key,amount,MEASURE)) reason="daily_limit_exceeded";
        }
        double market=core!=null||management?1:unloading?TradePointPricingService.currentSellModifier(level,point,key):TradePointPricingService.currentBuyModifier(level,point,key);
        double signed=core!=null||player==null||management?1:unloading?ManufacturerTradeService.signedSellModifier(level,point,player.getUUID()):ManufacturerTradeService.signedBuyModifier(level,point,player.getUUID());
        int unitPrice=management?0:core!=null?listing==null?0:unloading?listing.purchasePrice():listing.salePrice():unloading?acquisition==null?0:acquisition.unitPrice():sale==null?0:sale.unitPrice();
        int price=0;
        try { price=MEASURE.priceFor(amount,unitPrice,market,signed); }
        catch(ArithmeticException invalid) { if(reason==null) reason="invalid_amount"; }
        if(reason==null && player!=null) {
            if(!asset.ownerId().equals(player.getUUID()) && !(management && core!=null && asset.ownerId().equals(core.ownerId()))) reason="not_owner";
            else if(!management && !PlayerShippingProfileSavedData.get(level).isRegistered(player.getUUID())) reason="license_required";
            else if(!management && unloading && !CurrencyService.canCredit(player,CurrencyService.DEFAULT_CURRENCY_ID,price)) reason="wallet_full";
            else if(!management && !unloading && CurrencyService.availableValue(player,CurrencyService.DEFAULT_CURRENCY_ID)<price) reason="insufficient_funds";
        }
        if(reason==null && !management && core!=null && (unloading?core.walletBalance()<price:!core.canCreditWallet(price))) reason=unloading?"point_funds_low":"point_wallet_full";
        return new Preview(asset,id,amount,current,capacity,stock,stockCapacity,price,market,signed,reason);
    }
    private static int bounded(double value) { return (int)Math.clamp(value,0,Integer.MAX_VALUE); }
    public record Preview(CargoContainerInstance asset,FluidCargoIdentity identity,int amount,int current,int capacity,
                          int stock,int stockCapacity,int price,double market,double signed,String reason) {
        public boolean allowed() { return reason==null; }
        public String key() { return identity==null?"":identity.key().toString(); }
        public String name(ServerLevel level) { return identity==null?"":identity.restore(level.registryAccess()).getHoverName().getString(); }
    }
    public static CargoContainerInstance append(ServerLevel level,CargoContainerInstance asset,FluidCargoIdentity id,int amount,int cost) {
        var data=CargoDataReloadListener.INSTANCE.get();
        asset=CargoEquipmentUpgrade.forLoading(asset);
        var definition=data.container(ResourceLocation.parse(asset.containerDefinitionId())).orElseThrow();
        var rules=data.fluidTransport(id.fluidId());
        if(asset.hasCargo() && !(asset.load().content() instanceof FluidCargoLoad)) throw new IllegalArgumentException("Other cargo loaded");
        if(asset.hasCargo() && !asset.load().identity().equals(id)) throw new IllegalArgumentException("Different fluid variant");
        var content=asset.hasCargo()?((FluidCargoLoad)asset.load().content()).append(amount,rules,asset.container(),level.getGameTime())
            :FluidCargoLoad.load(id,amount,rules,asset.container(),level.getGameTime());
        content=(FluidCargoLoad)cn.or15.cargoverse.cargo.transport.CargoTransportService.prepare(level,asset,content,definition);
        return asset.withLoad(new CargoLoad(content,asset.hasCargo()?asset.load().affixState():new CompoundTag(),
            Math.addExact(asset.hasCargo()?asset.load().acquisitionCost():0,cost),"active","",0));
    }
    /** Call only after a fresh preview inside the serial executor; every mutation has compensation. */
    public static boolean commit(ServerLevel level,ServerPlayer player,cn.or15.cargoverse.playertrade.PlayerTradeContext core,String point,
                                  Preview preview,boolean unloading,boolean management) {
        if(!preview.allowed()) return false;
        var asset=preview.asset(); var repository=CargoInstanceRepository.get(level); int units=preview.amount();
        try(var tx=new CargoTradeTransaction()) {
            CurrencyService.PaymentResult payment=null; CurrencyService.CreditResult credit=null;
            if(!management) {
                if(unloading) {credit=CurrencyService.credit(player,CurrencyService.DEFAULT_CURRENCY_ID,preview.price()); if(!credit.success()) return false; tx.addCompensation("fluid.credit",credit.receipt()::refund);}
                else {payment=CurrencyService.take(player,CurrencyService.DEFAULT_CURRENCY_ID,preview.price()); if(!payment.success()) return false; tx.addCompensation("fluid.payment",payment.receipt()::refund);}
            }
            TankFluidTransfer.Receipt receipt=null;
            if(core!=null) {
                if(!management) {
                    if(unloading) { if(!core.debitWallet(preview.price())) return false; tx.addCompensation("fluid.point_wallet",()->core.creditWallet(preview.price())); }
                    else { if(!core.creditWallet(preview.price())) return false; tx.addCompensation("fluid.point_wallet",()->core.debitWallet(preview.price())); }
                }
                receipt=core.transferTankFluid(preview.identity(),preview.amount(),unloading);
                var journal=receipt; tx.addCompensation("fluid.tanks",()-> { journal.rollback(); core.refreshVaultStock(); });
            } else {
                var previous=TradePointDayProcessor.recoveredState(level,point); var economy=TradePointEconomySavedData.get(level);
                tx.addCompensation("fluid.station",()->economy.put(previous));
                if(!unloading && !TradePointInventoryService.consumeOutputAmount(level,point,preview.key(),units,MEASURE)) return false;
            }
            var updated=unloading?asset.withLoad(CargoLoadMutation.remove(asset.load(),preview.amount())):append(level,asset,preview.identity(),preview.amount(),preview.price());
            tx.apply("fluid.asset",()->repository.save(updated),()->repository.save(asset));
            if(!management && core==null) {
                var style=PlayerShippingStyleSavedData.get(level);
                var completedLeg=style.completedLeg(player.getUUID(),point,asset);
                if(unloading) {
                    var offer=TradePointDayProcessor.recoveredState(level,point).resourceCatalog().acquisition(preview.key()).orElseThrow();
                    var award=NaturalTransportExperienceService.quote(level,point,asset.load(),preview.amount(),offer);
                    TradePointTransactionService.recordSale(level,point,preview.key(),preview.price(),award.prosperityExperience(),units);
                    var licenses=CargoShippingLicenseSavedData.get(level);
                    tx.apply("fluid.license",()->licenses.addExperience(player.getUUID(),award.licenseExperience()),licenses.compensationFor(player.getUUID()));
                } else TradePointTransactionService.recordPurchase(level,point,preview.key(),preview.price(),units);
                tx.apply("fluid.style",()->style.recordPortMutation(level,player.getUUID(),point,asset,updated),style.compensationFor(player.getUUID(),asset.containerId()));
                var career=cn.or15.cargoverse.player.PlayerCareerStatisticsSavedData.get(level);
                tx.apply("fluid.career",()-> {
                    if(unloading) CargoTradeCareerStatistics.recordDelivery(career,player.getUUID(),completedLeg,point,asset.load(),updated.load(),preview.amount(),preview.price(),System.currentTimeMillis());
                    else CargoTradeCareerStatistics.recordPurchase(career,player.getUUID(),completedLeg,point,preview.price());
                },career.compensationFor(player.getUUID()));
                ManufacturerTradeService.recordDiscovery(tx,level,point,player.getUUID(),"fluid.manufacturer");
                if(unloading) {
                    var contribution=ManufacturerTradeService.supplyContribution(level,point,preview.key(),MEASURE.operations(units));
                    if(contribution.awarded()) {
                        var profiles=PlayerShippingProfileSavedData.get(level); var previous=profiles.manufacturerReputation(player.getUUID(),contribution.manufacturer());
                        tx.apply("fluid.reputation",()->profiles.addManufacturerReputation(player.getUUID(),contribution.manufacturer(),contribution.points()),
                            ()->profiles.setManufacturerReputation(player.getUUID(),contribution.manufacturer(),previous));
                    }
                }
            }
            if(core!=null) {
                core.refreshVaultStock();
                if(!management) tx.apply("fluid.point_statistics",()->core.recordTrade(preview.price(),unloading?-preview.price():preview.price(),units),core.tradeStatisticsCompensation());
            }
            if(payment!=null) payment.receipt().complete(); if(credit!=null) credit.receipt().complete(); if(receipt!=null) receipt.complete();
            tx.commit(); CargoPhysicalRefreshService.scheduleAfterTransaction(level,updated); return true;
        } catch(RuntimeException error) {
            if(error instanceof TunnelPathUnavailableException){if(player!=null)player.displayClientMessage(Component.translatable("message.cargoverse.player_trade_point.reason.logistics_unavailable"),true);}
            else cn.or15.cargoverse.CargoVerseMod.LOGGER.error("Fluid cargo transaction failed for {}",asset.containerId(),error);return false;
        }
    }
    public static ContainerLoaderDisplaySnapshot loaderDisplay(ServerLevel level,cn.or15.cargoverse.playertrade.PlayerTradeContext core,String point,CargoContainerInstance asset,int index,int requested) {
        var choice=select(level,core,point,asset,false,index,false); var p=preview(level,null,core,point,asset,choice.identity(),false,requested,false);
        var rules=choice.identity()==null?null:CargoDataReloadListener.INSTANCE.get().fluidTransport(choice.identity().fluidId());
        return new ContainerLoaderDisplaySnapshot(asset==null?-1:asset.containerId(),asset==null?"":asset.displayName(),
            asset!=null&&asset.hasCargo()?asset.load().goodId():ItemCargoKey.NONE.id(),p.current(),p.capacity(),asset==null?0:asset.totalMass(),1,
            p.identity()==null?ItemCargoKey.NONE.id():p.key(),p.name(level),rules==null?"":rules.affixIdsRaw(),p.stock(),p.stockCapacity(),rules==null?0:rules.massPerBucket(),
            p.price(),CurrencyService.displayAbbreviation(CurrencyService.DEFAULT_CURRENCY_ID),requested,rules==null?0:rules.massFor(p.amount()),"overload".equals(p.reason())).withKind(kind(asset));
    }
    public static CargoUnloaderDisplaySnapshot unloaderDisplay(ServerLevel level,cn.or15.cargoverse.playertrade.PlayerTradeContext core,String point,CargoContainerInstance asset,int requested) {
        var id=asset!=null&&asset.load().content() instanceof FluidCargoLoad f?f.identity():null;
        var p=preview(level,null,core,point,asset,id,true,requested,false);
        return new CargoUnloaderDisplaySnapshot(asset==null?-1:asset.containerId(),asset==null?"":asset.displayName(),id==null?ItemCargoKey.NONE.id():p.key(),p.name(level),
            p.current(),p.capacity(),1,p.market(),p.price(),CurrencyService.displayAbbreviation(CurrencyService.DEFAULT_CURRENCY_ID),requested,p.allowed()).withKind(kind(asset));
    }
    public static PlayerWarehouseTransferSnapshot warehousePreview(ServerLevel level,PlayerTradePointAuxiliaryBlockEntity terminal,boolean unloading,int index,int requested) {
        var core=terminal==null?null:cn.or15.cargoverse.playertrade.PlayerTradeContext.of(terminal);
        if(core==null || !core.fluidWarehouseAvailable()) return new PlayerWarehouseTransferSnapshot("","","",0,0,0,0,0,0,requested,unloading,false,false,"warehouse_disconnected");
        var area=terminal.operationArea();
        var asset=area==null?null:CargoTerminalDetectionService.detect(level,area.areaBounds());
        if(asset!=null && kind(asset)!=terminal.warehouseType().cargoKind())
            return new PlayerWarehouseTransferSnapshot(asset.displayName(),"","",0,0,0,0,0,0,requested,unloading,true,false,"incompatible_container");
        var choice=select(level,core,"",asset,unloading,index,true);
        var p=preview(level,null,core,"",asset,choice.identity(),unloading,requested,true);
        return new PlayerWarehouseTransferSnapshot(asset==null?"":asset.displayName(),p.key(),p.name(level),choice.index(),choice.count(),p.stock(),p.stockCapacity(),
            p.current(),p.capacity(),requested,unloading,asset!=null,area!=null && p.allowed(),area==null?"area_incomplete":p.reason()==null?"":p.reason());
    }
    public static boolean warehouseExecute(ServerPlayer player,PlayerTradePointAuxiliaryBlockEntity terminal) {
        return CargoTradeSerialExecutor.execute(player.serverLevel(),()-> {
            var core=cn.or15.cargoverse.playertrade.PlayerTradeContext.of(terminal); if(core==null || !terminal.isWorldUiStructureValid() || !terminal.requireWarehouseAccess(player)
                || player.distanceToSqr(terminal.getBlockPos().getCenter())>64) return false;
            var area=terminal.operationArea();
            if(area==null) {player.displayClientMessage(Component.translatable("message.cargoverse.player_trade_point.reason.area_incomplete"),true);return false;}
            var asset=area==null?null:CargoTerminalDetectionService.detect(player.serverLevel(),area.areaBounds());
            if(asset!=null && !CargoTransferOrderService.availableForImmediateTransfer(player.serverLevel(),asset.containerId())) {
                player.displayClientMessage(Component.translatable("message.cargoverse.player_trade_point.reason.asset_busy"),true); return false;
            }
            if(asset!=null && kind(asset)!=terminal.warehouseType().cargoKind()) {
                player.displayClientMessage(Component.translatable("message.cargoverse.player_trade_point.reason.incompatible_container"),true);return false;
            }
            var choice=select(player.serverLevel(),core,"",asset,terminal.warehouseUnloading(),terminal.warehouseCargoIndex(),true);
            var p=preview(player.serverLevel(),player,core,"",asset,choice.identity(),terminal.warehouseUnloading(),(int)terminal.warehouseRequestedUnits(),true);
            if(!p.allowed()) {player.displayClientMessage(Component.translatable("message.cargoverse.player_trade_point.reason."+p.reason()),true);return false;}
            return commit(player.serverLevel(),player,core,"",p,terminal.warehouseUnloading(),true);
        });
    }
    private FluidCargoService() {}
}
