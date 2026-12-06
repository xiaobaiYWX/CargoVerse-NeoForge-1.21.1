package cn.or15.cargoverse.client.ponder;

import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.playertrade.PlayerTradePointReadiness;
import cn.or15.cargoverse.registry.ModItems;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

final class NavigationTowerScene {
    private static final BlockPos TOWER = new BlockPos(0, 1, 7);
    private static final BlockPos CORE = new BlockPos(4, 1, 3);
    private static final BlockPos SALES = new BlockPos(7, 1, 3);
    private static final BlockPos ACQUISITION = new BlockPos(1, 1, 3);
    private static final Vec3 CENTER_OFFSET = new Vec3(4, 0, -3);
    private static final UUID STATION = new UUID(0, 1);
    private static final UUID OWNER = new UUID(0, 2);

    private NavigationTowerScene() {}

    static void build(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title(CargoVersePonderPlugin.NAVIGATION_TOWER_SCENE, "Using a Navigation Tower");
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(.67F);
        scene.setSceneOffsetY(-.4F);
        scene.removeShadow();
        scene.addInstruction(ponder -> ponder.getTransform().yRotation.startWithValue(-27));
        PlayerTradePonderPlayback.begin(scene);

        var select = util.select();
        var towerSection = select.fromTo(0, 1, 6, 0, 3, 8);
        var coreSection = select.fromTo(3, 1, 3, 5, 2, 4);
        var buySection = select.fromTo(0, 1, 2, 2, 2, 3);
        var sellSection = select.fromTo(6, 1, 2, 8, 2, 3);
        var supply = select.fromTo(3, 1, 0, 4, 2, 0).add(select.fromTo(3, 1, 1, 5, 1, 2));
        Vec3 rotor = Vec3.atBottomCenterOf(TOWER).add(0, 2.8, -1);
        Vec3 console = Vec3.atBottomCenterOf(TOWER).add(.5, 1.05, 0);
        Vec3 corePoint = util.vector().topOf(CORE.above());
        var handbook = ModItems.PLAYER_SHIPPING_PROFILE.get().getDefaultInstance();
        var cash = ModItems.VOID_SETTLEMENT_UNIT.get().getDefaultInstance();
        String stationName = Component.translatableWithFallback("cargoverse.ponder.navigation_tower.example_station",
            "Sunwind Harbor").getString();

        scene.showBasePlate();
        scene.idle(12);
        var tower = scene.world().showIndependentSection(towerSection, Direction.DOWN);
        scene.world().moveSection(tower, CENTER_OFFSET, 0);
        scene.idle(14);
        caption(scene, 74, rotor.add(CENTER_OFFSET),
            "A navigation tower broadcasts your trading post so other players can find it on the trade map.");
        scene.idle(87);

        scene.world().moveSection(tower, CENTER_OFFSET.reverse(), 28);
        scene.idle(31);
        scene.world().showSection(coreSection, Direction.DOWN);
        scene.world().modifyBlockEntityNBT(select.position(CORE), PlayerTradePointBlockEntity.class, tag -> {
            tag.putUUID("TradePointId", STATION);
            tag.putUUID("OwnerId", OWNER);
            tag.putString("OwnerDisplayName", "Alex");
            tag.putString("TradePointDisplayName", stationName);
            tag.put("SettlementUnit", cash.save(scene.world().getHolderLookupProvider()));
            tag.putInt("ReadinessMask", PlayerTradePointReadiness.SETTLEMENT_UNIT.bit());
            tag.putLong("UiRevision", tag.getLong("UiRevision") + 1);
        });
        scene.overlay().showControls(corePoint, Pointing.DOWN, 33).withItem(cash);
        caption(scene, 80, corePoint,
            "First claim a nearby player trading post by inserting a Void Settlement Unit into its core.");
        scene.idle(96);

        scene.overlay().showControls(console, Pointing.DOWN, 32).rightClick();
        caption(scene, 86, console,
            "Right-click the tower to open its settings, then select a claimed trading post that you can manage.");
        scene.idle(34);
        scene.world().modifyBlockEntityNBT(select.position(TOWER), PlayerTradePointAuxiliaryBlockEntity.class, tag -> {
            tag.putUUID("TradePointId", STATION);
            tag.putUUID("OwnerId", OWNER);
            tag.putString("OwnerName", "Alex");
            tag.putString("BeaconBroadcastName", stationName);
            tag.putLong("UiRevision", tag.getLong("UiRevision") + 1);
        });
        PlayerTradePonderPlayback.startBeaconBroadcast(scene);
        updateReadiness(scene, util, PlayerTradePointReadiness.BEACON.bit());
        scene.overlay().showLine(PonderPalette.GREEN, console, corePoint, 49);
        scene.effects().indicateSuccess(TOWER);
        scene.idle(68);

        scene.overlay().showControls(console, Pointing.DOWN, 41).withItem(handbook);
        caption(scene, 88, rotor,
            "When the rotor starts spinning, the tower is broadcasting. The trading post now appears on the trade map.");
        scene.idle(104);

        scene.world().showSection(sellSection, Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(buySection, Direction.DOWN);
        scene.world().showSection(supply, Direction.DOWN);
        for (BlockPos terminal : List.of(SALES, ACQUISITION)) {
            scene.world().modifyBlockEntityNBT(select.position(terminal), PlayerCargoTerminalBlockEntity.class, tag -> {
                tag.putUUID("TradePointId", STATION);
                tag.putUUID("OwnerId", OWNER);
            });
        }
        updateReadiness(scene, util, PlayerTradePointReadiness.LOADER.bit()
            | PlayerTradePointReadiness.UNLOADER.bit() | PlayerTradePointReadiness.STORAGE.bit());
        scene.overlay().showControls(util.vector().topOf(SALES.above()), Pointing.DOWN, 47)
            .withItem(Items.IRON_INGOT.getDefaultInstance());
        scene.overlay().showControls(util.vector().topOf(ACQUISITION.above()), Pointing.DOWN, 47)
            .withItem(Items.COPPER_INGOT.getDefaultInstance());
        caption(scene, 98, corePoint,
            "Goods configured for sale or purchase at the trading post also appear on its trade map information card.");
        scene.idle(116);

        var compass = Items.COMPASS.getDefaultInstance();
        var calibrated = compass.copy();
        calibrated.set(DataComponents.LODESTONE_TRACKER,
            new LodestoneTracker(Optional.of(GlobalPos.of(scene.getScene().getWorld().dimension(), TOWER)), false));
        scene.overlay().showControls(console, Pointing.DOWN, 27).rightClick().withItem(compass);
        caption(scene, 99, console,
            "Hold a regular compass and right-click the tower. The calibrated compass points to this tower's fixed location.");
        scene.idle(34);
        scene.overlay().showControls(console, Pointing.DOWN, 54).withItem(calibrated);
        scene.effects().indicateSuccess(TOWER);
        scene.idle(71);
        scene.markAsFinished();
    }

    private static void updateReadiness(SceneBuilder scene, SceneBuildingUtil util, int added) {
        scene.world().modifyBlockEntityNBT(util.select().position(CORE), PlayerTradePointBlockEntity.class, tag -> {
            tag.putInt("ReadinessMask", tag.getInt("ReadinessMask") | added);
            tag.putLong("UiRevision", tag.getLong("UiRevision") + 1);
        });
    }

    private static void caption(SceneBuilder scene, int duration, Vec3 target, String text) {
        scene.overlay().showText(duration).text(text).pointAt(target).attachKeyFrame();
    }
}
