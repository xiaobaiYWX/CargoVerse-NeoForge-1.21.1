package cn.or15.cargoverse.playertrade;
import cn.or15.cargoverse.block.*;
import cn.or15.cargoverse.blockentity.*;
import cn.or15.cargoverse.registry.*;
import cn.or15.cargoverse.item.TunnelLinkerItem;
import cn.or15.cargoverse.cargo.item.ItemCargoIdentity;
import com.mojang.authlib.GameProfile;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.*;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.fluids.capability.*;

@GameTestHolder("cargoverse_storage_links") @PrefixGameTestTemplate(false)
public final class TunnelStorageLinkGameTests {
    private record Setup(PlayerCargoTerminalBlockEntity terminal,LogisticsTunnelEntranceBlockEntity entrance,ServerPlayer player,BlockPos storage){}
    private static Setup setup(GameTestHelper h,Block storage){
        var level=h.getLevel();var pos=h.absolutePos(new BlockPos(10,1,4));var block=ModBlocks.PLAYER_CONTAINER_LOADER.get();var state=block.defaultBlockState();
        level.setBlock(pos,state,Block.UPDATE_ALL);block.setPlacedBy(level,pos,state,null,ItemStack.EMPTY);
        var terminal=(PlayerCargoTerminalBlockEntity)level.getBlockEntity(pos);
        var at=h.absolutePos(new BlockPos(8,1,10));level.setBlock(at,storage.defaultBlockState(),Block.UPDATE_ALL);
        var inlet=at.north();level.setBlock(inlet,ModBlocks.LOGISTICS_TUNNEL_ENTRANCE.get().defaultBlockState(),Block.UPDATE_ALL);
        var entrance=(LogisticsTunnelEntranceBlockEntity)level.getBlockEntity(inlet);
        var player=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"LinkManager"));player.setPos(pos.getCenter());
        return new Setup(terminal,entrance,player,at);
    }
    private static void install(GameTestHelper h,Setup s){
        s.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ModItems.TUNNEL_LINKER.get()));
        var item=(TunnelLinkerItem)ModItems.TUNNEL_LINKER.get();var pos=s.terminal.getBlockPos();
        h.assertTrue(item.onItemUseFirst(s.player.getMainHandItem(),new UseOnContext(s.player,InteractionHand.MAIN_HAND,new BlockHitResult(pos.getCenter(),Direction.NORTH,pos,false))).consumesAction(),"Address recording was not handled");
        h.assertTrue(TunnelLinkerItem.target(s.player.getMainHandItem()).id().equals(s.terminal.inventory().id()),"Wrong terminal identity recorded");
        h.assertTrue(item.isFoil(s.player.getMainHandItem()), "Tuned linker has no glint");
        var inlet=s.entrance.getBlockPos();
        h.assertTrue(item.useOn(new UseOnContext(s.player,InteractionHand.MAIN_HAND,new BlockHitResult(inlet.getCenter().add(0,0.5,0),Direction.UP,inlet,false))).consumesAction(), "Linker placement failed");
        h.assertTrue(h.getLevel().getBlockEntity(inlet.above()) instanceof TunnelLinkerBlockEntity linker && linker.targets(s.terminal.getBlockPos(),s.terminal.inventory().id()) && s.player.getMainHandItem().isEmpty(), "Linker was not independently placed above entrance");
    }
    @GameTest(template="rail_empty",timeoutTicks=80,batch="explicit_items")
    public static void barrelStockVisibleWithoutPipesAndTransfersRequireARealRoute(GameTestHelper h){
        var s=setup(h,Blocks.BARREL);var barrel=(BarrelBlockEntity)h.getLevel().getBlockEntity(s.storage);barrel.setItem(0,new ItemStack(Items.BREAD,64));
        h.assertTrue(!s.terminal.inventory().vaultAvailable(),"Unlinked storage was discovered through geometry");install(h,s);
        String before=PlayerTradeLogisticsNetwork.get(h.getLevel()).diagnostics(h.getLevel());
        h.assertTrue(s.terminal.inventory().listing("minecraft:bread").units()==64,"Explicit barrel stock not visible without pipe");
        h.assertTrue(PlayerTradeLogisticsNetwork.get(h.getLevel()).diagnostics(h.getLevel()).equals(before),"Stock browsing initiated a topology search");
        var identity=ItemCargoIdentity.capture(new ItemStack(Items.BREAD),h.getLevel().registryAccess());boolean rejected=false;
        try{s.terminal.inventory().transferVaultItems(identity,3,false);}catch(IllegalStateException expected){rejected=true;}
        h.assertTrue(rejected&&barrel.getItem(0).getCount()==64,"Disconnected transfer changed the barrel");
        h.assertTrue(PlayerTradeLogisticsTestFixture.link(s.terminal,s.entrance),"Could not wire tunnel");
        h.runAfterDelay(5,()->{
            var receipt=s.terminal.inventory().transferVaultItems(identity,7,false);h.assertTrue(barrel.getItem(0).getCount()==57,"Capability extraction failed");receipt.rollback();
            h.assertTrue(barrel.getItem(0).getCount()==64,"Item compensation failed");
            var deviceId=s.terminal.inventory().id();var terminalTag=s.terminal.saveWithoutMetadata(h.getLevel().registryAccess());s.terminal.loadWithComponents(terminalTag,h.getLevel().registryAccess());
            h.assertTrue(s.terminal.inventory().id().equals(deviceId),"Terminal identity was lost on reload");
            var pos=s.entrance.getBlockPos().above();var linker=(TunnelLinkerBlockEntity)h.getLevel().getBlockEntity(pos);
            var saved=linker.saveWithoutMetadata(h.getLevel().registryAccess());linker.loadWithComponents(saved,h.getLevel().registryAccess());linker.onLoad();
            h.assertTrue(linker.targets(s.terminal.getBlockPos(),s.terminal.inventory().id()),"Placed address did not survive reload");
            var drops=Block.getDrops(linker.getBlockState(),h.getLevel(),pos,linker);
            h.assertTrue(drops.size()==1 && drops.getFirst().is(ModItems.TUNNEL_LINKER.get()) && TunnelLinkerItem.target(drops.getFirst())==null,"Normal break loot retained a frequency or lost the linker");
            h.getLevel().destroyBlock(pos,true);
            h.assertTrue(!s.terminal.inventory().vaultAvailable(),"Breaking left the inventory linked");h.succeed();
        });
    }
    @GameTest(template="rail_empty",timeoutTicks=80,batch="explicit_fluids")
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
    @GameTest(template="rail_empty",timeoutTicks=40,batch="link_lifecycle")
    public static void entranceSurvivesWithoutSupportAndReplacementTerminalCannotInheritLinks(GameTestHelper h){
        var s=setup(h,Blocks.AIR);install(h,s);var level=h.getLevel();
        var placement=new net.minecraft.world.item.context.BlockPlaceContext(s.player,InteractionHand.MAIN_HAND,new ItemStack(ModItems.LOGISTICS_TUNNEL_ENTRANCE.get()),new BlockHitResult(s.entrance.getBlockPos().getCenter(),Direction.UP,s.entrance.getBlockPos(),false));
        h.assertTrue(ModBlocks.LOGISTICS_TUNNEL_ENTRANCE.get().getStateForPlacement(placement).getValue(LogisticsTunnelEntranceBlock.FACING).getAxis().isHorizontal(),"Floor placement points the tunnel inlet vertically");
        h.assertTrue(s.entrance.getBlockState().canSurvive(level,s.entrance.getBlockPos()),"Freestanding entrance still requires storage support");
        var old=s.terminal.inventory().id();var pos=s.terminal.getBlockPos();var state=s.terminal.getBlockState();
        level.removeBlock(pos,false);level.setBlock(pos,state,Block.UPDATE_ALL);state.getBlock().setPlacedBy(level,pos,state,null,ItemStack.EMPTY);
        var replacement=(PlayerCargoTerminalBlockEntity)level.getBlockEntity(pos);
        h.assertTrue(!replacement.inventory().id().equals(old)&&TunnelStorageLinks.get(level).entrances(level,pos,replacement.inventory().id()).isEmpty(),"Replacement terminal inherited old address links");
        h.runAfterDelay(3,()->{h.assertTrue(level.getBlockEntity(s.entrance.getBlockPos())==s.entrance,"Unsupported entrance disappeared");h.succeed();});
    }
    @GameTest(template="rail_empty",timeoutTicks=40,batch="double_chest_projection")
    public static void twoEntrancesOnTheSameDoubleChestCountContentsOnce(GameTestHelper h){
        var s=setup(h,Blocks.CHEST);install(h,s);var level=h.getLevel();var right=s.storage.east();
        level.setBlock(s.storage,Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING,Direction.NORTH).setValue(ChestBlock.TYPE,net.minecraft.world.level.block.state.properties.ChestType.LEFT),Block.UPDATE_ALL);
        level.setBlock(right,Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING,Direction.NORTH).setValue(ChestBlock.TYPE,net.minecraft.world.level.block.state.properties.ChestType.RIGHT),Block.UPDATE_ALL);
        ((ChestBlockEntity)level.getBlockEntity(s.storage)).setItem(0,new ItemStack(Items.BREAD,10));
        ((ChestBlockEntity)level.getBlockEntity(right)).setItem(0,new ItemStack(Items.BREAD,20));
        level.setBlock(right.north(),ModBlocks.LOGISTICS_TUNNEL_ENTRANCE.get().defaultBlockState(),Block.UPDATE_ALL);
        var other=(LogisticsTunnelEntranceBlockEntity)level.getBlockEntity(right.north());
        var stack=new ItemStack(ModItems.TUNNEL_LINKER.get());TunnelLinkerItem.configure(stack,s.terminal);s.player.setItemInHand(InteractionHand.MAIN_HAND,stack);
        var p=other.getBlockPos();
        h.assertTrue(ModItems.TUNNEL_LINKER.get().useOn(new UseOnContext(s.player,InteractionHand.MAIN_HAND,new BlockHitResult(p.getCenter().add(0,0.5,0),Direction.UP,p,false))).consumesAction(),"Second linker placement failed");s.terminal.inventory().refreshVaultStock();
        h.assertTrue(s.terminal.inventory().listing("minecraft:bread").units()==30,"Double chest contents were duplicated or omitted");h.succeed();
    }
    @GameTest(template="rail_empty",timeoutTicks=60,batch="linker_mounting")
    public static void linkerMountsOutsideAllSixFacesAndAirUseClearsOnlyHeldAddress(GameTestHelper h) {
        var s=setup(h,Blocks.BARREL);var level=h.getLevel();
        ((BarrelBlockEntity)level.getBlockEntity(s.storage)).setItem(0,new ItemStack(Items.BREAD,21));
        var item=(TunnelLinkerItem)ModItems.TUNNEL_LINKER.get();
        for(var direction:Direction.values()) {
            var inlet=h.absolutePos(new BlockPos(3,3,3));
            level.setBlock(inlet,ModBlocks.LOGISTICS_TUNNEL_ENTRANCE.get().defaultBlockState(),Block.UPDATE_ALL);
            var stack=new ItemStack(item);TunnelLinkerItem.configure(stack,s.terminal);s.player.setItemInHand(InteractionHand.MAIN_HAND,stack);
            var context=new UseOnContext(s.player,InteractionHand.MAIN_HAND,new BlockHitResult(inlet.getCenter().relative(direction,0.5),direction,inlet,false));
            h.assertTrue(item.onItemUseFirst(stack,context)==InteractionResult.PASS,"Entrance intercepted ordinary placement");
            h.assertTrue(item.useOn(context).consumesAction(),"Could not place on "+direction);
            var pos=inlet.relative(direction);var linker=(TunnelLinkerBlockEntity)level.getBlockEntity(pos);
            h.assertTrue(linker!=null && linker.supportPosition().equals(inlet) && linker.entrance().getBlockPos().equals(inlet),"Wrong mounting face for "+direction);
            var bounds=linker.getBlockState().getShape(level,pos).bounds();
            h.assertTrue(bounds.minX>=0 && bounds.minY>=0 && bounds.minZ>=0 && bounds.maxX<=1 && bounds.maxY<=1 && bounds.maxZ<=1,"Linker collision extends into neighbouring blocks");
            level.destroyBlock(pos,false);
        }
        install(h,s);
        var held=new ItemStack(item);TunnelLinkerItem.configure(held,s.terminal);
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,held,t->t.putString("Unrelated","kept"));
        s.player.setItemInHand(InteractionHand.MAIN_HAND,held);
        h.assertTrue(item.use(level,s.player,InteractionHand.MAIN_HAND).getResult().consumesAction() && !item.isFoil(held) && TunnelLinkerItem.target(held)==null,"Air use did not clear frequency/glint");
        h.assertTrue(held.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA).copyTag().getString("Unrelated").equals("kept"),"Air use removed unrelated item data");
        h.assertTrue(s.terminal.inventory().listing("minecraft:bread").units()==21,"Clearing held address affected placed linkers");
        var free=h.absolutePos(new BlockPos(4,1,14));level.setBlock(free,Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);
        h.assertTrue(item.useOn(new UseOnContext(s.player,InteractionHand.MAIN_HAND,new BlockHitResult(free.getCenter().add(0,0.5,0),Direction.UP,free,false))).consumesAction(),"Untuned linker could not be freely placed");
        h.assertTrue(level.getBlockEntity(free.above()) instanceof TunnelLinkerBlockEntity blank && !blank.configured() && blank.entrance()==null,"Unconfigured freestanding linker unexpectedly connected storage");
        h.runAfterDelay(3,()->{
            h.assertTrue(s.entrance.getBlockState().getValue(LogisticsTunnelEntranceBlock.BOUND),"Entrance did not light up");
            var mounted=s.entrance.getBlockPos().above();s.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(com.simibubi.create.AllItems.WRENCH.get()));
            var wrench=new UseOnContext(s.player,InteractionHand.MAIN_HAND,new BlockHitResult(mounted.getCenter(),Direction.UP,mounted,false));
            ((com.simibubi.create.content.equipment.wrench.IWrenchable)ModBlocks.TUNNEL_LINKER.get()).onSneakWrenched(level.getBlockState(mounted),wrench);
            h.assertTrue(level.getBlockState(mounted).isAir() && !s.terminal.inventory().vaultAvailable(),"Wrench did not remove linker/index");
            h.runAfterDelay(2,()->{h.assertTrue(!s.entrance.getBlockState().getValue(LogisticsTunnelEntranceBlock.BOUND),"Entrance stayed lit after wrench removal");h.succeed();});
        });
    }
    @GameTest(template="rail_empty",timeoutTicks=40,batch="shared_inlet")
    public static void oneEntranceSupportsSeveralIndependentTerminalAddresses(GameTestHelper h) {
        var s=setup(h,Blocks.BARREL);install(h,s);var level=h.getLevel();
        ((BarrelBlockEntity)level.getBlockEntity(s.storage)).setItem(0,new ItemStack(Items.BREAD,13));
        var p=h.absolutePos(new BlockPos(16,1,4));var block=ModBlocks.PLAYER_CARGO_UNLOADER.get();var state=block.defaultBlockState();
        level.setBlock(p,state,Block.UPDATE_ALL);block.setPlacedBy(level,p,state,null,ItemStack.EMPTY);
        var other=(PlayerCargoTerminalBlockEntity)level.getBlockEntity(p);
        h.assertTrue(PlayerTradeLogisticsTestFixture.address(other,s.entrance)==s.entrance,"Shared entrance was replaced");
        h.assertTrue(s.terminal.inventory().listing("minecraft:bread").units()==13 && other.inventory().listing("minecraft:bread").units()==13,"Multiple terminal addresses did not share storage");
        // A duplicate address on a second face still projects the same storage just once.
        var pos=s.entrance.getBlockPos().west();level.setBlock(pos,ModBlocks.TUNNEL_LINKER.get().defaultBlockState().setValue(TunnelLinkerBlock.FACING,Direction.WEST),Block.UPDATE_ALL);
        ((TunnelLinkerBlockEntity)level.getBlockEntity(pos)).configure(new TunnelLinkerItem.Target(level.dimension().location().toString(),s.terminal.getBlockPos(),s.terminal.inventory().id()));
        s.terminal.inventory().refreshVaultStock();h.assertTrue(s.terminal.inventory().listing("minecraft:bread").units()==13,"Duplicate linker counted the inlet twice");h.succeed();
    }
    @GameTest(template="rail_empty",timeoutTicks=40,batch="mirrored_terminal_ports")
    public static void playerSalesPortFollowsMirroredModelWithoutMovingAcquisitionPort(GameTestHelper h) {
        for (var type : PlayerCargoTerminalType.values()) {
            var block = type == PlayerCargoTerminalType.LOADER ? ModBlocks.PLAYER_CONTAINER_LOADER.get() : ModBlocks.PLAYER_CARGO_UNLOADER.get();
            for (var facing : Direction.Plane.HORIZONTAL) for (var part : PlayerCargoTerminalBlock.Part.values()) {
                var state = block.defaultBlockState().setValue(PlayerCargoTerminalBlock.FACING, facing).setValue(PlayerCargoTerminalBlock.PART, part);
                for (var side : Direction.values()) {
                    boolean expected = type == PlayerCargoTerminalType.LOADER
                        ? part == PlayerCargoTerminalBlock.Part.BOTTOM_BACK_RIGHT && side == facing.getClockWise()
                        : part == PlayerCargoTerminalBlock.Part.BOTTOM_BACK_LEFT && side == facing.getCounterClockWise();
                    h.assertTrue(PlayerTradeLogisticsEndpoints.connects(state, side) == expected,
                        "Port differs from authored terminal side: " + type + " " + facing + " " + part + " " + side);
                }
            }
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
