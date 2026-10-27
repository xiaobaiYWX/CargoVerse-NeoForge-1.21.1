package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.network.CargoInfoResponsePacket;
import cn.or15.cargoverse.cargo.transport.model.TransportEvaluator;
import cn.or15.cargoverse.cargo.transport.model.TransportPresentation;
import cn.or15.cargoverse.cargo.transport.model.TransportState.Factor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

public final class CargoInfoService {
    private CargoInfoService() {
    }

    public static void sendForBlock(ServerLevel level, ServerPlayer player, BlockPos pos, boolean showNotFound) {
        CargoContainerInstance instance = CargoInstanceRepository.get(level).findAt(pos);
        if (instance == null || instance.physical() == null) {
            if (showNotFound) {
                PacketDistributor.sendToPlayer(player, new CargoInfoResponsePacket(true, List.of(
                    CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.not_found"),
                    CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.not_found_hint")
                )));
            } else {
                PacketDistributor.sendToPlayer(player, CargoInfoResponsePacket.empty());
            }
            return;
        }

        PacketDistributor.sendToPlayer(player, new CargoInfoResponsePacket(true, buildInfoLines(level, instance)));
    }

    public static List<String> buildInfoLines(ServerLevel level, CargoContainerInstance instance) {
        instance=cn.or15.cargoverse.cargo.transport.CargoTransportService.presentation(level,instance);
        List<String> lines = new ArrayList<>();
        CargoDisplayInfo info = CargoDisplayInfo.fromInstance(instance);

        lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.name", info.title()));
        lines.add(instance.load().isQuarantined()
            ? CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.quarantined")
            : info.hasCargo()
            ? CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.cargo", info.cargoName(), cn.or15.cargoverse.cargo.content.CargoSelectors.quantity(instance.load().goodId(), info.cargoUnits()))
            : CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.empty_cargo"));
        lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.purchase_price", info.purchasePrice()));
        lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.weight", CargoMassFormatter.format(info.mass())));
        lines.add("");
        if(instance.load().content()!=null) appendTransport(lines,instance,info,
            level==null?-1:level.getServer().overworld().getGameTime());
        lines.add("");
        lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.owner", CargoOwnerNameResolver.resolve(level, info.ownerId())));
        return lines;
    }

    /** Only frozen rules and recent evaluator output; no second simulation or world sampling for the HUD. */
    private static void appendTransport(List<String> lines,CargoContainerInstance asset,CargoDisplayInfo info,long tick) {
        var session=asset.load().content().session();
        lines.add(CargoInfoResponsePacket.trList("transport.cargoverse.hud.properties",
            info.traitNameKeys().isEmpty()?List.of("transport.cargoverse.property.none"):info.traitNameKeys()));
        lines.add(CargoInfoResponsePacket.tr("transport.cargoverse.hud.design"));
        for(var line:TransportPresentation.capabilities(session.rules().capabilities()))
            lines.add(CargoInfoResponsePacket.tr(line.key(),line.arguments().toArray()));
        for(var status:TransportPresentation.statuses(session,tick,asset.isActive()))
            lines.add(CargoInfoResponsePacket.tr("transport.cargoverse.hud.status",
                CargoInfoResponsePacket.argKey(TransportPresentation.factorKey(status.factor())),
                CargoInfoResponsePacket.argKey(TransportPresentation.riskKey(status.factor(),status.risk())),
                status.risk()==TransportEvaluator.Risk.UNKNOWN?"---":status.lostAmount()+" "+asset.load().content().kind().unit()));
        var state=session.state();
        for(var line:TransportPresentation.mechanicalReadings(session,tick,asset.isActive()))
            lines.add(CargoInfoResponsePacket.tr(line.key(),line.arguments().toArray()));
        if(session.rules().properties().needsTemperature()) {
            var factor=session.rules().properties().temperature()!=null?Factor.TEMPERATURE:Factor.AGING;
            var reading=asset.isActive()?session.report().current(factor,tick):null;
            boolean known=reading!=null && reading.risk()!=TransportEvaluator.Risk.UNKNOWN;
            lines.add(CargoInfoResponsePacket.tr("transport.cargoverse.hud.temperature",
                known && state.interior().temperature()!=null?TransportPresentation.number(state.interior().temperature()):"---",
                CargoInfoResponsePacket.argKey("transport.cargoverse.mode."+session.settings().mode().name().toLowerCase(java.util.Locale.ROOT)),
                TransportPresentation.number(session.settings().target())));
        }
        if(session.rules().needsPressure()) {
            var reading=asset.isActive()?session.report().current(Factor.PRESSURE,tick):null;
            boolean known=reading!=null && reading.risk()!=TransportEvaluator.Risk.UNKNOWN;
            lines.add(CargoInfoResponsePacket.tr("transport.cargoverse.hud.pressure",
                known && state.interior().pressure()!=null?TransportPresentation.number(state.interior().pressure()*100):"---",
                CargoInfoResponsePacket.argKey(!known?"transport.cargoverse.risk.unknown":state.pressureReleasing()
                    ?"transport.cargoverse.pressure.releasing":"transport.cargoverse.pressure.closed")));
        }
        if(session.rules().properties().aging()!=null)
            lines.add(CargoInfoResponsePacket.tr("transport.cargoverse.hud.aging_budget",
                TransportPresentation.number(Math.max(0,session.rules().properties().aging().budgetTicks()-state.effectiveAgeTicks())/20)));
    }

}

