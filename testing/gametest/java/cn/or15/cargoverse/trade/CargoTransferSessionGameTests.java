package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.item.VoidSettlementUnitItem;
import cn.or15.cargoverse.playertrade.*;
import cn.or15.cargoverse.registry.ModBlocks;
import cn.or15.cargoverse.registry.ModItems;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cargoverse_transport")
@PrefixGameTestTemplate(false)
public final class CargoTransferSessionGameTests {
    @GameTest(template="rail_empty", timeoutTicks=60, batch="transfer_session_logout")
    public static void logoutAndDimensionChangeReleaseClaimsAcrossTheWholeServer(GameTestHelper h) {
        pending(h, f -> {
            var otherLevel = h.getLevel().getServer().getLevel(Level.NETHER);
            h.assertTrue(!CargoTransferOrderService.availableForImmediateTransfer(otherLevel, f.id()),
                "Moving an asset across dimensions bypassed its claim");
            var token = CargoTransferTestAccess.pendingToken(f.player());
            NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(f.player()));
            released(h, f, token);
            h.assertTrue(f.loader().executeTransaction(f.player()), "Logout did not release claim");
            token = CargoTransferTestAccess.pendingToken(f.player());
            NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerChangedDimensionEvent(f.player(), Level.OVERWORLD, Level.NETHER));
            released(h, f, token);
            h.assertTrue(f.loader().executeTransaction(f.player()), "Preview after dimension change failed");
            var stopped = CargoTransferTestAccess.pendingToken(f.player());
            CargoTransferOrderService.onServerStopped(new ServerStoppedEvent(h.getLevel().getServer()));
            released(h, f, stopped);
            h.assertTrue(f.loader().executeTransaction(f.player()), "Stopped state retained an asset claim");
            var fresh = CargoTransferTestAccess.pendingToken(f.player());
            CargoTransferOrderService.cancel(f.player(), stopped);
            h.assertTrue(fresh.equals(CargoTransferTestAccess.pendingToken(f.player())), "Old cancel removed fresh state");
            CargoTransferOrderService.cancel(f.player(), fresh);
            h.succeed();
        });
    }

    @GameTest(template="rail_empty", timeoutTicks=60, batch="transfer_session_reconnect")
    public static void reconnectedPlayerCannotRedeemOldTokenOrBeCancelledByOldConnection(GameTestHelper h) {
        pending(h, f -> {
            var oldToken = CargoTransferTestAccess.pendingToken(f.player());
            var reconnect = new ServerPlayer(h.getLevel().getServer(), h.getLevel(),
                f.player().getGameProfile(), net.minecraft.server.level.ClientInformation.createDefault());
            reconnect.connection = f.player().connection;
            reconnect.setPos(f.player().position());
            reconnect.getInventory().setItem(0, f.player().getInventory().getItem(0).copy());
            CargoTransferOrderService.confirm(reconnect, f.loader().getBlockPos(), oldToken);
            h.assertTrue(!f.asset().hasCargo(), "New connection redeemed an old token");
            h.assertTrue(f.loader().executeTransaction(reconnect), "Reconnect could not open fresh preview");
            var token = CargoTransferTestAccess.pendingToken(reconnect);
            CargoTransferOrderService.cancel(f.player(), token);
            NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(f.player()));
            CargoTransferOrderService.confirm(reconnect, f.loader().getBlockPos(), oldToken);
            h.assertTrue(token.equals(CargoTransferTestAccess.pendingToken(reconnect)),
                "Late old connection or old token removed fresh preview");
            CargoTransferOrderService.confirm(reconnect, f.loader().getBlockPos(), token);
            h.assertTrue(f.asset().load().units()==30, "Fresh confirmation did not transfer exact stock");
            CargoTransferOrderService.confirm(reconnect, f.loader().getBlockPos(), token);
            h.assertTrue(f.asset().load().units()==30, "Replay transferred cargo twice");
            h.succeed();
        });
    }

    @GameTest(template="rail_empty", timeoutTicks=60, batch="transfer_session_identity")
    public static void spectatorAndReplacedTerminalCannotRedeemConfirmation(GameTestHelper h) {
        pending(h, f -> {
            var token = CargoTransferTestAccess.pendingToken(f.player());
            f.player().setGameMode(GameType.SPECTATOR);
            CargoTransferOrderService.confirm(f.player(), f.loader().getBlockPos(), token);
            released(h, f, token);
            h.assertTrue(!f.loader().executeTransaction(f.player()), "Spectator opened new preview");
            f.player().setGameMode(GameType.CREATIVE);
            f.player().setPos(f.loader().getBlockPos().getX()+20, f.loader().getBlockPos().getY(), f.loader().getBlockPos().getZ());
            h.assertTrue(!f.loader().executeTransaction(f.player()), "Distant player opened preview");
            f.player().setPos(net.minecraft.world.phys.Vec3.atCenterOf(f.loader().getBlockPos()));
            h.assertTrue(f.loader().executeTransaction(f.player()), "Fresh preview unavailable");
            token = CargoTransferTestAccess.pendingToken(f.player());
            var replacement = BlockEntity.loadStatic(f.loader().getBlockPos(), f.loader().getBlockState(),
                f.loader().saveWithFullMetadata(h.getLevel().registryAccess()), h.getLevel().registryAccess());
            f.loader().setRemoved();
            h.getLevel().setBlockEntity(replacement);
            CargoTransferOrderService.confirm(f.player(), f.loader().getBlockPos(), token);
            released(h, f, token);
            h.succeed();
        });
    }

    private static void released(GameTestHelper h, Fixture f, UUID token) {
        h.assertTrue(CargoTransferTestAccess.pendingToken(f.player())==null
            && CargoTransferOrderService.availableForImmediateTransfer(h.getLevel(),f.id()), "Session leaked its asset claim");
        CargoTransferOrderService.confirm(f.player(), f.loader().getBlockPos(), token);
        h.assertTrue(!f.asset().hasCargo(), "Invalid confirmation mutated cargo");
    }

    private static void pending(GameTestHelper h, Consumer<Fixture> test) {
        var setup=PlayerTradeVaultGameTests.setup(h);
        var level=h.getLevel(); var core=setup.core();
        var pos=h.absolutePos(new BlockPos(7,1,0)); var block=ModBlocks.PLAYER_CONTAINER_LOADER.get();
        level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);
        block.setPlacedBy(level,pos,block.defaultBlockState(),null,ItemStack.EMPTY);
        var loader=(PlayerCargoTerminalBlockEntity)level.getBlockEntity(pos);
        h.assertTrue(PlayerTradeLogisticsTestFixture.connect(loader,core),"Loader binding failed");
        CargoTransferConfirmationGameTests.bindArea(h,core,false,new BlockPos(8,1,1));
        h.runAfterDelay(4,()->{
            h.assertTrue(PlayerTradeLogisticsTestFixture.connect(setup.receiver(),core),"Vault binding failed");
            setup.vault().getInventoryOfBlock().setStackInSlot(0,new ItemStack(Items.BREAD,30)); core.refreshVaultStock();
            var data=CargoDataReloadListener.INSTANCE.get(); var good=data.good(ResourceLocation.parse("minecraft:bread")).orElseThrow();
            loader.inventory().configureWarehouseItemOffer(good.identity(),new cn.or15.cargoverse.playertrade.item.ItemTradeOffer(1,2,true,true));
            var bank=new ItemStack(ModItems.VOID_SETTLEMENT_UNIT.get());VoidSettlementUnitItem.setBalance(bank,100);core.installSettlementUnit(bank);
            h.assertTrue(core.isAvailable(),"Point could not open");
            var player=FakePlayerFactory.get(level,new GameProfile(core.ownerId(),"SessionOwner"));
            player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(pos));
            var wallet=new ItemStack(ModItems.VOID_SETTLEMENT_UNIT.get());VoidSettlementUnitItem.setBalance(wallet,1000);player.getInventory().setItem(0,wallet);
            var definition=data.container(ResourceLocation.parse("cargoverse:spl/courier_mc_s")).orElseThrow();
            var equipment=new CargoContainerSnapshot(definition.displayName(),"",definition.template().toString(),definition.manufacturer().toString(),"S",1,50,16,
                definition.allowedCargoClasses().stream().map(CargoClass::id).toList(),List.of(),"",0);
            var repo=CargoInstanceRepository.get(level);long id=repo.allocateId();
            repo.save(new CargoContainerInstance(id,player.getUUID(),"session",definition.id().toString(),equipment,CargoLoad.EMPTY,
                new CargoPhysicalState(level.dimension().location().toString(),"","",-1,"",h.absolutePos(new BlockPos(10,1,3)),1,1,1,1),"active","",0,0,pos));
            loader.setRequestedUnits(5);
            h.assertTrue(loader.scanContainer(), "Manual scan was rejected");
            h.assertTrue(loader.executeTransaction(player) && CargoTransferTestAccess.pendingToken(player)!=null,"Pending confirmation unavailable");
            test.accept(new Fixture(player,loader,repo,id));
        });
    }

    private record Fixture(ServerPlayer player, PlayerCargoTerminalBlockEntity loader, CargoInstanceRepository repository, long id) {
        CargoContainerInstance asset() { return repository.peekById(id); }
    }
    private CargoTransferSessionGameTests() {}
}
