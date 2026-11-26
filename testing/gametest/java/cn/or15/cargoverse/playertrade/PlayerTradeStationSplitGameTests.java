package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.block.*;
import cn.or15.cargoverse.blockentity.*;
import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.data.*;
import cn.or15.cargoverse.cargo.item.*;
import cn.or15.cargoverse.menu.PlayerTradeInventoryMenu;
import cn.or15.cargoverse.registry.*;
import cn.or15.cargoverse.item.VoidSettlementUnitItem;
import cn.or15.cargoverse.trade.*;
import cn.or15.cargoverse.playertrade.item.ItemTradeOffer;
import com.mojang.authlib.GameProfile;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("cargoverse_station")
@PrefixGameTestTemplate(false)
public final class PlayerTradeStationSplitGameTests {
    private static <T> T place(GameTestHelper h,net.minecraft.world.level.block.Block block,BlockPos relative,Class<T> type) {
        var level=h.getLevel();var pos=h.absolutePos(relative);var state=block.defaultBlockState();
        level.setBlock(pos,state,Block.UPDATE_ALL);block.setPlacedBy(level,pos,state,null,ItemStack.EMPTY);return type.cast(level.getBlockEntity(pos));
    }
    private record Setup(PlayerTradePointBlockEntity a,PlayerTradePointBlockEntity b,PlayerCargoTerminalBlockEntity first,PlayerCargoTerminalBlockEntity second,LogisticsTunnelEntranceBlockEntity receiver,ItemVaultBlockEntity vault) {}
    private static Setup setup(GameTestHelper h) {
        var a=place(h,ModBlocks.PLAYER_TRADE_POINT.get(),new BlockPos(2,1,2),PlayerTradePointBlockEntity.class);
        var b=place(h,ModBlocks.PLAYER_TRADE_POINT.get(),new BlockPos(2,1,14),PlayerTradePointBlockEntity.class);
        a.setOwner(UUID.randomUUID(),"StationA");b.setOwner(UUID.randomUUID(),"StationB");
        var first=place(h,ModBlocks.PLAYER_CONTAINER_LOADER.get(),new BlockPos(10,1,4),PlayerCargoTerminalBlockEntity.class);
        var second=place(h,ModBlocks.PLAYER_CONTAINER_LOADER.get(),new BlockPos(14,1,8),PlayerCargoTerminalBlockEntity.class);
        var vault=place(h,AllBlocks.ITEM_VAULT.get(),new BlockPos(8,1,10),ItemVaultBlockEntity.class);
        var receiver=place(h,ModBlocks.LOGISTICS_TUNNEL_ENTRANCE.get(),new BlockPos(8,1,9),LogisticsTunnelEntranceBlockEntity.class);
        h.assertTrue(first.bindTo(a)&&second.bindTo(b),"Explicit nearby binding required a tunnel or active core");
        h.assertTrue(PlayerTradeLogisticsTestFixture.link(first,receiver)&&PlayerTradeLogisticsTestFixture.link(second,receiver),"Could not wire shared native storage");
        first.inventory().connectedWarehouses();second.inventory().connectedWarehouses();
        return new Setup(a,b,first,second,receiver,vault);
    }
    private static ServerPlayer player(ServerLevel level,UUID id,String name,BlockPos pos) {
        var p=FakePlayerFactory.get(level,new GameProfile(id,name));p.setPos(pos.getCenter());return p;
    }
    @GameTest(template="rail_empty",timeoutTicks=100,batch="station_shared_stock")
    public static void differentStationsShareNativeStockButKeepPricesAndAccountsIndependent(GameTestHelper h) {
        var s=setup(h);var level=h.getLevel();
        h.runAfterDelay(12,()->{
            s.vault.getInventoryOfBlock().setStackInSlot(0,new ItemStack(Items.BREAD,65));
            s.first.inventory().configureListingOffer("minecraft:bread",true,7,true);
            s.second.inventory().configureListingOffer("minecraft:bread",true,9,true);
            h.assertTrue(s.first.inventory().listing("minecraft:bread").units()==65&&s.second.inventory().listing("minecraft:bread").units()==65,"Shared stock was isolated by station identity");
            h.assertTrue(s.first.saleOffers().getFirst().price()==7&&s.second.saleOffers().getFirst().price()==9,"Local quotations leaked between terminals");
            h.assertTrue(!s.a.saveWithoutMetadata(level.registryAccess()).contains("TradeOffers"),"Station still owns local quotations");
            var saved=s.first.saveWithoutMetadata(level.registryAccess());s.first.loadWithComponents(saved,level.registryAccess());
            h.assertTrue(s.first.inventory().listing("minecraft:bread").salePrice()==7&&!s.first.getUpdateTag(level.registryAccess()).contains("LocalInventory"),"Local quote persistence or private synchronization failed");
            var bank=new ItemStack(ModItems.VOID_SETTLEMENT_UNIT.get());s.a.installSettlementUnit(bank);s.b.installSettlementUnit(bank.copy());
            var owner=player(level,s.a.ownerId(),"StationTrader",s.first.getBlockPos());
            var wallet=new ItemStack(ModItems.VOID_SETTLEMENT_UNIT.get());VoidSettlementUnitItem.setBalance(wallet,100);owner.getInventory().setItem(0,wallet);
            var data=CargoDataReloadListener.INSTANCE.get();var definition=data.container(ResourceLocation.parse("cargoverse:aui/atlas_sd_s")).orElseThrow();
            var equipment=new CargoContainerSnapshot(definition.displayName(),"",definition.template().toString(),definition.manufacturer().toString(),"S",1,definition.capacity(),definition.emptyMass(),definition.allowedCargoClasses().stream().map(CargoClass::id).toList(),List.of(),"",0);
            var repo=CargoInstanceRepository.get(level);long id=repo.allocateId();
            var asset=new CargoContainerInstance(id,owner.getUUID(),"shared-stock",definition.id().toString(),equipment,CargoLoad.EMPTY,
                new CargoPhysicalState(level.dimension().location().toString(),"","",-1,"",s.first.getBlockPos().south(5),1,1,1,1),"active","",0,0,s.first.getBlockPos());repo.save(asset);
            h.assertTrue(s.first.scanContainer(), "Sales scan was rejected");
            h.assertTrue(PlayerTradeTransactionService.transact(owner,s.a,s.first,"minecraft:bread",1).success(),"Local inventory sale failed");
            s.second.inventory().refreshVaultStock();
            h.assertTrue(repo.peekById(id).load().units()==64&&s.second.inventory().listing("minecraft:bread").units()==1&&s.a.walletBalance()==7&&s.b.walletBalance()==0,"Shared sale duplicated stock or credited another station");
            h.assertTrue(s.a.isOperational(),"The claimed station with a settlement unit was not operational");
            var broken=h.absolutePos(new BlockPos(8,1,8));level.removeBlock(broken,false);PlayerTradeLogisticsNetwork.get(level).changed(level,broken);
            h.assertTrue(s.first.inventory().vaultAvailable(),"Pipe cut discarded the explicit stock projection");
            boolean denied=false;try{s.first.inventory().transferVaultItems(cn.or15.cargoverse.cargo.item.ItemCargoIdentity.capture(new ItemStack(Items.BREAD),level.registryAccess()),1,false);}catch(IllegalStateException expected){denied=true;}
            h.assertTrue(denied,"Cut path still allowed a physical transfer");
            h.assertTrue(s.first.tradePointId().equals(s.a.tradePointId()),"Pipe cut cleared station binding");
            var oldId=s.a.tradePointId();var returned=s.a.deregister();
            h.assertTrue(VoidSettlementUnitItem.balance(returned)==7&&s.first.tradePointId()==null&&!PlayerTradePointSavedData.get(level).contains(oldId),"Deregistering a station lost its account or retained terminal authority");
            h.assertTrue(s.first.inventory().save().getCompound("Items").getList("Offers",net.minecraft.nbt.Tag.TAG_COMPOUND).size()==1
                &&s.vault.getInventoryOfBlock().getStackInSlot(0).getCount()==1&&s.b.isAvailable(),"Station removal deleted local quotations, native stock or another station");

            h.succeed();
        });
    }
    @GameTest(template="rail_empty",timeoutTicks=100,batch="station_binding_permissions")
    public static void selectorAndLocalEditorRecheckRoleDistanceAndRevokedManagement(GameTestHelper h) {
        var s=setup(h);var level=h.getLevel();var owner=player(level,s.a.ownerId(),"BindingOwner",s.first.getBlockPos());
        var stranger=player(level,UUID.randomUUID(),"BindingGuest",s.first.getBlockPos());
        h.assertTrue(PlayerTradeStationBinding.nearby(owner,s.first.getBlockPos()).stream().anyMatch(c->c==s.a)&&PlayerTradeStationBinding.nearby(owner,s.first.getBlockPos()).stream().anyMatch(c->c==s.b),"Discovery filtered out a nearby foreign station");
        h.assertTrue(!PlayerTradeStationBinding.bind(stranger,s.first,s.b.tradePointId()),"Guest rebound another station's terminal");
        h.assertTrue(!PlayerTradeStationBinding.bind(owner,s.first,s.b.tradePointId())&&s.a.tradePointId().equals(s.first.tradePointId()),"Visible foreign station bypassed binding permissions or cleared old binding");
        s.b.addManager(owner.getUUID(),"BindingOwner");
        var range=cn.or15.cargoverse.config.CargoVerseConfig.playerTradeBindingRange;int previousRange=range.get();
        try {range.set(1);h.assertTrue(!PlayerTradeStationBinding.bind(owner,s.first,s.b.tradePointId())&&s.a.tradePointId().equals(s.first.tradePointId()),"Failed reassignment lost the old station binding");}
        finally {range.set(previousRange);}

        var menu=new PlayerTradeInventoryMenu(52,owner.getInventory(),s.first);
        h.assertTrue(menu.stillValid(owner)&&menu.saleMode()&&menu.slots.isEmpty(),"Sale admin editor was unavailable or had inventory slots");
        s.a.addManager(stranger.getUUID(),"BindingGuest");var delegated=new PlayerTradeInventoryMenu(53,stranger.getInventory(),s.first);
        h.assertTrue(delegated.stillValid(stranger),"Delegated admin could not use local editor");s.a.removeManager(stranger.getUUID());
        h.assertTrue(!delegated.stillValid(stranger),"Revoked management retained an open editor");
        owner.setPos(s.first.getBlockPos().east(20).getCenter());h.assertTrue(!menu.stillValid(owner),"Distant admin editor remained valid");owner.setPos(s.first.getBlockPos().getCenter());
        h.assertTrue(PlayerTradeStationBinding.bind(owner,s.first,null)&&s.first.tradePointId()==null,"Explicit unbinding failed");
        h.assertTrue(!PlayerTradeInventoryMenu.open(stranger,s.first),"Guest could configure an unbound terminal");
        s.first.recordPlacement(owner.getUUID());
        h.assertTrue(PlayerTradeInventoryMenu.open(owner,s.first),"Placer could not configure an unbound terminal");
        var adminMode = cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData.get(level);
        adminMode.setEnabled(stranger.getUUID(), true);
        try {
            h.assertTrue(PlayerTradeInventoryMenu.open(stranger, s.first)
                && PlayerTradeStationBinding.bind(stranger, s.first, s.b.tradePointId()),
                "CargoVerse admin could not bind a terminal to another station");
            stranger.setPos(s.b.getBlockPos().getCenter());
            h.assertTrue(!PlayerTradePermissionService.open(stranger, s.b) && !s.b.isWorldUiInteractionAllowed(stranger),
                "CargoVerse admin gained access to a claimed core");
        } finally {
            adminMode.setEnabled(stranger.getUUID(), false);
        }
        var buyer=place(h,ModBlocks.PLAYER_CARGO_UNLOADER.get(),new BlockPos(20,1,4),PlayerCargoTerminalBlockEntity.class);
        var buyMenu=new PlayerTradeInventoryMenu(54,stranger.getInventory(),buyer);h.assertTrue(!buyMenu.saleMode()&&buyMenu.canEditOffers(),"Acquisition admin menu reused sale mode");
        h.succeed();
    }
    @GameTest(template="rail_empty",timeoutTicks=100,batch="station_click_priority")
    public static void surfaceButtonsKeepPriorityOverAdministratorBodyClicks(GameTestHelper h) {
        var s=setup(h);
        var unloader=place(h,ModBlocks.PLAYER_CARGO_UNLOADER.get(),new BlockPos(14,1,10),PlayerCargoTerminalBlockEntity.class);
        h.assertTrue(unloader.bindTo(s.a),"Could not bind acquisition terminal");
        for (int index=0;index<4;index++) {
            var terminal=index<2?s.first:unloader;
            boolean holding=index%2==1, last=index==3;
            h.runAtTickTime(12+index*12,()->{
                var manager=new net.neoforged.neoforge.common.util.FakePlayer(h.getLevel(),new GameProfile(UUID.randomUUID(),"ClickManager")) {
                    @Override public java.util.OptionalInt openMenu(net.minecraft.world.MenuProvider provider,
                        java.util.function.Consumer<net.minecraft.network.RegistryFriendlyByteBuf> writer) {
                        containerMenu=provider.createMenu(77,getInventory(),this);
                        return java.util.OptionalInt.of(77);
                    }
                };
                s.a.addManager(manager.getUUID(),"ClickManager");
                if(holding)manager.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.STICK));
                String selection=terminal.terminalType()==PlayerCargoTerminalType.LOADER?"select":"preview";
                clickSurface(manager,terminal,selection,holding);
                h.assertTrue(manager.containerMenu==manager.inventoryMenu,"Surface press fell through to the admin UI before its animation");
                h.runAfterDelay(2,()->{
                    h.assertTrue(terminal.terminalType()==PlayerCargoTerminalType.LOADER
                        ? manager.containerMenu instanceof cn.or15.cargoverse.menu.PlayerCargoSalesMenu
                        : manager.containerMenu instanceof cn.or15.cargoverse.menu.PlayerCargoAcquisitionMenu,
                        "Surface selection did not open public trade UI after its animation: "+selection+", holding="+holding);
                    manager.closeContainer();
                    clickSurface(manager,terminal,"start",holding);
                    h.runAfterDelay(5,()->{
                        h.assertTrue(manager.containerMenu==manager.inventoryMenu,"Rejected lever fell through to administrator GUI");
                        var pos=terminal.getBlockPos();
                        var point=new net.minecraft.world.phys.Vec3(pos.getX()+0.5,pos.getY()+0.25,pos.getZ());
                        aimAt(manager,point,new net.minecraft.world.phys.Vec3(0,0,-1));
                        clickBlock(manager,pos,new net.minecraft.world.phys.BlockHitResult(point,Direction.NORTH,pos,false),holding);
                        h.assertTrue(manager.containerMenu instanceof PlayerTradeInventoryMenu,"Body click did not open administrator GUI");
                        manager.closeContainer();
                        if(last)h.succeed();
                    });
                });
            });
        }
    }

    private static void clickSurface(ServerPlayer player,PlayerCargoTerminalBlockEntity terminal,String id,boolean holding) {
        var anchor=terminal.worldUiTargetSnapshot().requireSurface(id);
        var point=anchor.point(anchor.canvasWidth()/2.0,anchor.canvasHeight()/2.0,0);
        aimAt(player,point,anchor.normal());
        // Use a real terminal member; the server resolves the precise inclined control from the eye ray.
        var part=PlayerCargoTerminalBlock.Part.values()[0].position(terminal.getBlockPos(),Direction.NORTH);
        clickBlock(player,part,new net.minecraft.world.phys.BlockHitResult(point,anchor.interactionFace(),part,false),holding);
    }
    private static void aimAt(ServerPlayer player,net.minecraft.world.phys.Vec3 point,net.minecraft.world.phys.Vec3 normal) {
        var eye=point.add(normal.scale(2));player.setPos(eye.x,eye.y-player.getEyeHeight(),eye.z);
        var look=normal.reverse();player.setYRot((float)Math.toDegrees(Math.atan2(-look.x,look.z)));
        player.setXRot((float)-Math.toDegrees(Math.asin(look.y)));
    }
    private static void clickBlock(ServerPlayer player,BlockPos pos,net.minecraft.world.phys.BlockHitResult hit,boolean holding) {
        var state=player.serverLevel().getBlockState(pos);
        if(holding)state.useItemOn(player.getMainHandItem(),player.serverLevel(),player,net.minecraft.world.InteractionHand.MAIN_HAND,hit);
        else state.useWithoutItem(player.serverLevel(),player,hit);
    }

    @GameTest(template="rail_empty",timeoutTicks=100,batch="unlimited_storage_connections")
    public static void moreThanTenVaultsAndFiveTanksWorkWithoutAStation(GameTestHelper h) {
        var source=place(h,ModBlocks.PLAYER_CONTAINER_LOADER.get(),new BlockPos(10,1,4),PlayerCargoTerminalBlockEntity.class);
        var vaults=new ArrayList<ItemVaultBlockEntity>();
        var tanks=new ArrayList<com.simibubi.create.content.fluids.tank.FluidTankBlockEntity>();
        for(int i=0;i<11;i++) {
            var vault=place(h,AllBlocks.ITEM_VAULT.get(),new BlockPos(8+(i%6)*2,1,10+(i/6)*4),ItemVaultBlockEntity.class);vaults.add(vault);
            var receiver=place(h,ModBlocks.LOGISTICS_TUNNEL_ENTRANCE.get(),new BlockPos(8+(i%6)*2,1,9+(i/6)*4),LogisticsTunnelEntranceBlockEntity.class);
            h.assertTrue(PlayerTradeLogisticsTestFixture.link(source,receiver),"Could not wire vault "+i);
        }
        for(int i=0;i<6;i++) {
            var tank=place(h,AllBlocks.FLUID_TANK.get(),new BlockPos(8+i*2,1,18),com.simibubi.create.content.fluids.tank.FluidTankBlockEntity.class);tanks.add(tank);
            var receiver=place(h,ModBlocks.LOGISTICS_TUNNEL_ENTRANCE.get(),new BlockPos(8+i*2,1,17),LogisticsTunnelEntranceBlockEntity.class);
            h.assertTrue(PlayerTradeLogisticsTestFixture.link(source,receiver),"Could not wire tank "+i);
        }
        source.inventory().connectedWarehouses();
        for(int tick:new int[]{3,6,9,12})h.runAfterDelay(tick,()->source.inventory().connectedWarehouses());
        h.runAfterDelay(15,()->{
            for(var vault:vaults)vault.getInventoryOfBlock().setStackInSlot(0,new ItemStack(Items.BREAD,1));
            for(var tank:tanks)tank.getTankInventory().setFluid(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER,1000));
            source.inventory().refreshVaultStock();
            h.assertTrue(source.tradePointId()==null&&source.inventory().listing("minecraft:bread").units()==11,"An old vault quota or station requirement survived");
            h.assertTrue(source.inventory().fluidWarehouseRows().getFirst().units()==6000,"An old tank quota survived");
            h.assertTrue(PlayerTradeStorageAccess.resolve(h.getLevel(),source.getBlockPos(),PlayerWarehouseType.SOLID).size()==11,"Shared native controllers were duplicated or limited");
            h.succeed();
        });
    }

    @GameTest(template="rail_empty",timeoutTicks=40,batch="logistics_visual_recovery")
    public static void staleLoadedWorkingTextureIsClearedWithoutAStationOrInventoryQuery(GameTestHelper h) {
        var level=h.getLevel();var pos=h.absolutePos(new BlockPos(5,1,5));
        level.setBlock(pos,ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL.get().defaultBlockState().setValue(PlayerTradeLogisticsTunnelBlock.ACTIVE,true),Block.UPDATE_ALL);
        PlayerTradeLogisticsEvents.chunkLoad(new net.neoforged.neoforge.event.level.ChunkEvent.Load(level.getChunkAt(pos),false));
        h.assertTrue(level.getBlockState(pos).getValue(PlayerTradeLogisticsTunnelBlock.ACTIVE),"Chunk load callback mutated a world block before normal tick");
        h.runAfterDelay(4,()->{h.assertTrue(!level.getBlockState(pos).getValue(PlayerTradeLogisticsTunnelBlock.ACTIVE),"Loaded tunnel retained stale working texture");h.succeed();});
    }

}
