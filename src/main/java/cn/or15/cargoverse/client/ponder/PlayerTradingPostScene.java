package cn.or15.cargoverse.client.ponder;

import cn.or15.cargoverse.block.PlayerTradeLogisticsTunnelBlock;
import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.playertrade.PlayerTradePointReadiness;
import cn.or15.cargoverse.registry.ModItems;
import cn.or15.cargoverse.trade.ItemCargoKey;
import cn.or15.cargoverse.trade.visual.CargoDroneFlight;
import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.terminal.ContainerLoaderDisplaySnapshot;
import cn.or15.cargoverse.worldui.terminal.PlayerCargoTerminalWorldUi;
import cn.or15.cargoverse.worldui.terminal.PlayerContainerLoaderSurfaces;
import cn.or15.cargoverse.worldui.terminal.PlayerTradePointSurfaces;
import cn.or15.cargoverse.worldui.terminal.PlayerTradePointWorldUi;
import com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity;
import java.util.List;
import java.util.UUID;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

final class PlayerTradingPostScene {
    private static final BlockPos CORE = new BlockPos(4, 1, 10);
    private static final BlockPos SALES = new BlockPos(7, 1, 8);
    private static final BlockPos ACQUISITION = new BlockPos(1, 1, 8);
    private static final BlockPos VAULT = new BlockPos(3, 1, 3);
    private static final Vec3 VAULT_TOP = new Vec3(4.5, 3, 4);
    private static final Vec3 FREIGHT = new Vec3(11, 4.15, 1.5);
    private static final Direction FRONT = Direction.SOUTH;
    private static final UUID STATION = new UUID(0, 1);
    private static final UUID OWNER = new UUID(0, 2);
    private static final int IRON_COUNT = 64;
    private static final int EXAMPLE_PRICE_VB = 64;
    private static final String IRON = "minecraft:iron_ingot";
    private static final String SCAN = "scan_cargo";

    private PlayerTradingPostScene() {}

    static void build(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title(CargoVersePonderPlugin.PLAYER_TRADING_POST_SCENE, "Setting Up a Player Trading Post");
        scene.configureBasePlate(0, 0, 13);
        scene.scaleSceneView(.58F);
        scene.removeShadow();
        scene.addInstruction(ponder -> ponder.getTransform().yRotation.startWithValue(-18));
        PlayerTradePonderPlayback.begin(scene);

        var select = util.select();
        var coreSection = select.fromTo(3, 1, 10, 5, 2, 11);
        var salesSection = select.fromTo(6, 1, 7, 8, 2, 8);
        var acquisitionSection = select.fromTo(0, 1, 7, 2, 2, 8);
        var storage = select.fromTo(3, 1, 3, 5, 2, 4);
        var entrances = select.position(3, 1, 7).add(select.position(5, 1, 7)).add(select.position(4, 1, 5));
        var tunnels = select.fromTo(4, 1, 6, 4, 1, 7);
        var cash = ModItems.VOID_SETTLEMENT_UNIT.get().getDefaultInstance();
        var coreSurfaces = PlayerTradePointSurfaces.create(CORE, FRONT);
        var wallet = PlayerTradePointSurfaces.settlementEjectionPosition(CORE, FRONT);
        var eject = PlayerTradePointWorldUi.EJECT;
        var salesSurfaces = PlayerContainerLoaderSurfaces.create(SALES, FRONT, 1);
        var start = PlayerCargoTerminalWorldUi.START_BUTTON;

        scene.showBasePlate();
        scene.idle(12);
        scene.world().showSection(coreSection, Direction.DOWN);
        caption(scene, 76, util.vector().topOf(CORE.above()), "Place the management core to start a player trading post.");
        scene.idle(80);

        scene.overlay().showControls(wallet, Pointing.DOWN, 40).rightClick().withItem(cash);
        caption(scene, 80, wallet, "Hold a Void Settlement Unit and right-click its slot. Inserting it claims the trading post.");
        scene.idle(18);
        claim(scene, util, cash);
        scene.effects().indicateSuccess(CORE);
        scene.idle(66);

        Vec3 ejectPoint = center(coreSurfaces, eject.buttonId());
        scene.overlay().showControls(ejectPoint, Pointing.DOWN, 25).rightClick();
        caption(scene, 94, ejectPoint, "The owner can pull this lever to eject the settlement unit and release the trading post.");
        scene.idle(16);
        PlayerTradePonderPlayback.press(scene, CORE, eject.buttonId());
        scene.idle(eject.component().animation().actionDelayTicks());
        scene.world().modifyBlockEntity(CORE, PlayerTradePointBlockEntity.class, PlayerTradePointBlockEntity::deregister);
        var ejected = scene.world().createItemEntity(wallet, new Vec3(0, .25, .2), cash.copy());
        scene.idle(24);
        scene.world().modifyEntity(ejected, entity -> entity.discard());
        scene.overlay().showControls(wallet, Pointing.DOWN, 24).rightClick().withItem(cash);
        scene.idle(12);
        claim(scene, util, cash);
        scene.idle(42);

        scene.world().showSection(salesSection, Direction.DOWN);
        caption(scene, 68, util.vector().topOf(SALES), "The sales terminal sells goods from stock and loads them into the customer's container.");
        scene.idle(72);
        scene.world().showSection(acquisitionSection, Direction.DOWN);
        caption(scene, 68, util.vector().topOf(ACQUISITION), "The acquisition terminal buys goods from containers and unloads them into storage.");
        scene.idle(72);

        for (var pos : List.of(SALES, ACQUISITION)) {
            scene.overlay().showControls(util.vector().topOf(pos), Pointing.DOWN, 38).rightClick();
        }
        caption(scene, 98, util.vector().topOf(CORE), "Right-click each terminal outside its controls to open management, then select the core from the station list.");
        scene.idle(42);
        for (var pos : List.of(SALES, ACQUISITION)) {
            scene.world().modifyBlockEntityNBT(select.position(pos), PlayerCargoTerminalBlockEntity.class, tag -> {
                tag.putUUID("TradePointId", STATION);
                tag.putUUID("OwnerId", OWNER);
            });
            scene.overlay().showLine(PonderPalette.BLUE, util.vector().topOf(pos), util.vector().topOf(CORE), 145);
            scene.effects().indicateSuccess(pos);
        }
        updateReadiness(scene, util, false);
        scene.idle(60);
        caption(scene, 82, util.vector().topOf(CORE), "By default, terminals find loaded cores up to 32 blocks away in the same dimension. The server can change this radius.");
        scene.idle(86);

        scene.world().showSection(storage, Direction.DOWN);
        scene.idle(12);
        scene.world().showSection(entrances, Direction.DOWN);
        caption(scene, 88, VAULT_TOP, "Fit same-frequency tunnel entrances to both terminals and the warehouse, then connect them with logistics tunnels.");
        scene.idle(26);
        scene.world().showSection(tunnels, Direction.DOWN);
        scene.idle(12);
        scene.world().modifyBlocks(tunnels, state -> state.setValue(PlayerTradeLogisticsTunnelBlock.ACTIVE, true), false);
        updateReadiness(scene, util, true);
        scene.idle(54);

        caption(scene, 96, VAULT_TOP, "Stock the connected warehouse first so the goods appear in management. Then set the sale and purchase offers.");
        var iron = scene.world().createItemEntity(VAULT_TOP.add(0, .9, 0), Vec3.ZERO, new ItemStack(Items.IRON_INGOT, IRON_COUNT));
        scene.idle(16);
        scene.world().modifyEntity(iron, entity -> entity.discard());
        stock(scene, IRON_COUNT);
        scene.overlay().showControls(VAULT_TOP, Pointing.DOWN, 29).withItem(Items.IRON_INGOT.getDefaultInstance());
        scene.idle(84);

        scene.world().showSection(select.fromTo(9, 1, 0, 12, 4, 3), Direction.DOWN);
        caption(scene, 90, FREIGHT, "Bring your container into the loading area, then press SCAN on the sales terminal to select it.");
        scene.idle(26);
        Vec3 scanPoint = center(salesSurfaces, SCAN);
        scene.overlay().showControls(scanPoint, Pointing.DOWN, 27).rightClick();
        PlayerTradePonderPlayback.press(scene, SALES, SCAN);
        displaySale(scene, util, 0);
        scene.effects().indicateSuccess(SALES);
        scene.idle(68);

        Vec3 startPoint = center(salesSurfaces, start.buttonId());
        scene.overlay().showControls(startPoint, Pointing.DOWN, 34).rightClick()
            .withItem(Items.IRON_INGOT.getDefaultInstance());
        caption(scene, 98, startPoint, "Choose iron ingots and one stack, then pull the lever and confirm the purchase. The drones deliver the goods to the container.");
        scene.idle(18);
        PlayerTradePonderPlayback.press(scene, SALES, start.buttonId());
        scene.idle(24);
        stock(scene, 0);
        scene.world().modifyBlockEntity(CORE, PlayerTradePointBlockEntity.class, core -> {
            core.creditWallet(EXAMPLE_PRICE_VB);
            core.recordTrade(EXAMPLE_PRICE_VB, EXAMPLE_PRICE_VB, IRON_COUNT);
        });
        PlayerTradePonderPlayback.deliver(scene, SALES, FREIGHT);
        scene.idle(CargoDroneFlight.DURATION + CargoDroneFlight.COLLECTION_STAGGER_TICKS);
        displaySale(scene, util, IRON_COUNT);
        scene.overlay().showControls(FREIGHT, Pointing.DOWN, 50).withItem(new ItemStack(Items.IRON_INGOT, IRON_COUNT));
        scene.idle(24);

        Vec3 balance = center(coreSurfaces, PlayerTradePointWorldUi.BALANCE);
        scene.effects().indicateSuccess(CORE);
        caption(scene, 105, balance, "The sale proceeds go into the settlement unit installed in the core. This sale adds 64 VB.");
        scene.idle(110);
        scene.markAsFinished();
    }

    private static void claim(SceneBuilder scene, SceneBuildingUtil util, ItemStack cash) {
        scene.world().modifyBlockEntityNBT(util.select().position(CORE), PlayerTradePointBlockEntity.class, tag -> {
            tag.putUUID("TradePointId", STATION);
            tag.putUUID("OwnerId", OWNER);
            tag.putString("OwnerDisplayName", "Alex");
            tag.put("SettlementUnit", cash.save(scene.world().getHolderLookupProvider()));
            tag.putInt("ReadinessMask", PlayerTradePointReadiness.SETTLEMENT_UNIT.bit());
            tag.putLong("UiRevision", tag.getLong("UiRevision") + 1);
        });
    }

    private static void updateReadiness(SceneBuilder scene, SceneBuildingUtil util, boolean storage) {
        scene.world().modifyBlockEntityNBT(util.select().position(CORE), PlayerTradePointBlockEntity.class, tag -> {
            int mask = PlayerTradePointReadiness.SETTLEMENT_UNIT.bit() | PlayerTradePointReadiness.LOADER.bit()
                | PlayerTradePointReadiness.UNLOADER.bit();
            if (storage) mask |= PlayerTradePointReadiness.STORAGE.bit();
            tag.putInt("ReadinessMask", mask);
            tag.putBoolean("VaultAvailable", storage);
            tag.putLong("UiRevision", tag.getLong("UiRevision") + 1);
        });
    }

    private static void stock(SceneBuilder scene, int count) {
        scene.world().modifyBlockEntity(VAULT, ItemVaultBlockEntity.class, vault ->
            vault.getInventoryOfBlock().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, count)));
    }

    private static void displaySale(SceneBuilder scene, SceneBuildingUtil util, int loaded) {
        scene.world().modifyBlockEntityNBT(util.select().position(SALES), PlayerCargoTerminalBlockEntity.class, tag -> {
            var name = Component.translatableWithFallback("cargoverse.ponder.player_trading_post.example_container",
                "Demo Cargo Container").getString();
            var display = new ContainerLoaderDisplaySnapshot(1, name,
                loaded == 0 ? ItemCargoKey.NONE.id() : IRON, loaded, 256, 64 + loaded, 0,
                IRON, Items.IRON_INGOT.getDescription().getString(), "", IRON_COUNT - loaded, IRON_COUNT,
                1, EXAMPLE_PRICE_VB, "VB", 1, IRON_COUNT, false).withOperationStep(IRON_COUNT);
            tag.put("LoaderDisplay", display.write());
            tag.putLong("UiRevision", tag.getLong("UiRevision") + 1);
        });
    }

    private static Vec3 center(List<SurfaceAnchor> surfaces, String id) {
        return surfaces.stream().filter(anchor -> anchor.surfaceId().equals(id)).findFirst()
            .map(anchor -> anchor.point(anchor.canvasWidth() * .5, anchor.canvasHeight() * .5, 0)).orElseThrow();
    }

    private static void caption(SceneBuilder scene, int duration, Vec3 target, String text) {
        scene.overlay().showText(duration).text(text).pointAt(target).attachKeyFrame();
    }
}
