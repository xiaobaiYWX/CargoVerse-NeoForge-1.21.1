package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.CargoUnloaderBlock;
import cn.or15.cargoverse.block.ContainerLoaderBlock;
import cn.or15.cargoverse.block.PlayerCargoTerminalBlock;
import cn.or15.cargoverse.blockentity.AutomaticCargoMachineBlockEntity;
import cn.or15.cargoverse.blockentity.CargoUnloaderBlockEntity;
import cn.or15.cargoverse.blockentity.ContainerLoaderBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.client.effect.animation.ModPartialModels;
import cn.or15.cargoverse.playertrade.PlayerCargoTerminalType;
import cn.or15.cargoverse.trade.visual.CargoDroneFlight;
import cn.or15.cargoverse.worldui.WorldUiSurfaceTransforms;
import cn.or15.cargoverse.worldui.terminal.CargoTradeTerminalGeometry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ModelEvent;

import java.util.Map;
import java.util.WeakHashMap;

/** Shared flight animation; station kind determines dock layout and carton branding. */
public final class TradeCargoDroneRenderer {
    private static final CargoDroneFlight COLLECTING_IDLE = new CargoDroneFlight(-1, Vec3.ZERO, true);
    private static final PartialModel BODY=ModPartialModels.block("trade_cargo_drone/body");
    private static final java.util.List<String> NATURAL_BOXES = java.util.List.of("box", "aui_box", "bds_box", "dmc_box", "hec_box", "hri_box", "rex_box", "spl_box", "vbs_box");
    private static final java.util.Map<String,PartialModel> NATURAL_BOX_MODELS = naturalBoxes();
    private static final PartialModel BOX=ModPartialModels.block("trade_cargo_drone/box");
    private static final PartialModel UNLOADER_BOX = ModPartialModels.block("automatic_cargo_unloader/box");
    private static final PartialModel LOADER_BOX = ModPartialModels.block("automatic_cargo_loader/box");
    private static final PartialModel[] ROTORS={part(0),part(1),part(2),part(3)};
    private static final double[][] CENTRES={{12.5,19,12.5},{12.5,19,3.5},{3.5,19,12.5},{3.5,19,3.5}};
    private static final double AIRFLOW_HEIGHT = (CENTRES[0][1] - 2) / 16;
    private static final Map<BlockEntity, DroneFlightEffects[]> ACTIVE_DRONES = new WeakHashMap<>();

    private enum Layout {
        NATURAL(1), PLAYER(2), SUPPLY(2), AUTOMATIC(1);

        private final int drones;

        Layout(int drones) { this.drones = drones; }

        Vec3 dock(BlockPos pos, Direction facing, boolean collecting, int index) {
            if (this == AUTOMATIC) {
                return WorldUiSurfaceTransforms.modelPointToWorld(pos, facing, new Vec3(-8, 2, 8));
            }
            Vec3 local = switch (this) {
                case SUPPLY -> new Vec3(.5 + index, .25, 1.5);
                case PLAYER -> new Vec3(collecting ? -.5 : 1.5, .25, index == 0 ? .5 : 1.4375);
                default -> new Vec3(collecting ? 1.5 : -.5, .25, 1.5);
            };
            return CargoTradeTerminalGeometry.facingPoint(local, facing).add(Vec3.atLowerCornerOf(pos));
        }

        CargoDroneFlight leg(CargoDroneFlight flight, Direction facing, boolean collecting, int index) {
            if (drones == 1 || flight.startedTick() < 0) return flight;
            double lane = index == 0 ? -.75 : .75;
            var side = facing.getClockWise();
            return new CargoDroneFlight(flight.startedTick(),
                flight.target().add(side.getStepX() * lane, 0, side.getStepZ() * lane), collecting)
                .delayed(index * CargoDroneFlight.COLLECTION_STAGGER_TICKS);
        }
    }

    private record Route(CargoDroneFlight flight, Layout layout, Direction facing, boolean collecting) {
        boolean pendingOrPlaying(long now) {
            return flight.playing(Math.max(now, flight.startedTick()), layout.drones);
        }
    }

    /** Bake the same partials that the drone renderer uses at runtime. */
    public static void registerModels(ModelEvent.RegisterAdditional event) {
        event.register(ModelResourceLocation.standalone(BODY.modelLocation()));
        event.register(ModelResourceLocation.standalone(BOX.modelLocation()));
        event.register(ModelResourceLocation.standalone(LOADER_BOX.modelLocation()));
        event.register(ModelResourceLocation.standalone(UNLOADER_BOX.modelLocation()));
        for (PartialModel model : NATURAL_BOX_MODELS.values()) {
            event.register(ModelResourceLocation.standalone(model.modelLocation()));
        }
        for (PartialModel rotor : ROTORS) {
            event.register(ModelResourceLocation.standalone(rotor.modelLocation()));
        }
    }
    private static java.util.Map<String,PartialModel> naturalBoxes() {
        var boxes = new java.util.HashMap<String,PartialModel>();
        for (String name : NATURAL_BOXES) boxes.put("cargoverse:"+name.replace("_box", ""),
            ModPartialModels.block("trade_cargo_drone/box/"+name));
        return java.util.Map.copyOf(boxes);
    }
    private static PartialModel part(int i) {return ModPartialModels.block("trade_cargo_drone/rotor_"+i);}

    public static void render(BlockPos pos, Direction facing, boolean collecting, boolean playerTerminal, String manufacturer, CargoDroneFlight flight,
                              double now, BlockState state, PoseStack poses, MultiBufferSource buffers, int light) {
        Vec3 origin=Vec3.atLowerCornerOf(pos);
        PartialModel carton = playerTerminal ? BOX : NATURAL_BOX_MODELS.getOrDefault(manufacturer,NATURAL_BOX_MODELS.get("cargoverse:box"));
        var layout = playerTerminal ? Layout.PLAYER : Layout.NATURAL;
        for (int drone = 0; drone < layout.drones; drone++) {
            // The 14px carton sinks 12px into the 16px desk, leaving its top 2px visible.
            // Body and carton share this origin so the parked gripper never floats above it.
            var dock = layout.dock(pos, facing, collecting, drone);
            var leg = layout.leg(flight, facing, collecting, drone);
            renderDrone(origin,dock,facing.toYRot(),collecting,leg,now,state,poses,buffers,light,carton);
        }
    }

    public static void renderSupply(BlockPos pos, Direction facing, String manufacturer, CargoDroneFlight flight,
                                    double now, BlockState state, PoseStack poses, MultiBufferSource buffers, int light) {
        var origin = Vec3.atLowerCornerOf(pos);
        var carton = NATURAL_BOX_MODELS.getOrDefault(manufacturer, NATURAL_BOX_MODELS.get("cargoverse:box"));
        for (int drone = 0; drone < 2; drone++) {
            var dock = Layout.SUPPLY.dock(pos, facing, true, drone);
            var leg = Layout.SUPPLY.leg(flight, facing, true, drone);
            renderDrone(origin, dock, facing.toYRot(), true, leg, now, state, poses, buffers, light, carton);
        }
    }

    public static void renderAutomatic(BlockPos pos, Direction facing, boolean loading, CargoDroneFlight flight, double now,
                                       BlockState state, PoseStack poses, MultiBufferSource buffers, int light) {
        var origin = Vec3.atLowerCornerOf(pos);
        var dock = Layout.AUTOMATIC.dock(pos, facing, false, 0);
        renderDrone(origin, dock, 180 - facing.toYRot(), false, flight, now, state, poses, buffers, light,
            loading ? LOADER_BOX : UNLOADER_BOX);
    }

    private static void renderDrone(Vec3 origin,Vec3 dock,float parkedYaw,boolean collecting,CargoDroneFlight flight,
                                    double now,BlockState state,PoseStack poses,MultiBufferSource buffers,int light,PartialModel carton) {
        if (!flight.active(now)) flight = collecting ? COLLECTING_IDLE : CargoDroneFlight.IDLE;
        var sample = flight.sample(dock, now);
        double yaw = parkedYaw;
        if (sample.flying()) {
            var direction = flight.positionAt(dock, now + .05).subtract(sample.drone());
            if (direction.horizontalDistanceSqr() > 1e-8) {
                yaw = Math.toDegrees(Math.atan2(direction.x, direction.z));
            }
        }
        poses.pushPose();
        var offset=sample.drone().subtract(origin);
        poses.translate(offset.x,offset.y,offset.z);
        poses.mulPose(Axis.YP.rotationDegrees((float)yaw));
        poses.translate(-.5,0,-.5);
        draw(BODY,state,poses,buffers,light);
        for(int i=0;i<4;i++) {
            poses.pushPose();var c=CENTRES[i];
            poses.translate(c[0]/16,c[1]/16,c[2]/16);
            poses.mulPose(Axis.YP.rotationDegrees(sample.flying()?(float)((now*65*(i%2==0?1:-1))%360):0));
            poses.translate(-c[0]/16,-c[1]/16,-c[2]/16);
            draw(ROTORS[i],state,poses,buffers,light);poses.popPose();
        }
        poses.popPose();
        if(sample.boxVisible())box(sample.box().subtract(origin),yaw,state,poses,buffers,light,carton);
    }

    /** The synced flight receipt drives effects even when the terminal has yet to enter view. */
    public static void trackFlight(BlockEntity owner) {
        var route = route(owner);
        if (route.pendingOrPlaying(owner.getLevel().getGameTime())) {
            ACTIVE_DRONES.computeIfAbsent(owner, ignored -> {
                var effects = new DroneFlightEffects[route.layout.drones];
                for (int i = 0; i < effects.length; i++) effects[i] = new DroneFlightEffects();
                return effects;
            });
        }
    }

    public static void tickDroneEffects(Minecraft minecraft) {
        var level = minecraft.level;
        if (minecraft.isPaused() && level != null) return;
        var entries = ACTIVE_DRONES.entrySet().iterator();
        while (entries.hasNext()) {
            var entry = entries.next();
            var owner = entry.getKey();
            var effects = entry.getValue();
            var route = level != null && owner.getLevel() == level && !owner.isRemoved() ? route(owner) : null;
            if (route == null || !route.pendingOrPlaying(level.getGameTime())) {
                for (var drone : effects) drone.stop(minecraft);
                entries.remove();
                continue;
            }
            long now = level.getGameTime();
            for (int i = 0; i < effects.length; i++) {
                var leg = route.layout.leg(route.flight, route.facing, route.collecting, i);
                if (leg.active(now)) {
                    var dock = route.layout.dock(owner.getBlockPos(), route.facing, route.collecting, i);
                    var position = leg.positionAt(dock, now);
                    effects[i].tick(minecraft, level, owner, position, AIRFLOW_HEIGHT, 1, i);
                } else effects[i].stop(minecraft);
            }
        }
    }

    private static Route route(BlockEntity owner) {
        var state = owner.getBlockState();
        return switch (owner) {
            case AutomaticCargoMachineBlockEntity machine ->
                new Route(machine.flight(), Layout.AUTOMATIC, machine.facing(), false);
            case CargoUnloaderBlockEntity unloader ->
                new Route(unloader.transferFlight(), unloader.isSupply() ? Layout.SUPPLY : Layout.NATURAL,
                    state.getValue(CargoUnloaderBlock.FACING), true);
            case ContainerLoaderBlockEntity loader ->
                new Route(loader.transferFlight(), Layout.NATURAL, state.getValue(ContainerLoaderBlock.FACING), false);
            case PlayerCargoTerminalBlockEntity terminal ->
                new Route(terminal.transferFlight(), Layout.PLAYER, state.getValue(PlayerCargoTerminalBlock.FACING),
                    terminal.terminalType() == PlayerCargoTerminalType.UNLOADER);
            default -> throw new IllegalArgumentException("Unsupported drone terminal: " + owner.getType());
        };
    }

    private static void box(Vec3 point,double yaw,BlockState state,PoseStack poses,MultiBufferSource buffers,int light,PartialModel carton) {
        poses.pushPose();poses.translate(point.x,point.y,point.z);
        poses.mulPose(Axis.YP.rotationDegrees((float)yaw));poses.translate(-.5,0,-.5);
        draw(carton,state,poses,buffers,light);poses.popPose();
    }
    private static void draw(PartialModel model,BlockState state,PoseStack poses,MultiBufferSource buffers,int light) {
        CachedBuffers.partial(model,state).light(light).renderInto(poses,buffers.getBuffer(RenderType.cutout()));
    }
    public static AABB bounds(BlockPos pos,CargoDroneFlight flight,double now,int droneCount) {
        var base=new AABB(pos).inflate(3);
        return flight.playing(now,droneCount)?base.minmax(new AABB(flight.target(),flight.target()).inflate(3))
            .expandTowards(0,Math.max(2,flight.target().y-pos.getY()+3),0):base;
    }
    private TradeCargoDroneRenderer() {}
}
