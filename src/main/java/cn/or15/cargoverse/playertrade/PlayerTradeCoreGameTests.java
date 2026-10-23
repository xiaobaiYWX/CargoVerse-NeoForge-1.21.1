package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.menu.PlayerTradeCoreMenu;
import cn.or15.cargoverse.item.VoidSettlementUnitItem;
import cn.or15.cargoverse.registry.ModItems;
import cn.or15.cargoverse.cargo.item.ItemCargoIdentity;
import cn.or15.cargoverse.playertrade.item.ItemTradeOffer;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cargoverse")
@PrefixGameTestTemplate(false)
public final class PlayerTradeCoreGameTests {
    @GameTest(template="rail_empty", timeoutTicks=40, batch="core_deregistration")
    public static void deregistrationClearsIdentityLinksAndOffersButPreservesItemsAndWallet(GameTestHelper helper) {
        var setup = PlayerTradeVaultGameTests.setup(helper);
        var core = setup.core();
        var level = helper.getLevel();
        var owner = FakePlayerFactory.get(level, new GameProfile(core.ownerId(), "CoreOwner"));
        var manager = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "CoreManager"));
        owner.setPos(Vec3.atCenterOf(core.getBlockPos()));
        manager.setPos(owner.position());
        core.addManager(manager.getUUID(),"CoreManager");
        var staleMenu = new PlayerTradeCoreMenu(21, owner.getInventory(),core);
        var managerMenu = new PlayerTradeCoreMenu(22, manager.getInventory(),core);
        helper.assertTrue(staleMenu.stillValid(owner) && !managerMenu.stillValid(manager),
            "Core access did not remain owner-exclusive");
        helper.assertTrue(!PlayerTradePermissionService.open(manager,core),
            "A delegated manager opened the core editor");
        helper.assertTrue(!core.setOwner(manager.getUUID(),"CoreManager"),"Owner was overwritten without deregistration");
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(setup.receiver(), core),"Receiver did not bind");
            setup.vault().getInventoryOfBlock().setStackInSlot(0,new ItemStack(Items.WHEAT,32));
            var wheat = ItemCargoIdentity.capture(new ItemStack(Items.WHEAT),level.registryAccess());
            core.configureWarehouseItemOffer(wheat,new ItemTradeOffer(2,4,true,true));
            var wallet = new ItemStack(ModItems.VOID_SETTLEMENT_UNIT.get());
            VoidSettlementUnitItem.setBalance(wallet,1234);
            helper.assertTrue(core.installSettlementUnit(wallet),"Wallet not installed");
            var oldId = core.tradePointId();
            var oldOwner = core.ownerId();
            var returned = core.deregister();
            helper.assertTrue(VoidSettlementUnitItem.balance(returned)==1234 && !core.hasSettlementUnit(),
                "Deregistration lost or duplicated the value-bearing wallet");
            helper.assertTrue(!core.hasOwner() && !core.isAvailable() && !core.isOpen()
                && core.managerSnapshot().isEmpty() && core.connectionTargets().isEmpty()
                && !oldId.equals(core.tradePointId()) && !PlayerTradePointSavedData.get(level).contains(oldId)
                && PlayerTradePointSavedData.get(level).countOwned(oldOwner)==0,
                "Deregistration left identity, permissions, bindings, quota or trading active");
            helper.assertTrue(setup.receiver().tradePointId()==null
                && PlayerTradeStorageSavedData.get(level).resolve(level,oldId, PlayerWarehouseType.SOLID).isEmpty()
                && setup.vault().getInventoryOfBlock().getStackInSlot(0).getCount()==32,
                "Vault items were deleted or receiver was still bound");
            helper.assertTrue(!staleMenu.stillValid(owner)
                && !staleMenu.accepts(owner,21,oldId),"Old menu survived identity replacement");
            helper.assertTrue(core.saveWithoutMetadata(level.registryAccess()).getCompound("TradeOffers")
                .getList("Offers",net.minecraft.nbt.Tag.TAG_COMPOUND).isEmpty(),"Old quotes survived deregistration");
            helper.assertTrue(core.setOwner(manager.getUUID(),"NewOwner")
                && core.managerSnapshot().isEmpty() && !core.hasSettlementUnit(),"Fresh registration inherited old state");
            helper.succeed();
        });
    }
    @GameTest(template="rail_empty", timeoutTicks=25, batch="core_session_identity")
    public static void sessionsRecheckDistanceIdentityAndConcurrentOwnership(GameTestHelper helper) {
        var setup = PlayerTradeVaultGameTests.setup(helper);
        var core = setup.core();
        core.deregister();
        var level = helper.getLevel();
        var a = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"CoreClaimantA"));
        var b = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"CoreClaimantB"));
        a.setPos(Vec3.atCenterOf(core.getBlockPos())); b.setPos(a.position());
        var first = new PlayerTradeCoreMenu(12,a.getInventory(),core);
        var competing = new PlayerTradeCoreMenu(13,b.getInventory(),core);
        helper.assertTrue(first.stillValid(a) && competing.stillValid(b),"Unclaimed core was not accessible");
        helper.assertTrue(core.setOwner(a.getUUID(),"CoreClaimantA"),"Claim failed");
        helper.assertTrue(!competing.stillValid(b),"Competing claim retained ownership authority");
        helper.assertTrue(!first.accepts(a,13,core.tradePointId())
            && !first.accepts(a,12,UUID.randomUUID()),"Forged session identity accepted");
        first.rename("  New Port  ");
        helper.assertTrue(core.tradePointDisplayName().equals("New Port"),"Owner could not rename");
        a.setPos(a.position().add(10,0,0));
        first.rename("Distant rename");
        helper.assertTrue(!first.stillValid(a) && core.tradePointDisplayName().equals("New Port"),
            "Distant session still mutated the core");
        helper.succeed();
    }

    @GameTest(template="rail_empty", timeoutTicks=30, batch="core_hold_quota")
    public static void quotaRejectsHoldAtStartAndCancelsAnAlreadyAcknowledgedHold(GameTestHelper helper) {
        // Exercise a one-slot boundary independently of the server's configured/default quota.
        var quota = cn.or15.cargoverse.config.CargoVerseConfig.playerTradePointMaxPerOwner;
        int previous = quota.get();
        quota.set(1);
        try {
            var setup = PlayerTradeVaultGameTests.setup(helper);
            var level = helper.getLevel();
            var owner = FakePlayerFactory.get(level,new GameProfile(setup.core().ownerId(),"CoreQuota"));
            var block = cn.or15.cargoverse.registry.ModBlocks.PLAYER_TRADE_POINT.get();
            var pos = setup.core().getBlockPos().east(4);
            var state = block.defaultBlockState();
            level.setBlock(pos,state,net.minecraft.world.level.block.Block.UPDATE_ALL);
            block.setPlacedBy(level,pos,state,null,ItemStack.EMPTY);
            var unclaimed = (cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity)level.getBlockEntity(pos);
            owner.setPos(Vec3.atCenterOf(pos));
            var menu = new PlayerTradeCoreMenu(25,owner.getInventory(),unclaimed);
            menu.begin(CoreRegistrationHold.Operation.REGISTER);
            helper.assertTrue(!menu.snapshot().registrationAllowed()
                && menu.snapshot().holdOperation()==CoreRegistrationHold.Operation.NONE
                && menu.snapshot().holdToken().equals(CoreRegistrationHold.NO_TOKEN),
                "Quota-full core acknowledged a hold or retained progress");
            var claimed = setup.core();
            claimed.deregister();
            menu.begin(CoreRegistrationHold.Operation.REGISTER);
            var token = menu.snapshot().holdToken();
            helper.assertTrue(menu.snapshot().registrationAllowed()
                && menu.snapshot().holdOperation()==CoreRegistrationHold.Operation.REGISTER,
                "Freeing a slot did not permit a fresh hold");
            helper.assertTrue(claimed.setOwner(owner.getUUID(),"CoreQuota"),"Competing registration failed");
            menu.refresh();
            helper.assertTrue(!menu.snapshot().registrationAllowed()
                && menu.snapshot().holdOperation()==CoreRegistrationHold.Operation.NONE
                && menu.snapshot().holdToken().equals(CoreRegistrationHold.NO_TOKEN),
                "An in-flight hold survived the quota becoming full");
            menu.confirm(CoreRegistrationHold.Operation.REGISTER,token);
            helper.assertTrue(!unclaimed.hasOwner(),"A cancelled confirmation registered a core");
            claimed.deregister();
            menu.begin(CoreRegistrationHold.Operation.REGISTER);
            helper.assertTrue(menu.snapshot().registrationAllowed()
                && !menu.snapshot().holdToken().equals(token),"Cancelled hold was reused after freeing quota");
            menu.cancel();
            helper.succeed();
        } finally {
            quota.set(previous);
        }
    }

    @GameTest(template="rail_empty", timeoutTicks=25, batch="core_unclaimed_button")
    public static void unclaimedCoreOnlyOpensFromItsAuthButton(GameTestHelper helper) {
        var setup = PlayerTradeVaultGameTests.setup(helper);
        var core = setup.core();
        core.deregister();
        var level = helper.getLevel();
        var player = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"CoreButton"));
        var pos = core.getBlockPos();
        var state = core.getBlockState();
        // Aim away from every interactive surface: neither empty nor occupied hand opens a GUI.
        player.setPos(Vec3.atCenterOf(pos).add(0,0,3));
        player.setXRot(0); player.setYRot(0);
        var bodyHit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos),
            net.minecraft.core.Direction.NORTH,pos,false);
        helper.assertTrue(state.useWithoutItem(level,player,bodyHit)==net.minecraft.world.InteractionResult.PASS,
            "Right-clicking unclaimed terminal body opened its GUI");
        var stone = new ItemStack(Items.STONE);
        helper.assertTrue(state.useItemOn(stone,level,player,net.minecraft.world.InteractionHand.MAIN_HAND,bodyHit)
                ==net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION,
            "An occupied-hand body click bypassed the AUTH button");

        var auth = core.worldUiTargetSnapshot().requireSurface("permissions");
        var point = auth.point(auth.canvasWidth()/2.0,auth.canvasHeight()/2.0,0);
        var eye = point.add(auth.normal().scale(2));
        player.setPos(eye.x,eye.y-player.getEyeHeight(),eye.z);
        var look = point.subtract(eye);
        player.setYRot((float)Math.toDegrees(Math.atan2(-look.x,look.z)));
        player.setXRot((float)-Math.toDegrees(Math.atan2(look.y,Math.sqrt(look.x*look.x+look.z*look.z))));
        var buttonHit = new net.minecraft.world.phys.BlockHitResult(point,net.minecraft.core.Direction.UP,pos,false);
        var result = cn.or15.cargoverse.worldui.action.WorldUiInteractionService.GLOBAL.dispatch(player,pos,buttonHit);
        helper.assertTrue(result.kind()==cn.or15.cargoverse.worldui.action.WorldUiDispatchResult.Kind.HANDLED,
            "Unclaimed core AUTH button did not open through normal World UI dispatch");
        helper.assertTrue(!core.hasOwner(),"Opening the AUTH menu assigned ownership");
        helper.succeed();
    }
    private PlayerTradeCoreGameTests() {}
}
