package cn.or15.cargoverse.cargo;

import net.minecraft.network.chat.Component;
import cn.or15.cargoverse.cargo.content.CargoKind;
import cn.or15.cargoverse.cargo.entity.LivingCargoLoad;
import cn.or15.cargoverse.cargo.transport.model.*;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.trade.CargoClass;
import cn.or15.cargoverse.trade.CargoLoadingRules;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import java.util.ArrayList;
import java.util.List;
import static cn.or15.cargoverse.cargo.transport.model.TransportState.Factor;

/** Uses recent evaluator readings and committed history only; no sampling or live impact merge. */
public final class CargoInspectionProjection {
    private CargoInspectionProjection() { }
    static CargoInspectionView summary(ServerLevel level,CargoContainerInstance asset) {
        return new CargoInspectionView(asset.containerId(),asset.displayName(),cargoName(asset.load()),asset.load().goodId(),quantity(asset.load()),
            CargoOwnerNameResolver.resolve(level,asset.ownerId().toString()),null,"",0,false,List.of(),List.of());
    }
    public static CargoInspectionView create(ServerLevel level, ServerPlayer viewer, CargoContainerInstance asset) {
        var load=asset.load(); var rows=new ArrayList<CargoInspectionView.Entry>();
        var abilities=new ArrayList<CargoInspectionView.Entry>();
        TransportCapabilities equipment=load.content()!=null?load.content().session().rules().capabilities():
            CargoDataReloadListener.INSTANCE.get().container(ResourceLocation.tryParse(asset.containerDefinitionId()))
                .map(d->d.transportCapabilities()).orElse(TransportCapabilities.NONE);
        if(equipment.declarations()!=null) {
            for(var entry:equipment.declarations().entries()) {
                if(entry.parameters() instanceof TransportTypes.Level grade && grade.value()==0) continue;
                var line=TransportLabels.iconName(TransportLabels.ability(entry));
                abilities.add(CargoInspectionView.Entry.ability(entry.type().id(),line.key(),line.arguments(),TransportLabels.ability(entry)));
            }
        } else {
            var icons=TransportLabels.capabilities(equipment,true);
            String[] ids={"containment","sealing","cushioning","vacuum_insulation","thermal_control","light_blocking"};
            int[] levels={equipment.containmentLevel(),equipment.sealingLevel(),equipment.cushioningLevel(),equipment.insulationLevel(),
                equipment.thermalControlLevel(),equipment.lightBlockingLevel()};
            for(int i=0;i<levels.length;i++) if(levels[i]>0) {
                var line=TransportLabels.iconName(icons.get(i)); abilities.add(CargoInspectionView.Entry.ability(ids[i],line.key(),line.arguments(),icons.get(i)));
            }
        }
        CargoInspectionView.LivingSummary livingSummary=null;
        if(load.content() instanceof LivingCargoLoad living) {
            livingSummary=new CargoInspectionView.LivingSummary(living.amount(),living.usedSpace(),
                asset.container().capacityForForm(CargoClass.LIVING),living.weakest().health());
        }
        if(load.content()!=null) {
            var s=load.content().session();
            long tick=level.getServer().overworld().getGameTime();
            boolean active=asset.isActive();
            var observation=CargoInspectionGauges.recentObservation(s,tick,active);
            for(var status:TransportPresentation.statuses(s,tick,active)) {
                var factor=status.factor();
                var risk=status.risk();
                var gauge=CargoInspectionGauges.create(s,factor,risk!=TransportEvaluator.Risk.UNKNOWN,
                    asset.lastDamagingImpactSpeed(),level,observation);
                String state=TransportPresentation.riskKey(risk);
                if(factor==Factor.IMPACT)state=gauge.current()==null?"screen.cargoverse.cargo_pda.impact_none"
                    :TransportPresentation.riskKey(TransportEvaluator.Risk.EXPOSED);
                String value=gauge.current()==null||gauge.graded()||gauge.kind()==CargoInspectionGauge.Kind.HUMIDITY
                    ?"":TransportPresentation.number(gauge.current())
                    +(gauge.unit().isBlank()?"":" "+gauge.unit());
                rows.add(new CargoInspectionView.Entry(readingLabel(s.rules().properties(),factor),value,state,gauge));
            }
        }
        return new CargoInspectionView(asset.containerId(),asset.displayName(),cargoName(load),
            load.goodId(),quantity(load),CargoOwnerNameResolver.resolve(level,asset.ownerId().toString()),
            remainingSpace(asset),CargoMassFormatter.format(asset.totalMass()),
            asset.transportLoss(),CargoInfoAccess.canClear(viewer.getUUID(),asset),abilities,rows,livingSummary);
    }
    static CargoInspectionView.RemainingSpace remainingSpace(CargoContainerInstance asset) {
        var load = asset.load();
        if (load.isQuarantined()) return null;

        var container = asset.container();
        var content = load.content();
        CargoKind kind;
        if (content != null) {
            kind = content.kind();
        } else {
            var allowed = container.allowedCargoClasses();
            if (allowed.size() != 1 || !CargoClass.from(allowed.getFirst()).current()) return null;
            kind = CargoKind.require(allowed.getFirst());
        }
        int used = content instanceof LivingCargoLoad living ? living.usedSpace() : load.units();
        int remaining = CargoLoadingRules.remainingCapacity(container.capacityForForm(kind.form()), used);
        return new CargoInspectionView.RemainingSpace(kind, remaining);
    }
    private static String readingLabel(TransportProperties properties,Factor factor) {
        String property=switch(factor) {
            case CONTAINMENT -> "powder";
            case SEALING -> "volatile";
            case IMPACT -> "fragile";
            case TILT -> "keep_upright";
            case HUMIDITY -> "keep_dry";
            case WATER -> "water_sensitive";
            case TEMPERATURE -> legacyTemperatureLabel(properties.temperature());
            case TEMPERATURE_LOWER -> "cold_sensitive";
            case TEMPERATURE_UPPER -> "heat_sensitive";
            case LIGHT -> "light_sensitive";
            case LIGHT_LOWER -> "requires_light";
            case FROZEN_EXPOSURE -> "frozen_transport";
            case WARM_EXPOSURE,AGING -> "warm_transport";
            case PRESSURE -> "pressure_sensitive";
        };
        return TransportPresentation.PREFIX+"property."+property;
    }
    private static String legacyTemperatureLabel(TransportProperties.Range range) {
        return range.min()==null?"heat_sensitive":range.max()==null?"cold_sensitive":"temperature_sensitive";
    }
    private static Component cargoName(CargoLoad load) {return load.isQuarantined()?Component.literal("???"):load.displayName();}
    private static String quantity(CargoLoad load) {
        return load.content()==null?"0":cn.or15.cargoverse.cargo.content.CargoSelectors.quantity(load.goodId(),load.units());
    }
}
