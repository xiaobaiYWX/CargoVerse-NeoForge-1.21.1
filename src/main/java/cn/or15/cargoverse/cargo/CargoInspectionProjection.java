package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.cargo.transport.model.*;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.network.CargoInfoResponsePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import java.util.ArrayList;
import java.util.List;
import static cn.or15.cargoverse.cargo.transport.model.TransportState.Factor;

/** Uses recent evaluator readings only: viewing a PDA never samples the world again. */
public final class CargoInspectionProjection {
    private CargoInspectionProjection() { }
    public static CargoInspectionView create(ServerLevel level, ServerPlayer viewer, CargoContainerInstance original) {
        var asset=cn.or15.cargoverse.cargo.transport.CargoTransportService.presentation(level,original);
        var load=asset.load(); var rows=new ArrayList<CargoInspectionView.Entry>();
        var abilities=new ArrayList<CargoInspectionView.Entry>();
        TransportCapabilities equipment=load.content()!=null?load.content().session().rules().capabilities():
            CargoDataReloadListener.INSTANCE.get().container(ResourceLocation.tryParse(asset.containerDefinitionId()))
                .map(d->d.transportCapabilities()).orElse(TransportCapabilities.NONE);
        if(equipment.declarations()!=null) {
            for(var entry:equipment.declarations().entries()) {
                if(entry.parameters() instanceof TransportTypes.Level grade && grade.value()==0) continue;
                var line=TransportTypes.explanation(entry,"");
                abilities.add(new CargoInspectionView.Entry(entry.type().id(),
                    CargoInfoResponsePacket.tr(line.key(),line.arguments().toArray()),TransportLabels.ability(entry)));
            }
        } else {
            var lines=TransportPresentation.capabilities(equipment);
            var icons=TransportLabels.capabilities(equipment,true);
            String[] ids={"containment","sealing","cushioning","vacuum_insulation","thermal_control","light_blocking","pressure_resistance"};
            int[] levels={equipment.containmentLevel(),equipment.sealingLevel(),equipment.cushioningLevel(),equipment.insulationLevel(),
                equipment.thermalControlLevel(),equipment.lightBlockingLevel(),equipment.pressureResistanceLevel()};
            for(int i=0;i<levels.length;i++) if(levels[i]>0) {
                var line=lines.get(i); abilities.add(new CargoInspectionView.Entry(ids[i],CargoInfoResponsePacket.tr(line.key(),line.arguments().toArray()),
                    icons.get(i)));
            }
        }
        if(load.content()!=null) {
            var s=load.content().session(); var inside=s.state().interior();
            long tick=level.getServer().overworld().getGameTime();
            for(var status:TransportPresentation.statuses(s,tick,asset.isActive())) {
                var factor=status.factor();
                boolean known=status.risk()!=TransportEvaluator.Risk.UNKNOWN;
                String value=switch(factor) {
                    case TEMPERATURE,TEMPERATURE_LOWER,TEMPERATURE_UPPER -> number(known?inside.temperature():null," TU");
                    case PRESSURE -> number(known&&inside.pressure()!=null?inside.pressure()*100:null," %");
                    case HUMIDITY -> number(known?inside.humidity():null," %");
                    case LIGHT,LIGHT_LOWER -> known&&inside.light()!=null?inside.light().toString():"---";
                    case TILT -> number(known?inside.structure().tiltDegrees():null,"°");
                    case IMPACT -> number(known?inside.structure().velocityChange():null," m/s");
                    case AGING -> known?TransportPresentation.number(Math.max(0,s.rules().properties().aging().budgetTicks()-s.state().effectiveAgeTicks())/20)+" s":"---";
                    case SEALING -> Integer.toString(equipment.sealingLevel());
                    case CONTAINMENT -> Integer.toString(equipment.containmentLevel());
                    default -> "---";
                };
                var risk=status.risk();
                if(factor==Factor.AGING&&known)risk=s.state().effectiveAgeTicks()<s.rules().properties().aging().budgetTicks()
                    ?TransportEvaluator.Risk.SAFE:TransportEvaluator.Risk.LOSS;
                rows.add(new CargoInspectionView.Entry(TransportPresentation.factorKey(factor),value,
                    TransportPresentation.riskKey(factor,risk)));
            }
        }
        String quantity=load.content()==null?"0":cn.or15.cargoverse.cargo.content.CargoSelectors.quantity(load.goodId(),load.units());
        return new CargoInspectionView(asset.containerId(),asset.displayName(),load.isQuarantined()?"???":load.displayName(),
            load.goodId(),quantity,CargoOwnerNameResolver.resolve(level,asset.ownerId().toString()),
            String.format(java.util.Locale.ROOT,"%,d VB",load.acquisitionCost()),CargoMassFormatter.format(asset.totalMass()),
            asset.transportLoss(),viewer.getUUID().equals(asset.ownerId())&&asset.hasCargo()&&!load.isQuarantined(),abilities,rows);
    }
    private static String number(Double value,String unit) {return value==null?"---":TransportPresentation.number(value)+unit;}
}
