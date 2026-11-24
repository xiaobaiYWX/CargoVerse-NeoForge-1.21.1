package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.item.VoidSettlementUnitItem;
import cn.or15.cargoverse.menu.PlayerCargoAcquisitionMenu;
import cn.or15.cargoverse.playertrade.*;
import cn.or15.cargoverse.registry.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.List;
import java.util.UUID;

@GameTestHolder("cargoverse_transport")
@PrefixGameTestTemplate(false)
public final class PlayerCargoAcquisitionGameTests {
    @GameTest(template="rail_empty",timeoutTicks=90,batch="player_acquisition_gui")
    public static void actualCargoQuotesAlignmentAndConfirmedUnloadingRemainSeparate(GameTestHelper h) {
        var setup=PlayerTradeVaultGameTests.setup(h);var level=h.getLevel();var core=setup.core();
        var pos=h.absolutePos(new BlockPos(7,1,0));var block=ModBlocks.PLAYER_CARGO_UNLOADER.get();
        level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);block.setPlacedBy(level,pos,block.defaultBlockState(),null,ItemStack.EMPTY);
        var terminal=(PlayerCargoTerminalBlockEntity)level.getBlockEntity(pos);
        h.assertTrue(PlayerTradeLogisticsTestFixture.connect(terminal,core),"Acquisition terminal did not attach at its right rear port");
        h.runAfterDelay(4,()->{
            h.assertTrue(PlayerTradeLogisticsTestFixture.connect(setup.receiver(),core),"Warehouse did not attach");
            setup.vault().getInventoryOfBlock().setStackInSlot(0,new ItemStack(Items.BREAD,16));core.refreshVaultStock();
            var data=CargoDataReloadListener.INSTANCE.get();var good=data.good(ResourceLocation.parse("minecraft:bread")).orElseThrow();
            terminal.inventory().configureWarehouseItemOffer(good.identity(),new cn.or15.cargoverse.playertrade.item.ItemTradeOffer(1,0,true,false));
            var bank=new ItemStack(ModItems.VOID_SETTLEMENT_UNIT.get());VoidSettlementUnitItem.setBalance(bank,1000);core.installSettlementUnit(bank);
            h.assertTrue(core.isAvailable(),"Trade point could not activate");
            var owner=FakePlayerFactory.get(level,new GameProfile(core.ownerId(),"BuyerOwner"));owner.setPos(pos.getCenter());
            var guest=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"BuyerGuest"));guest.setPos(pos.getCenter());
            var wallet=new ItemStack(ModItems.VOID_SETTLEMENT_UNIT.get());VoidSettlementUnitItem.setBalance(wallet,0);owner.getInventory().setItem(0,wallet);
            var menu=new PlayerCargoAcquisitionMenu(51,guest.getInventory(),terminal);menu.broadcastChanges();
            h.assertTrue(menu.rows().stream().anyMatch(row->row.key().equals(good.id().toString()) && row.acquisitionPrice()==1)
                && menu.slots.isEmpty(),"Read-only catalogue required a container or omitted purchase quote");
            h.assertTrue(!menu.clickMenuButton(guest,1) && !terminal.unloaderDisplay().hasCargo(),"Quote selection changed surface cargo");
            guest.containerMenu=menu;
            h.assertTrue(!new cn.or15.cargoverse.network.PlayerCargoAreaAlignmentPacket(menu.containerId,0).apply(guest)
                && terminal.areaAlignment()==PlayerCargoArea.Alignment.CENTER,"Public catalogue changed unloading alignment");
            core.addManager(guest.getUUID(),"BuyerGuest");
            h.assertTrue(!new cn.or15.cargoverse.network.PlayerCargoAreaAlignmentPacket(menu.containerId,2).apply(guest),"Manager changed unloading region through public catalogue");
            var admin=new cn.or15.cargoverse.menu.PlayerTradeInventoryMenu(52,guest.getInventory(),terminal);guest.containerMenu=admin;
            h.assertTrue(new cn.or15.cargoverse.network.PlayerCargoAreaAlignmentPacket(admin.containerId,2).apply(guest)
                && terminal.areaAlignment()==PlayerCargoArea.Alignment.RIGHT,"Administrator editor could not align unloading region");
            core.removeManager(guest.getUUID());
            h.assertTrue(!new cn.or15.cargoverse.network.PlayerCargoAreaAlignmentPacket(admin.containerId,0).apply(guest),"Revoked manager retained area permission");
            guest.containerMenu=guest.inventoryMenu;
            h.assertTrue(terminal.setAreaAlignment(owner,PlayerCargoArea.Alignment.CENTER),"Owner could not restore region");
            var box=data.container(ResourceLocation.parse("cargoverse:aui/atlas_sd_s")).orElseThrow();
            var equipment=new CargoContainerSnapshot(box.displayName(),"",box.template().toString(),box.manufacturer().toString(),"S",1,
                box.capacity(),box.emptyMass(),box.allowedCargoClasses().stream().map(CargoClass::id).toList(),List.of(),"",0);
            var repo=CargoInstanceRepository.get(level);long id=repo.allocateId();
            var asset=new CargoContainerInstance(id,owner.getUUID(),"player-acquisition",box.id().toString(),equipment,CargoLoad.EMPTY,
                new CargoPhysicalState(level.dimension().location().toString(),"","",-1,"",pos.east(2).south(4),1,1,1,1),"active","",0,0,pos);
            asset=CargoLoadAssembler.append(level,asset,box,good,65,"cargoverse:void_byte",0,0);repo.save(asset);
            terminal.setRequestedUnits(256);terminal.refreshDisplay();
            h.assertTrue(!terminal.unloaderDisplay().hasContainer(), "Display refresh scanned the acquisition area");
            h.assertTrue(terminal.scanContainer(), "Acquisition scan was rejected");
            h.assertTrue(terminal.unloaderDisplay().hasCargo() && terminal.unloaderDisplay().currentUnits()==65,
                "Actual loaded cargo did not reach acquisition instruments");
            terminal.inventory().configureWarehouseItemOffer(good.identity(),new cn.or15.cargoverse.playertrade.item.ItemTradeOffer(0,0,false,false));
            terminal.refreshDisplay();
            h.assertTrue(terminal.unloaderDisplay().hasCargo() && !terminal.unloaderDisplay().sellable()
                && !terminal.executeTransaction(owner) && CargoTransferTestAccess.pendingToken(owner)==null,"Unquoted cargo was hidden or transacted");
            terminal.inventory().configureWarehouseItemOffer(good.identity(),new cn.or15.cargoverse.playertrade.item.ItemTradeOffer(1,0,true,false));
            h.assertTrue(terminal.executeTransaction(owner),"Solid unload did not open confirmation: "+PlayerTradeTransactionService.preview(owner,core,terminal,good.id().toString(),256));
            var token=CargoTransferTestAccess.pendingToken(owner);
            h.assertTrue(token!=null && repo.peekById(id).load().units()==65 && !terminal.transferFlight().playing(level.getGameTime(),2),
                "Opening confirmation moved cargo or launched drones");
            CargoTransferOrderService.confirm(owner,pos,token);
            h.assertTrue(!repo.peekById(id).hasCargo() && terminal.inventory().listing(good.id().toString()).units()==81
                && core.walletBalance()==998,"Confirmed unload did not settle exact native stock and rounded price");
            h.assertTrue(terminal.transferFlight().collecting() && terminal.transferFlight().playing(level.getGameTime(),2),"Player acquisition did not launch collection drones");
            CargoTransferOrderService.confirm(owner,pos,token);
            h.assertTrue(core.walletBalance()==998 && terminal.inventory().listing(good.id().toString()).units()==81,"Replay unloaded twice");
            h.succeed();
        });
    }
}
