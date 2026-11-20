package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.playertrade.enclosure.EnclosureAdmission;
import cn.or15.cargoverse.trade.EnclosureCargoRelease.Release;
import cn.or15.cargoverse.blockentity.*;
import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.content.*;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.entity.*;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.playertrade.*;
import cn.or15.cargoverse.worldui.terminal.*;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/** Native creature transfer adapter for the existing player trade-point facilities. */
public final class LivingCargoService {
    public static boolean handles(CargoContainerInstance asset) { return asset!=null && (asset.load().content() instanceof LivingCargoLoad
        || CargoLoadingRules.equipment(asset).allowedCargoClasses().equals(List.of("living"))); }
    public record Selection(LivingCargoIdentity identity,int index,int count) {}
    public static Selection select(cn.or15.cargoverse.playertrade.PlayerTradeContext core,CargoContainerInstance asset,boolean unloading,int preferred,boolean management) {
        List<LivingCargoIdentity> choices;
        if(unloading) choices=asset!=null&&asset.load().content() instanceof LivingCargoLoad living?List.of(living.identity()):List.of();
        else choices=core==null||asset!=null&&asset.load().isQuarantined()?List.of():core.livingWarehouseRows().stream().filter(row->row.units()>0&&(management||row.salesEnabled()))
            .map(row->new LivingCargoIdentity(CargoSelectors.entityId(row.cargoGoodId())))
            .filter(id->asset==null||!asset.hasCargo()||id.equals(asset.load().identity())).toList();
        int index=choices.isEmpty()?0:Math.floorMod(preferred,choices.size());return new Selection(choices.isEmpty()?null:choices.get(index),index,choices.size());
    }
    public record Preview(CargoContainerInstance asset,LivingCargoIdentity identity,EntityPropertyDefinition definition,LivingChamber chamber,
                          List<Mob> sources,List<LivingCargoEntity> individuals,List<Release> releases,
                          int current,int capacity,int stock,int price,boolean unloading,String reason) {
        public Preview { sources=List.copyOf(sources);individuals=List.copyOf(individuals);releases=List.copyOf(releases); }
        public int amount() { return unloading?releases.size():individuals.size(); }
        public boolean allowed() { return reason==null; }
        public String key() { return identity==null?"":identity.key().toString(); }
        public String name() { return identity==null?"":net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(identity.entityType()).getDescription().getString(); }
        public double mass() { return amount()==0?0:CargoMeasure.ENTITIES.massFor(amount(),asset.load().content() instanceof LivingCargoLoad living?living.transport().unitMass():definition.transport().unitMass()); }
        public String fingerprint() {
            try {
                var digest=java.security.MessageDigest.getInstance("SHA-256");
                for(var entry:unloading?releases.stream().map(Release::individual).toList():individuals) {
                    // Native AI/position/age timers keep changing while the confirmation is open.
                    // Reconfirm identity, health and ownership; capture the latest full save at commit.
                    var state=entry.data();var value=entry.uuid()+"|"+entry.health()+"|"+entry.maxHealth()
                        +"|"+state.getString("CustomName")+"|"+(state.hasUUID("Owner")?state.getUUID("Owner"):"");
                    digest.update(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                }
                for(var release:releases) digest.update(release.position().toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                return HexFormat.of().formatHex(digest.digest());
            } catch(java.security.NoSuchAlgorithmException impossible) {throw new IllegalStateException(impossible);}
        }
    }
    public static Preview preview(ServerLevel level,ServerPlayer player,cn.or15.cargoverse.playertrade.PlayerTradeContext core,CargoContainerInstance asset,
                                  LivingCargoIdentity identity,boolean unloading,int requested,boolean management) {
        var data=CargoDataReloadListener.INSTANCE.get();var definition=identity==null?null:data.entityProperties(identity.entityType()).orElse(null);
        var living=asset!=null&&asset.load().content() instanceof LivingCargoLoad content?content:null;
        var chamber=living!=null?living.chamber():asset==null?null:data.livingChamber(ResourceLocation.parse(asset.containerDefinitionId())).orElse(null);
        int current=living==null?0:living.amount();
        int capacity=asset==null||chamber==null?0:CargoLoadingRules.equipment(asset).capacityForForm(CargoClass.LIVING)
            /Math.max(1,living!=null?living.spacePerEntity():definition==null?1:definition.spaceUnits());
        var listing=core==null||identity==null?null:core.listing(identity.key().toString());
        int stock=listing==null?0:listing.units();String reason=null;
        if(core==null||!core.isAvailable()||!core.livingWarehouseAvailable()) reason="warehouse_disconnected";
        else if(asset==null) reason="not_found";
        else if(!handles(asset)||chamber==null||capacity<=0) reason="incompatible_container";
        else if(!asset.isActive()||asset.isInvalid()||asset.load().isInvalid()) reason="invalid";
        else if(identity==null) reason=unloading?"empty":"stock_empty";
        else if(asset.hasCargo() && !identity.equals(asset.load().identity())) reason="other_cargo_loaded";
        // Keep the transaction batch bound separate from container space and enclosure population capacity.
        else if(requested<1||requested>256) reason="invalid_amount";
        else if(!unloading && definition==null) reason="living_unsupported";
        else if(player!=null && !asset.ownerId().equals(player.getUUID()) && !(management&&asset.ownerId().equals(core.ownerId()))) reason="not_owner";
        if(reason==null&&!management) {
            if(!core.isOperational()) reason="closed";
            else if(listing==null || (unloading?!listing.purchasesEnabled():!listing.salesEnabled())) reason="not_listed";
            else if(player!=null&&!cn.or15.cargoverse.player.PlayerShippingProfileSavedData.get(level).isRegistered(player.getUUID())) reason="license_required";
        }
        var sources=new ArrayList<Mob>();var individuals=new ArrayList<LivingCargoEntity>();var releases=new ArrayList<Release>();
        if(reason==null && !unloading) {
            var equipment=data.container(ResourceLocation.parse(asset.containerDefinitionId())).orElse(null);
            if(equipment==null || living!=null && (!living.transport().equals(definition.transport()) || living.spacePerEntity()!=definition.spaceUnits()
                || !cn.or15.cargoverse.cargo.transport.CargoTransportService.compatible(asset,equipment,definition.transport().properties()))) reason="transport_changed";
            else {
                int limit=Math.min(requested,Math.max(0,capacity-current));
                long bytes=living==null?0:living.entities().stream().mapToLong(entity->entity.storedSize()).sum();
                for(var mob:core.livingCandidates(identity.entityType())) {
                    if(sources.size()>=limit) break;
                    if(!authorized(mob,player,management) || CargoInstanceRepository.get(level).livingOwner(mob.getUUID())!=null) continue;
                    try {
                        var individual=LivingCargoEntity.capture(mob);
                        if(!chamber.accepts(individual) || bytes+individual.storedSize()>chamber.maxTotalBytes()) {
                            if(individuals.isEmpty()) reason="living_data_limit";
                            continue;
                        }
                        sources.add(mob);individuals.add(individual);bytes+=individual.storedSize();
                    } catch(IllegalArgumentException unsupported) { /* Not an eligible native save, never truncate it. */ }
                }
                if(individuals.isEmpty()) {if(reason==null) reason=limit==0?"overload":"living_no_eligible_entity";} else reason=null;
            }
        } else if(reason==null) {
            if (living == null) reason = "empty";
            else {
                var enclosures = PlayerTradeStorageAccess.enclosures(level, core.inventory().getBlockPos(), false);
                var plan = EnclosureCargoRelease.plan(level, enclosures, living.last(Math.min(requested, current)),
                    individual -> authorized(individual, player, management));
                releases.addAll(plan.releases());
                reason = plan.reason();
            }
        }
        int amount=unloading?releases.size():individuals.size();int price=0;
        if(reason==null&&!management) {
            try {price=CargoMeasure.ENTITIES.priceFor(amount,unloading?listing.purchasePrice():listing.salePrice(),1,1);}
            catch(ArithmeticException overflow) {reason="invalid_amount";}
            if(reason==null&&player!=null) {
                if(unloading&&!CurrencyService.canCredit(player,CurrencyService.DEFAULT_CURRENCY_ID,price)) reason="wallet_full";
                else if(!unloading&&CurrencyService.availableValue(player,CurrencyService.DEFAULT_CURRENCY_ID)<price) reason="insufficient_funds";
            }
            if(reason==null&&(unloading?core.walletBalance()<price:!core.canCreditWallet(price))) reason=unloading?"point_funds_low":"point_wallet_full";
        }
        return new Preview(asset,identity,definition,chamber,sources,individuals,releases,current,capacity,stock,price,unloading,reason);
    }
    private static boolean authorized(Mob mob,ServerPlayer player,boolean management) {
        if(!management && (mob.hasCustomName()||mob instanceof net.minecraft.world.entity.OwnableEntity own && own.getOwnerUUID()!=null)) return false;
        if(mob instanceof net.minecraft.world.entity.OwnableEntity own && own.getOwnerUUID()!=null
            && player!=null&&!own.getOwnerUUID().equals(player.getUUID())) return false;
        for(var item:mob.getAllSlots()) if(!item.isEmpty()) return false;
        return true;
    }
    private static boolean authorized(LivingCargoEntity individual,ServerPlayer player,boolean management) {
        var tag=individual.data();
        if(!management && (tag.contains("CustomName")||tag.hasUUID("Owner"))) return false;
        return !tag.hasUUID("Owner")||player==null||tag.getUUID("Owner").equals(player.getUUID());
    }
    public static boolean commit(ServerLevel level,ServerPlayer player,cn.or15.cargoverse.playertrade.PlayerTradeContext core,Preview preview,boolean management) {
        if(!preview.allowed()||preview.amount()==0) return false;
        var reachable=cn.or15.cargoverse.playertrade.PlayerTradeLivingInventory.transferRegions(core.inventory());
        if(preview.unloading()?preview.releases().stream().anyMatch(r->reachable.stream().noneMatch(region->region.contains(r.bounds())))
            :preview.sources().stream().anyMatch(m->reachable.stream().noneMatch(b->b.contains(m.position()))))return false;
        if(preview.unloading()) {
            var admission=new EnclosureAdmission(level,reachable);
            for(var release:preview.releases())if(!admission.reserve(release.position(),release.bounds()))return false;
        } else {
            var recognized=core.livingCandidates(preview.identity().entityType()).stream().map(Mob::getUUID).collect(java.util.stream.Collectors.toSet());
            if(preview.sources().stream().anyMatch(mob->!recognized.contains(mob.getUUID())))return false;
        }
        var repository=CargoInstanceRepository.get(level);var asset=preview.asset();
        if(!asset.equals(repository.findById(asset.containerId()))) return false;
        if(!preview.unloading()) for(int i=0;i<preview.sources().size();i++) {
            var mob=preview.sources().get(i);
            if(!mob.isAlive() || level.getEntity(mob.getUUID())!=mob
                || !authorized(mob,player,management) || repository.livingOwner(mob.getUUID())!=null
                || !LivingCargoEntity.capture(mob).equals(preview.individuals().get(i))) return false;
        }
        boolean committed=false;
        try(var tx=new CargoTradeTransaction()) {
            CurrencyService.PaymentResult payment=null;CurrencyService.CreditResult credit=null;
            if(!management) {
                if(preview.unloading()) {credit=CurrencyService.credit(player,CurrencyService.DEFAULT_CURRENCY_ID,preview.price());if(!credit.success()) return false;tx.addCompensation("living.credit",credit.receipt()::refund);
                    if(!core.debitWallet(preview.price())) return false;tx.addCompensation("living.point",()->core.creditWallet(preview.price()));}
                else {payment=CurrencyService.take(player,CurrencyService.DEFAULT_CURRENCY_ID,preview.price());if(!payment.success())return false;tx.addCompensation("living.payment",payment.receipt()::refund);
                    if(!core.creditWallet(preview.price()))return false;tx.addCompensation("living.point",()->core.debitWallet(preview.price()));}
            }
            CargoContainerInstance updated;
            if(preview.unloading()) {
                var placement = EnclosureCargoRelease.placement(level, preview.releases());
                placement.stage(tx);
                updated=asset.withLoad(CargoLoadMutation.remove(asset.load(),preview.amount()));
                tx.apply("living.asset", () -> repository.save(updated), () -> repository.save(asset));
                placement.receive(tx);
            } else {
                LivingTransferDurability.requireReady(level,preview.sources().stream().map(Mob::blockPosition).toList());
                var content=asset.load().content() instanceof LivingCargoLoad living?living.append(preview.individuals(),preview.definition(),asset.container()):
                    new LivingCargoLoad(preview.identity(),preview.individuals(),preview.definition().spaceUnits(),preview.definition().transport(),preview.chamber(),
                        cn.or15.cargoverse.cargo.transport.model.TransportSession.draft(preview.definition().transport().properties()));
                content=(LivingCargoLoad)cn.or15.cargoverse.cargo.transport.CargoTransportService.prepare(level,asset,content,
                    CargoDataReloadListener.INSTANCE.get().container(ResourceLocation.parse(asset.containerDefinitionId())).orElseThrow());
                updated=asset.withLoad(new CargoLoad(content,asset.hasCargo()?asset.load().affixState():new CompoundTag(),
                    Math.addExact(asset.load().acquisitionCost(),preview.price()),"active","",0));
                tx.apply("living.asset", () -> {
                    repository.save(updated);
                    repository.persistLivingTransfer();
                }, () -> {
                    repository.save(asset);
                    repository.persistLivingTransfer();
                });
            }
            if(!management)tx.apply("living.point_statistics",()->core.recordTrade(preview.price(),preview.unloading()?-preview.price():preview.price(),preview.amount()),core.tradeStatisticsCompensation());
            if(payment!=null)payment.receipt().complete();if(credit!=null)credit.receipt().complete();
            tx.commit();committed=true;
            if(!preview.unloading()) {
                var sourceChunks=preview.sources().stream().map(Mob::blockPosition).toList();
                for(var mob:preview.sources()) mob.discard();
                LivingTransferDurability.flush(level,sourceChunks);
            }
            core.refreshVaultStock();CargoPhysicalRefreshService.scheduleAfterTransaction(level,updated);return true;
        } catch(RuntimeException failure) {
            if(committed) {
                cn.or15.cargoverse.CargoVerseMod.LOGGER.error("Living transfer committed; derived cleanup will reconcile",failure);
                core.refreshVaultStock();return true;
            }
            core.refreshVaultStock();cn.or15.cargoverse.CargoVerseMod.LOGGER.error("Living transfer failed for {}",asset.containerId(),failure);return false;
        }
    }
    public static PlayerWarehouseTransferSnapshot warehousePreview(ServerLevel level,PlayerTradePointAuxiliaryBlockEntity terminal,boolean unloading,int index,int requested) {
        var core=cn.or15.cargoverse.playertrade.PlayerTradeContext.of(terminal);var area=terminal.operationArea();var asset=area==null?null:CargoTerminalDetectionService.detect(level,area.areaBounds());
        var choice=select(core,asset,unloading,index,true);var p=preview(level,null,core,asset,choice.identity(),unloading,requested,true);
        return new PlayerWarehouseTransferSnapshot(asset==null?"":asset.displayName(),p.key(),p.name(),choice.index(),choice.count(),p.stock(),Integer.MAX_VALUE,
            p.current(),p.capacity(),requested,unloading,asset!=null,area!=null&&p.allowed(),p.reason()!=null?p.reason():area==null?"area_incomplete":"",1);
    }
    public static boolean warehouseExecute(ServerPlayer player,PlayerTradePointAuxiliaryBlockEntity terminal) {
        return CargoTradeSerialExecutor.execute(player.serverLevel(),()-> {
            if(!terminal.requireWarehouseAccess(player)||!terminal.isWorldUiStructureValid()||terminal.operationArea()==null) return false;
            var level=player.serverLevel();var asset=CargoTerminalDetectionService.detect(level,terminal.operationArea().areaBounds());
            if(asset!=null&&!CargoTransferOrderService.availableForImmediateTransfer(level,asset.containerId()))return false;
            var choice=select(cn.or15.cargoverse.playertrade.PlayerTradeContext.of(terminal),asset,terminal.warehouseUnloading(),terminal.warehouseCargoIndex(),true);
            var p=preview(level,player,cn.or15.cargoverse.playertrade.PlayerTradeContext.of(terminal),asset,choice.identity(),terminal.warehouseUnloading(),(int)terminal.warehouseRequestedUnits(),true);
            if(!p.allowed()){player.displayClientMessage(Component.translatable("message.cargoverse.player_trade_point.reason."+p.reason()),true);return false;}
            return commit(level,player,cn.or15.cargoverse.playertrade.PlayerTradeContext.of(terminal),p,true);
        });
    }
    public static ContainerLoaderDisplaySnapshot loaderDisplay(ServerLevel level,cn.or15.cargoverse.playertrade.PlayerTradeContext core,CargoContainerInstance asset,int index,int requested) {
        var choice=select(core,asset,false,index,false);var p=preview(level,null,core,asset,choice.identity(),false,requested,false);
        var rules=p.definition()==null?null:p.definition().transport();
        return new ContainerLoaderDisplaySnapshot(asset==null?-1:asset.containerId(),asset==null?"":asset.displayName(),asset!=null&&asset.hasCargo()?asset.load().goodId():"none",
            p.current(),p.capacity(),asset==null?0:asset.totalMass(),1,p.identity()==null?"none":p.key(),p.name(),rules==null?"":rules.affixIdsRaw(),p.stock(),Integer.MAX_VALUE,
            rules==null?0:rules.unitMass(),p.price(),"VB",requested,p.mass(),"overload".equals(p.reason())).withKind(CargoKind.LIVING);
    }
    public static CargoUnloaderDisplaySnapshot unloaderDisplay(ServerLevel level,cn.or15.cargoverse.playertrade.PlayerTradeContext core,CargoContainerInstance asset,int requested) {
        var choice=select(core,asset,true,0,false);var p=preview(level,null,core,asset,choice.identity(),true,requested,false);
        return new CargoUnloaderDisplaySnapshot(asset==null?-1:asset.containerId(),asset==null?"":asset.displayName(),p.identity()==null?"none":p.key(),p.name(),p.current(),p.capacity(),1,0,p.price(),"VB",requested,p.allowed()).withKind(CargoKind.LIVING);
    }
    private LivingCargoService() {}
}
