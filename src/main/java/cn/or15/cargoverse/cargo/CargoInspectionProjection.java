package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.cargo.transport.model.*;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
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
            CargoOwnerNameResolver.resolve(level,asset.ownerId().toString()),"","",0,false,List.of(),List.of());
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
        if(load.content() instanceof cn.or15.cargoverse.cargo.entity.LivingCargoLoad living) {
            livingSummary=new CargoInspectionView.LivingSummary(living.amount(),living.usedSpace(),
                asset.container().capacityForForm(cn.or15.cargoverse.trade.CargoClass.LIVING),living.weakest().health());
        }
        if(load.content()!=null) {
            var s=load.content().session();
            long tick=level.getServer().overworld().getGameTime();
            for(var status:TransportPresentation.statuses(s,tick,asset.isActive())) {
                var factor=status.factor();
                var risk=status.risk();
                var gauge=risk==TransportEvaluator.Risk.PROTECTED?null:CargoInspectionGauges.create(s,factor,
                    risk!=TransportEvaluator.Risk.UNKNOWN,asset.peakImpactSpeed());
                if(factor==Factor.IMPACT)risk=Boolean.TRUE.equals(gauge.compliant())?TransportEvaluator.Risk.SAFE:TransportEvaluator.Risk.EXPOSED;
                String value=gauge==null
                    ? routeRequirement(s.rules().properties(),factor)
                    : number(gauge.current(),gauge.unit().isBlank()?"":" "+gauge.unit());
                rows.add(new CargoInspectionView.Entry(factor==Factor.IMPACT?"screen.cargoverse.cargo_pda.peak_impact":TransportPresentation.factorKey(factor),value,
                    TransportPresentation.riskKey(factor,risk),gauge));
            }
        }
        return new CargoInspectionView(asset.containerId(),asset.displayName(),cargoName(load),
            load.goodId(),quantity(load),CargoOwnerNameResolver.resolve(level,asset.ownerId().toString()),
            String.format(java.util.Locale.ROOT,"%,d VB",load.acquisitionCost()),CargoMassFormatter.format(asset.totalMass()),
            asset.transportLoss(),CargoInfoAccess.canClear(viewer.getUUID(),asset),abilities,rows,livingSummary);
    }
    private static String routeRequirement(TransportProperties properties,Factor factor) {
        if(factor!=Factor.PRESSURE || !properties.pressureUsesAltitude()) return "";
        var range=properties.pressure();
        if(range.min()==null) return "Y ≤ "+TransportPresentation.number(range.max());
        if(range.max()==null) return "Y ≥ "+TransportPresentation.number(range.min());
        return TransportPresentation.number(range.min())+" ≤ Y ≤ "+TransportPresentation.number(range.max());
    }
    private static String number(Double value,String unit) {return value==null?"---":TransportPresentation.number(value)+unit;}
    private static String cargoName(CargoLoad load) {return load.isQuarantined()?"???":load.displayName();}
    private static String quantity(CargoLoad load) {
        return load.content()==null?"0":cn.or15.cargoverse.cargo.content.CargoSelectors.quantity(load.goodId(),load.units());
    }
}
