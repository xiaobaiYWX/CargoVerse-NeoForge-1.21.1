package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.block.PlayerCargoTerminalBlock;
import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.menu.PlayerCargoSalesMenu;
import cn.or15.cargoverse.playertrade.*;
import cn.or15.cargoverse.registry.ModBlocks;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.UUID;

@GameTestHolder("cargoverse_transport")
@PrefixGameTestTemplate(false)
public final class PlayerCargoSalesGameTests {
    @GameTest(template="rail_empty",timeoutTicks=60)
    public static void allFacingsHaveFixedAreasNoMastAndOnlyTheAuthoredInlet(GameTestHelper h) {
        var level = h.getLevel(); var root = h.absolutePos(new BlockPos(12,1,12));
        for (var block : java.util.List.of((PlayerCargoTerminalBlock)ModBlocks.PLAYER_CONTAINER_LOADER.get(),
                (PlayerCargoTerminalBlock)ModBlocks.PLAYER_CARGO_UNLOADER.get())) for (var facing : Direction.Plane.HORIZONTAL) {
            var state = block.defaultBlockState().setValue(PlayerCargoTerminalBlock.FACING,facing);
            level.setBlock(root,state,Block.UPDATE_ALL);block.setPlacedBy(level,root,state,null,ItemStack.EMPTY);
            var terminal = (PlayerCargoTerminalBlockEntity)level.getBlockEntity(root);
            h.assertTrue(terminal.isAreaUsable() && !((Object)terminal instanceof cn.or15.cargoverse.playertrade.PlayerTradeAreaController),"Loading area still required rods");
            h.assertTrue(terminal.areaBounds().getXsize()==16 && terminal.areaBounds().getZsize()==16
                && terminal.areaBounds().getYsize()==8,"Fixed volume changed with facing");
            int ports = 0;
            for (var part : block.parts()) {
                var at = part.position(root,facing); var member = level.getBlockState(at);
                var shape = member.getCollisionShape(level,at);
                if (!shape.isEmpty()) h.assertTrue(shape.bounds().minX>=-1e-8 && shape.bounds().minY>=-1e-8
                    && shape.bounds().minZ>=-1e-8 && shape.bounds().maxX<=1+1e-8 && shape.bounds().maxY<=1+1e-8
                    && shape.bounds().maxZ<=1+1e-8,"Collision escaped its local cell");
                for (var direction : Direction.values()) if (PlayerTradeLogisticsEndpoints.connects(member,direction)) {
                    ports++;
                    boolean mirrored = block.terminalType() == PlayerCargoTerminalType.LOADER;
                    h.assertTrue(part == (mirrored ? PlayerCargoTerminalBlock.Part.BOTTOM_BACK_RIGHT : PlayerCargoTerminalBlock.Part.BOTTOM_BACK_LEFT)
                        && direction == (mirrored ? facing.getClockWise() : facing.getCounterClockWise()), "Wrong authored inlet face");
                }
            }
            h.assertTrue(ports==1,"Terminal has multiple inlets");
            h.assertTrue(PlayerTradeAreaFormationService.form(level,root)!=PlayerTradeAreaFormationService.Result.SUCCESS,
                "Fixed terminal participated in marker formation");
            level.removeBlock(root,false);
        }
        h.succeed();
    }
    @GameTest(template="rail_empty",timeoutTicks=80,batch="player_sales_gui")
    public static void browsingNeedsNoContainerAndAlignmentRequiresLiveManagementPermission(GameTestHelper h) {
        var setup = PlayerTradeVaultGameTests.setup(h); var level = h.getLevel(); var core = setup.core();
        var root = h.absolutePos(new BlockPos(7,1,0)); var block = (PlayerCargoTerminalBlock)ModBlocks.PLAYER_CONTAINER_LOADER.get();
        level.setBlock(root,block.defaultBlockState(),Block.UPDATE_ALL);
        block.setPlacedBy(level,root,block.defaultBlockState(),null,ItemStack.EMPTY);
        var terminal = (PlayerCargoTerminalBlockEntity)level.getBlockEntity(root);
        h.assertTrue(PlayerTradeLogisticsTestFixture.connect(terminal,core),"Player sales terminal could not bind");
        h.runAfterDelay(4,()->{
            h.assertTrue(PlayerTradeLogisticsTestFixture.connect(setup.receiver(),core),"Warehouse could not bind");
            setup.vault().getInventoryOfBlock().setStackInSlot(0,new ItemStack(Items.BREAD,65));core.refreshVaultStock();
            var good = CargoDataReloadListener.INSTANCE.get().good(ResourceLocation.parse("minecraft:bread")).orElseThrow();
            terminal.inventory().configureWarehouseItemOffer(good.identity(),new cn.or15.cargoverse.playertrade.item.ItemTradeOffer(0,7,false,true));
            var owner = FakePlayerFactory.get(level,new GameProfile(core.ownerId(),"SalesOwner"));
            var guest = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"SalesGuest"));
            owner.setPos(root.getCenter());guest.setPos(root.getCenter());
            var menu = new PlayerCargoSalesMenu(41,guest.getInventory(),terminal);menu.broadcastChanges();
            h.assertTrue(menu.slots.isEmpty() && menu.rows().stream().anyMatch(row->row.key().equals(good.id().toString())
                && row.stock()==65 && row.operationStep()==64),"Catalogue hid goods without a container: rows="+menu.rows()+", offers="+terminal.saleOffers()+", bound="+terminal.core()+", net="+PlayerTradeLogisticsNetwork.get(level).diagnostics(level));
            h.assertTrue(menu.select(guest,good.id().toString()) && terminal.loaderDisplay().hasCargo()
                && !terminal.loaderDisplay().hasContainer(),"Public selection required a compatible container");
            var original = terminal.areaBounds();
            guest.containerMenu=menu;
            h.assertTrue(!new cn.or15.cargoverse.network.PlayerCargoAreaAlignmentPacket(menu.containerId,0).apply(guest)
                && terminal.areaAlignment()==PlayerCargoArea.Alignment.CENTER,"Public catalogue changed alignment");
            h.assertTrue(terminal.setAreaAlignment(owner,PlayerCargoArea.Alignment.LEFT)
                && !terminal.areaBounds().equals(original),"Owner could not move the loading area");
            core.addManager(guest.getUUID(),"SalesGuest");
            h.assertTrue(!new cn.or15.cargoverse.network.PlayerCargoAreaAlignmentPacket(menu.containerId,2).apply(guest),"Manager changed area through public catalogue");
            var admin=new cn.or15.cargoverse.menu.PlayerTradeInventoryMenu(42,guest.getInventory(),terminal);guest.containerMenu=admin;
            h.assertTrue(new cn.or15.cargoverse.network.PlayerCargoAreaAlignmentPacket(admin.containerId,2).apply(guest)
                && terminal.areaAlignment()==PlayerCargoArea.Alignment.RIGHT,"Administrator editor could not align");
            core.removeManager(guest.getUUID());
            h.assertTrue(!new cn.or15.cargoverse.network.PlayerCargoAreaAlignmentPacket(admin.containerId,1).apply(guest)
                && terminal.areaAlignment()==PlayerCargoArea.Alignment.RIGHT,"Revoked manager retained authority");
            guest.containerMenu=guest.inventoryMenu;
            var saved = terminal.saveWithoutMetadata(level.registryAccess());
            h.assertTrue(saved.getString("LoadingAlignment").equals("RIGHT") && !saved.contains("AreaId")
                && !saved.contains("AreaCorners") && !saved.contains("TransferFlight"),"Fixed geometry or transient animation persisted as marker data");
            terminal.loadWithComponents(saved,level.registryAccess());
            h.assertTrue(terminal.areaAlignment()==PlayerCargoArea.Alignment.RIGHT && terminal.isAreaUsable(),"Alignment did not survive reload");
            h.assertTrue(setup.vault().getInventoryOfBlock().getStackInSlot(0).getCount()==65,"GUI selection moved warehouse goods");
            h.succeed();
        });
    }
}
