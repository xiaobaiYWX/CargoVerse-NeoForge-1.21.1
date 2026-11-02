package cn.or15.cargoverse.cargo.entity;

import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.content.*;
import cn.or15.cargoverse.cargo.transport.ItemTransportSnapshot;
import cn.or15.cargoverse.cargo.transport.model.TransportSession;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;

/** Immutable append-order stack; withdrawals always remove the most recently loaded individuals. */
public record LivingCargoLoad(LivingCargoIdentity identity,List<LivingCargoEntity> entities,int spacePerEntity,
                              ItemTransportSnapshot transport,LivingChamber chamber,TransportSession session) implements CargoContent {
    public LivingCargoLoad {
        entities=List.copyOf(entities);
        if(entities.isEmpty() || spacePerEntity<1 || (long)entities.size()*spacePerEntity>Integer.MAX_VALUE
            ||transport.cargoClass()!=cn.or15.cargoverse.trade.CargoClass.LIVING
            ||!transport.properties().equals(session.rules().properties())) throw new IllegalArgumentException("Invalid living cargo");
        var ids=new HashSet<UUID>();long bytes=0;
        for(var entity:entities) {
            if(!ids.add(entity.uuid())||!entity.data().getString("id").equals(identity.entityType().toString())
                ||!chamber.accepts(entity,chamber.environment())) throw new IllegalArgumentException("Invalid or duplicate individual");
            bytes+=entity.storedSize();
        }
        if(bytes>chamber.maxTotalBytes()) throw new IllegalArgumentException("Living payload exceeds total data limit");
    }
    public int amount() { return entities.size(); }
    public int usedSpace() { return Math.multiplyExact(amount(),spacePerEntity); }
    public CargoMeasure measure() { return CargoMeasure.ENTITIES; }
    public double cargoMass() { return measure().massFor(amount(),transport.unitMass()); }
    public String displayName() { return BuiltInRegistries.ENTITY_TYPE.get(identity.entityType()).getDescription().getString(); }
    /** Generic quantity displays are in mob; the frozen spatial denominator determines this species' maximum count. */
    public int capacityIn(CargoContainerSnapshot container) { return container.capacityForForm(cn.or15.cargoverse.trade.CargoClass.LIVING)/spacePerEntity; }
    public LivingCargoLoad withSession(TransportSession value) { return new LivingCargoLoad(identity,entities,spacePerEntity,transport,chamber,value); }
    public LivingCargoLoad removeAmount(int count) {
        if(count<1||count>amount()) throw new IllegalArgumentException("Invalid living withdrawal");
        return count==amount()?null:new LivingCargoLoad(identity,entities.subList(0,amount()-count),spacePerEntity,transport,chamber,session);
    }
    public List<LivingCargoEntity> last(int count) {
        if(count<1||count>amount()) throw new IllegalArgumentException("Invalid living withdrawal");
        var result=new ArrayList<>(entities.subList(amount()-count,amount()));Collections.reverse(result);return List.copyOf(result);
    }
    public LivingCargoLoad append(List<LivingCargoEntity> added,EntityPropertyDefinition definition,CargoContainerSnapshot container) {
        if(!transport.equals(definition.transport())||spacePerEntity!=definition.spaceUnits()||!chamber.environment().equals(definition.environment()))
            throw new IllegalArgumentException("Living transport changed");
        var all=new ArrayList<>(entities);all.addAll(added);
        var result=new LivingCargoLoad(identity,all,spacePerEntity,transport,chamber,session);
        if(result.amount()>result.capacityIn(container)) throw new IllegalArgumentException("Living chamber full");return result;
    }
    public LivingCargoEntity weakest() { return entities.stream().min(Comparator.comparingDouble(LivingCargoEntity::health)).orElseThrow(); }
    public LivingCargoLoad damageAll(float damage) {
        if(!Float.isFinite(damage)||damage<0) throw new IllegalArgumentException("Invalid transport damage");
        if(damage==0) return this;
        var alive=entities.stream().map(e->e.damage(damage)).filter(Objects::nonNull).toList();
        return alive.isEmpty()?null:new LivingCargoLoad(identity,alive,spacePerEntity,transport,chamber,session);
    }
}
