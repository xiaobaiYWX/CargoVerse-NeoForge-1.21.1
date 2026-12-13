package cn.or15.cargoverse.playertrade;
import cn.or15.cargoverse.block.*;
import cn.or15.cargoverse.blockentity.*;
import cn.or15.cargoverse.registry.*;
import cn.or15.cargoverse.item.LogisticsTunnelEntranceItem;
import cn.or15.cargoverse.cargo.item.ItemCargoIdentity;
import com.mojang.authlib.GameProfile;
import com.simibubi.create.AllItems;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.*;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.fluids.capability.*;

@GameTestHolder("cargoverse_storage_links") @PrefixGameTestTemplate(false)
public final class TunnelNetworkGameTests {
    private record Setup(PlayerCargoTerminalBlockEntity terminal,LogisticsTunnelEntranceBlockEntity entrance,ServerPlayer player,BlockPos storage){}
    private static Setup setup(GameTestHelper h,Block storage){
        var level=h.getLevel();var pos=h.absolutePos(new BlockPos(10,1,4));var block=ModBlocks.PLAYER_CONTAINER_LOADER.get();var state=block.defaultBlockState();
        level.setBlock(pos,state,Block.UPDATE_ALL);block.setPlacedBy(level,pos,state,null,ItemStack.EMPTY);
        var terminal=(PlayerCargoTerminalBlockEntity)level.getBlockEntity(pos);
        var at=h.absolutePos(new BlockPos(8,1,10));level.setBlock(at,storage.defaultBlockState(),Block.UPDATE_ALL);
        var inlet=at.north();level.setBlock(inlet,ModBlocks.LOGISTICS_TUNNEL_ENTRANCE.get().defaultBlockState(),Block.UPDATE_ALL);
        var entrance=(LogisticsTunnelEntranceBlockEntity)level.getBlockEntity(inlet);
        var player=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"NetworkManager"));player.setPos(pos.getCenter());
        return new Setup(terminal,entrance,player,at);
    }
    private static void install(GameTestHelper h,Setup s){
        h.assertTrue(PlayerTradeLogisticsTestFixture.address(s.terminal,s.entrance)!=null,"Could not join same-frequency adapters");
    }
    @GameTest(template="rail_empty",timeoutTicks=80,batch="network_items")
    public static void frequencyFiltersStockAndTransfersStillRequireARealRoute(GameTestHelper h){
        var s=setup(h,Blocks.BARREL);var level=h.getLevel();var barrel=(BarrelBlockEntity)level.getBlockEntity(s.storage);barrel.setItem(0,new ItemStack(Items.BREAD,64));
        h.assertTrue(!s.terminal.inventory().vaultAvailable(),"Terminal without an adapter found storage");install(h,s);
        String before=PlayerTradeLogisticsNetwork.get(level).diagnostics(level);
        h.assertTrue(s.terminal.inventory().listing("minecraft:bread").units()==64,"Same-frequency barrel stock not visible without pipe");
        h.assertTrue(PlayerTradeLogisticsNetwork.get(level).diagnostics(level).equals(before),"Stock browsing initiated a topology search");
        var identity=ItemCargoIdentity.capture(new ItemStack(Items.BREAD),level.registryAccess());boolean rejected=false;
        try{s.terminal.inventory().transferVaultItems(identity,3,false);}catch(IllegalStateException expected){rejected=true;}
        h.assertTrue(rejected&&barrel.getItem(0).getCount()==64,"Disconnected transfer changed the barrel");
        h.assertTrue(PlayerTradeLogisticsTestFixture.link(s.terminal,s.entrance),"Could not wire tunnel");
        h.runAfterDelay(5,()->{
            var receipt=s.terminal.inventory().transferVaultItems(identity,7,false);h.assertTrue(barrel.getItem(0).getCount()==57,"Capability extraction failed");receipt.rollback();
            h.assertTrue(barrel.getItem(0).getCount()==64,"Item compensation failed");
            var network = PlayerTradeLogisticsNetwork.get(level);
            var origin = s.terminal.getBlockPos();
            var supplier = s.entrance.getBlockPos();
            var route = network.transferPath(origin, supplier);
            var terminalEntrance = TunnelNetworks.terminalEntrances(level, origin).getFirst().getBlockPos();
            h.assertTrue(route.size() >= 3 && route.getFirst().equals(terminalEntrance) && route.getLast().equals(supplier),
                "Delivery animation did not use the verified entrance-to-entrance route");
            for (int i = 2; i < route.size() - 1; i++) {
                var a = route.get(i - 1);
                var b = route.get(i);
                h.assertTrue(PlayerTradeTunnelConnections.linked(a, PlayerTradeTunnelConnections.effective(level, a),
                    b, PlayerTradeTunnelConnections.effective(level, b)), "Delivery path skipped a physical connection");
            }
            var frequency=s.entrance.networkId();s.entrance.configure(UUID.randomUUID());s.terminal.inventory().refreshVaultStock();
            h.assertTrue(!s.terminal.inventory().vaultAvailable(),"A physical pipe bypassed frequency isolation");
            h.assertTrue(network.transferPath(origin, supplier).isEmpty(), "An invalidated route could still be animated");
            s.entrance.configure(frequency);s.terminal.inventory().refreshVaultStock();
            h.assertTrue(s.terminal.inventory().listing("minecraft:bread").units()==64,"Restoring frequency lost stock");
            level.destroyBlock(s.entrance.getBlockPos(),false);
            h.assertTrue(!s.terminal.inventory().vaultAvailable(),"Removing adapter left storage linked");h.succeed();
        });
    }
    @GameTest(template = "rail_empty", timeoutTicks = 40, batch = "tunnel_wrench")
    public static void wrenchRecoversTunnelBlocksAndInvalidatesRoutes(GameTestHelper helper) {
        var setup = setup(helper, Blocks.BARREL);
        var level = helper.getLevel();
        var player = setup.player();
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        var origin = setup.terminal().getBlockPos();
        var entrance = setup.entrance().getBlockPos();
        helper.assertTrue(PlayerTradeLogisticsTestFixture.link(setup.terminal(), setup.entrance()), "Could not wire the barrel");
        var network = PlayerTradeLogisticsNetwork.get(level);
        helper.assertTrue(network.reachableForTransfer(level, origin).contains(entrance), "Initial tunnel route unavailable");
        var cut = network.transferPath(origin, entrance).get(1);
        var wrench = AllItems.WRENCH.asStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);

        for (var pos : List.of(cut, entrance)) {
            var state = level.getBlockState(pos);
            var item = state.getBlock().asItem();
            player.setPos(pos.getCenter().relative(Direction.NORTH, 2));
            var hit = new BlockHitResult(pos.getCenter().relative(Direction.UP, .5), Direction.UP, pos, false);
            player.setShiftKeyDown(false);
            player.gameMode.useItemOn(player, level, wrench, InteractionHand.MAIN_HAND, hit);
            helper.assertTrue(level.getBlockState(pos) == state, "Ordinary wrench click changed " + state);

            player.setShiftKeyDown(true);
            var result = player.gameMode.useItemOn(player, level, wrench, InteractionHand.MAIN_HAND, hit);
            helper.assertTrue(result.consumesAction() && level.isEmptyBlock(pos), "Wrench did not remove " + state);
            helper.assertTrue(player.getInventory().countItem(item) == 1
                && level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2)).isEmpty(),
                "Wrench must return exactly one item for " + state);
            helper.assertTrue(network.transferPath(origin, entrance).isEmpty(), "Removed block left a cached route");
        }

        helper.assertTrue(PlayerTradeStorageAccess.items(level, origin, false).isEmpty()
            && level.getBlockState(setup.storage()).is(Blocks.BARREL), "Removing the entrance did not unlink the intact barrel");
        helper.assertTrue(player.getInventory().items.stream().filter(stack -> stack.is(ModItems.LOGISTICS_TUNNEL_ENTRANCE.get()))
            .allMatch(stack -> LogisticsTunnelEntranceItem.frequency(stack) == null), "Recovered entrance retained its frequency");
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 40, batch = "reachable_warehouse_budget")
    public static void disconnectedSameFrequencyEntrancesDoNotConsumeTheTransferView(GameTestHelper helper) {
        var setup = setup(helper, Blocks.BARREL);
        var level = helper.getLevel();
        var origin = setup.terminal().getBlockPos();
        helper.assertTrue(PlayerTradeLogisticsTestFixture.link(setup.terminal(), setup.entrance()), "Could not wire the barrel");
        var state = ModBlocks.LOGISTICS_TUNNEL_ENTRANCE.get().defaultBlockState();
        // Put these on another plane with no connecting pipe. They belong only to the browsing view.
        for (int i = 0; i < PlayerTradeLogisticsNetwork.MAX_ENDPOINTS; i++) {
            var pos = helper.absolutePos(new BlockPos(i % 16, 5, i / 16));
            level.setBlock(pos, state, Block.UPDATE_ALL);
            ((LogisticsTunnelEntranceBlockEntity) level.getBlockEntity(pos)).configure(setup.entrance().networkId());
        }
        helper.assertTrue(TunnelNetworks.entrances(level, origin).isEmpty(), "Network browsing exceeded its endpoint budget");
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(PlayerTradeStorageAccess.items(level, origin, true).size() == 1,
                "Unreachable entrances suppressed a verified storage path");
            helper.succeed();
        });
    }

    @GameTest(template = "rail_empty", timeoutTicks = 40, batch = "typed_warehouse_routes")
    public static void entrancesFilterMixedStorageAndFollowAttachmentChanges(GameTestHelper helper) {
        var setup = setup(helper, Blocks.BARREL);
        var level = helper.getLevel();
        install(helper, setup);
        var origin = setup.terminal().getBlockPos();
        var itemEntrance = setup.entrance();

        var cauldron = helper.absolutePos(new BlockPos(8, 1, 15));
        level.setBlock(cauldron, Blocks.WATER_CAULDRON.defaultBlockState(), Block.UPDATE_ALL);
        var entranceBlock = ModBlocks.LOGISTICS_TUNNEL_ENTRANCE.get();
        level.setBlock(cauldron.north(), entranceBlock.defaultBlockState(), Block.UPDATE_ALL);
        var fluidEntrance = (LogisticsTunnelEntranceBlockEntity) level.getBlockEntity(cauldron.north());
        fluidEntrance.configure(itemEntrance.networkId());

        var penPos = helper.absolutePos(new BlockPos(15, 1, 5));
        var penBlock = ModBlocks.ENCLOSURE_CORE.get();
        var penState = penBlock.defaultBlockState().setValue(EnclosureCoreBlock.FACING, Direction.NORTH);
        level.setBlock(penPos, penState, Block.UPDATE_ALL);
        penBlock.setPlacedBy(level, penPos, penState, null, ItemStack.EMPTY);
        var pen = (EnclosureCoreBlockEntity) level.getBlockEntity(penPos);
        EnclosureTestFixture.fenceRectangle(level, penPos, 5, 5);
        var penEntrance = PlayerTradeLogisticsTestFixture.entrance(pen);
        helper.assertTrue(penEntrance != null, "Could not place the enclosure entrance");
        penEntrance.configure(itemEntrance.networkId());

        helper.assertTrue(itemEntrance.supportsStorage(PlayerWarehouseType.SOLID)
            && !itemEntrance.supportsStorage(PlayerWarehouseType.LIQUID)
            && fluidEntrance.supportsStorage(PlayerWarehouseType.LIQUID)
            && !fluidEntrance.supportsStorage(PlayerWarehouseType.SOLID)
            && penEntrance.enclosureStorage() == pen, "The entrance reported the wrong attached type");
        helper.assertTrue(PlayerTradeStorageAccess.items(level, origin, false).size() == 1
            && PlayerTradeStorageAccess.fluids(level, origin, false).size() == 1
            && PlayerTradeStorageAccess.enclosures(level, origin, false).stream().map(PlayerTradeStorageAccess.EnclosureStorage::core)
                .toList().equals(List.of(pen)), "A typed query returned an unrelated warehouse");

        level.setBlock(setup.storage(), Blocks.WATER_CAULDRON.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(PlayerTradeStorageAccess.items(level, origin, false).isEmpty()
            && PlayerTradeStorageAccess.fluids(level, origin, false).size() == 2,
            "Replacing the attached block left cached storage capabilities behind");

        var inlet = itemEntrance.getBlockPos();
        level.setBlock(inlet.west(), Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(inlet, itemEntrance.getBlockState().setValue(LogisticsTunnelEntranceBlock.FACING, Direction.EAST),
            Block.UPDATE_ALL);
        helper.assertTrue(PlayerTradeStorageAccess.items(level, origin, false).size() == 1
            && PlayerTradeStorageAccess.fluids(level, origin, false).size() == 1,
            "Rotating the entrance kept its previous attachment or interaction face");
        helper.succeed();
    }

    @GameTest(template="rail_empty",timeoutTicks=60,batch="network_copy")
    public static void copyingFrequencyPlacementPersistenceAndBlankDrops(GameTestHelper h){
        var s=setup(h,Blocks.AIR);var level=h.getLevel();var item=(LogisticsTunnelEntranceItem)ModItems.LOGISTICS_TUNNEL_ENTRANCE.get();
        var mounting=PlayerCargoTerminalBlock.Part.BOTTOM_BACK_RIGHT.position(s.terminal.getBlockPos(),Direction.NORTH);
        var blank=new ItemStack(item);s.player.setItemInHand(InteractionHand.MAIN_HAND,blank);
        var placedResult=s.player.gameMode.useItemOn(s.player,level,blank,InteractionHand.MAIN_HAND,new BlockHitResult(mounting.getCenter().relative(Direction.EAST,.5),Direction.EAST,mounting,false));
        h.assertTrue(placedResult.consumesAction()&&level.getBlockEntity(mounting.east()) instanceof LogisticsTunnelEntranceBlockEntity
            &&!(s.player.containerMenu instanceof cn.or15.cargoverse.menu.PlayerTradeInventoryMenu),"Terminal GUI intercepted entrance installation");
        var stack=new ItemStack(item,3);s.player.setItemInHand(InteractionHand.MAIN_HAND,stack);var at=s.entrance.getBlockPos();
        var copy=new UseOnContext(s.player,InteractionHand.MAIN_HAND,new BlockHitResult(at.getCenter(),Direction.NORTH,at,false));
        h.assertTrue(item.onItemUseFirst(stack,copy).consumesAction()&&LogisticsTunnelEntranceItem.frequency(stack).equals(s.entrance.networkId())&&item.isFoil(stack),"Entrance frequency copy failed");
        var floor=h.absolutePos(new BlockPos(3,1,3));level.setBlock(floor,Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);
        h.assertTrue(item.useOn(new UseOnContext(s.player,InteractionHand.MAIN_HAND,new BlockHitResult(floor.getCenter().add(0,.5,0),Direction.UP,floor,false))).consumesAction(),"Configured entrance placement failed");
        var placed=(LogisticsTunnelEntranceBlockEntity)level.getBlockEntity(floor.above());var frequency=placed.networkId();
        h.assertTrue(frequency.equals(s.entrance.networkId())&&stack.getCount()==2,"Placed entrance did not join copied network");
        var saved=placed.saveWithoutMetadata(level.registryAccess());placed.loadWithComponents(saved,level.registryAccess());placed.onLoad();
        h.assertTrue(placed.networkId().equals(frequency),"Network changed on reload");
        var drops=Block.getDrops(placed.getBlockState(),level,placed.getBlockPos(),placed);
        h.assertTrue(drops.size()==1&&drops.getFirst().is(item)&&LogisticsTunnelEntranceItem.frequency(drops.getFirst())==null,"Normal loot retained network metadata");
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,stack,data->data.putString("Other","kept"));
        h.assertTrue(item.use(level,s.player,InteractionHand.MAIN_HAND).getResult().consumesAction()&&LogisticsTunnelEntranceItem.frequency(stack)==null&&!item.isFoil(stack),"Air use did not clear held frequency");
        h.assertTrue(stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA).copyTag().getString("Other").equals("kept")&&placed.networkId().equals(frequency),"Clearing held item changed unrelated data or placed network");
        var other=floor.east(3);level.setBlock(other,Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);
        item.useOn(new UseOnContext(s.player,InteractionHand.MAIN_HAND,new BlockHitResult(other.getCenter().add(0,.5,0),Direction.UP,other,false)));
        h.assertTrue(level.getBlockEntity(other.above()) instanceof LogisticsTunnelEntranceBlockEntity fresh&&!fresh.networkId().equals(frequency),"Blank placement reused an old network");
        h.assertTrue(s.entrance.getBlockState().canSurvive(level,at),"Freestanding entrance requires a container");h.succeed();
    }
    @GameTest(template="rail_empty",timeoutTicks=80,batch="shared_network")
    public static void saleAndPurchaseTerminalsShareOneStorageAdapter(GameTestHelper h){
        var s=setup(h,Blocks.BARREL);var level=h.getLevel();install(h,s);
        var barrel=(BarrelBlockEntity)level.getBlockEntity(s.storage);barrel.setItem(0,new ItemStack(Items.BREAD,64));
        var pos=h.absolutePos(new BlockPos(10,1,16));var block=ModBlocks.PLAYER_CARGO_UNLOADER.get();var state=block.defaultBlockState();
        level.setBlock(pos,state,Block.UPDATE_ALL);block.setPlacedBy(level,pos,state,null,ItemStack.EMPTY);
        var buyer=(PlayerCargoTerminalBlockEntity)level.getBlockEntity(pos);
        h.assertTrue(PlayerTradeLogisticsTestFixture.link(s.terminal,s.entrance)&&PlayerTradeLogisticsTestFixture.link(buyer,s.entrance),"Could not wire both adapters");
        h.assertTrue(buyer.inventory().listing("minecraft:bread").units()==64&&s.terminal.inventory().listing("minecraft:bread").units()==64,"Same-frequency terminals did not share the barrel");
        h.runAfterDelay(6,()->{
            var identity=ItemCargoIdentity.capture(new ItemStack(Items.BREAD),level.registryAccess());
            s.terminal.inventory().transferVaultItems(identity,7,false);buyer.inventory().refreshVaultStock();
            h.assertTrue(buyer.inventory().listing("minecraft:bread").units()==57,"Shared stock was duplicated between terminals");
            buyer.inventory().transferVaultItems(identity,3,true);s.terminal.inventory().refreshVaultStock();
            h.assertTrue(s.terminal.inventory().listing("minecraft:bread").units()==60,"Purchase-side insertion was not visible at sale terminal");
            level.destroyBlock(TunnelNetworks.terminalEntrances(level,s.terminal.getBlockPos()).getFirst().getBlockPos(),false);
            h.assertTrue(!s.terminal.inventory().vaultAvailable()&&buyer.inventory().listing("minecraft:bread").units()==60,"Removing one terminal adapter disconnected the shared warehouse");h.succeed();
        });
    }
    @GameTest(template="rail_empty",timeoutTicks=80,batch="network_fluids")
    public static void cauldronUsesDiscreteMbAndRollsBackThroughTheSameRoute(GameTestHelper h){
        var s=setup(h,Blocks.WATER_CAULDRON);install(h,s);
        var inv=s.terminal.inventory();h.assertTrue(inv.fluidWarehouseRows().getFirst().units()==333,"One cauldron level should expose 333 mB");
        h.getLevel().setBlock(s.storage,Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL,3),Block.UPDATE_ALL);inv.refreshVaultStock();
        h.assertTrue(inv.fluidWarehouseRows().getFirst().units()==1000,"Full cauldron should expose one bucket");
        h.assertTrue(PlayerTradeLogisticsTestFixture.link(s.terminal,s.entrance),"Could not wire cauldron");
        h.runAfterDelay(5,()->{
            var id=cn.or15.cargoverse.cargo.fluid.FluidCargoIdentity.capture(new FluidStack(net.minecraft.world.level.material.Fluids.WATER,1000),h.getLevel().registryAccess());
            var receipt=inv.transferTankFluid(id,1000,false);h.assertTrue(h.getLevel().getBlockState(s.storage).is(Blocks.CAULDRON),"Cauldron was not drained");receipt.rollback();
            h.assertTrue(h.getLevel().getBlockState(s.storage).getValue(LayeredCauldronBlock.LEVEL)==3,"Cauldron rollback failed");h.succeed();
        });
    }
    @GameTest(template="rail_empty",timeoutTicks=40,batch="double_chest_projection")
    public static void twoEntrancesOnTheSameDoubleChestCountContentsOnce(GameTestHelper h){
        var s=setup(h,Blocks.CHEST);install(h,s);var level=h.getLevel();var right=s.storage.east();
        level.setBlock(s.storage,Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING,Direction.NORTH).setValue(ChestBlock.TYPE,net.minecraft.world.level.block.state.properties.ChestType.LEFT),Block.UPDATE_ALL);
        level.setBlock(right,Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING,Direction.NORTH).setValue(ChestBlock.TYPE,net.minecraft.world.level.block.state.properties.ChestType.RIGHT),Block.UPDATE_ALL);
        ((ChestBlockEntity)level.getBlockEntity(s.storage)).setItem(0,new ItemStack(Items.BREAD,10));((ChestBlockEntity)level.getBlockEntity(right)).setItem(0,new ItemStack(Items.BREAD,20));
        level.setBlock(right.north(),ModBlocks.LOGISTICS_TUNNEL_ENTRANCE.get().defaultBlockState(),Block.UPDATE_ALL);
        ((LogisticsTunnelEntranceBlockEntity)level.getBlockEntity(right.north())).configure(s.entrance.networkId());s.terminal.inventory().refreshVaultStock();
        h.assertTrue(s.terminal.inventory().listing("minecraft:bread").units()==30,"Double chest contents were duplicated or omitted");h.succeed();
    }
    @GameTest(template="rail_empty",timeoutTicks=40,batch="terminal_sockets")
    public static void onlyThePaintedTerminalSocketAcceptsAnEntrance(GameTestHelper h){
        for(var block:List.of((PlayerCargoTerminalBlock)ModBlocks.PLAYER_CONTAINER_LOADER.get(),(PlayerCargoTerminalBlock)ModBlocks.PLAYER_CARGO_UNLOADER.get()))
            for(var facing:Direction.Plane.HORIZONTAL)for(var part:block.parts())for(var side:Direction.values()) {
                var state=block.defaultBlockState().setValue(PlayerCargoTerminalBlock.FACING,facing).setValue(PlayerCargoTerminalBlock.PART,part);
                boolean sale=block.terminalType()==PlayerCargoTerminalType.LOADER;
                boolean expected=part==(sale?PlayerCargoTerminalBlock.Part.BOTTOM_BACK_RIGHT:PlayerCargoTerminalBlock.Part.BOTTOM_BACK_LEFT)&&side==(sale?facing.getClockWise():facing.getCounterClockWise());
                h.assertTrue(PlayerTradeLogisticsEndpoints.mountsEntrance(state,side)==expected&&!PlayerTradeLogisticsEndpoints.connects(state,side),"Terminal socket or direct-pipe policy incorrect");
            }
        h.succeed();
    }
    @GameTest(template="rail_empty",timeoutTicks=40,batch="generic_receipts")
    public static void plainCapabilitiesAndMultiTankCompensationDoNotRequireCreate(GameTestHelper h){
        var storage=new net.neoforged.neoforge.items.ItemStackHandler(2){@Override protected int getStackLimit(int slot,ItemStack stack){return 1000;}};storage.setStackInSlot(0,new ItemStack(Items.BREAD,200));
        net.neoforged.neoforge.items.IItemHandler plain=new net.neoforged.neoforge.items.IItemHandler(){
            public int getSlots(){return 2;}public ItemStack getStackInSlot(int s){return storage.getStackInSlot(s);}public ItemStack insertItem(int s,ItemStack stack,boolean sim){return storage.insertItem(s,stack,sim);}public ItemStack extractItem(int s,int n,boolean sim){return storage.extractItem(s,n,sim);}public int getSlotLimit(int s){return 1000;}public boolean isItemValid(int s,ItemStack stack){return true;}
        };
        var items=VaultItemTransfer.execute(plain,new ItemStack(Items.BREAD),150,false);items.rollback();h.assertTrue(storage.getStackInSlot(0).getCount()==200,"Plain item handler could not compensate");
        var a=new net.neoforged.neoforge.fluids.capability.templates.FluidTank(1000);var b=new net.neoforged.neoforge.fluids.capability.templates.FluidTank(1000);
        IFluidHandler combined=new IFluidHandler(){
            public int getTanks(){return 2;}public FluidStack getFluidInTank(int n){return (n==0?a:b).getFluidInTank(0);}public int getTankCapacity(int n){return 1000;}public boolean isFluidValid(int n,FluidStack f){return true;}
            public int fill(FluidStack f,FluidAction action){int first=a.fill(f,action);return first+(first<f.getAmount()?b.fill(f.copyWithAmount(f.getAmount()-first),action):0);}
            public FluidStack drain(FluidStack f,FluidAction action){int first=a.drain(f,action).getAmount();int next=first<f.getAmount()?b.drain(f.copyWithAmount(f.getAmount()-first),action).getAmount():0;return f.copyWithAmount(first+next);}
            public FluidStack drain(int n,FluidAction action){var f=a.getFluid();if(f.isEmpty())f=b.getFluid();return f.isEmpty()?FluidStack.EMPTY:drain(f.copyWithAmount(n),action);}
        };
        var fluid=new FluidStack(net.minecraft.world.level.material.Fluids.WATER,1500);
        var fill=TankFluidTransfer.execute(List.of(combined),fluid,1500,true);fill.rollback();h.assertTrue(a.isEmpty()&&b.isEmpty(),"Multi-tank fill compensation failed");
        h.succeed();
    }
}
