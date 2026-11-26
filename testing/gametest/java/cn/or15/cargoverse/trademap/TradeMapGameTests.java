package cn.or15.cargoverse.trademap;

import cn.or15.cargoverse.block.PlayerTradeBeaconBlock;
import cn.or15.cargoverse.block.PlayerTradePointBlock;
import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.trademap.marker.TradeMapSharedMarkerSavedData;
import cn.or15.cargoverse.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import net.neoforged.neoforge.common.util.FakePlayerFactory;

/** Isolated server-world coverage for the trade-map feature blocks. */
@GameTestHolder("cargoverse_beacon")
@PrefixGameTestTemplate(false)
public final class TradeMapGameTests {
    private static final String TEMPLATE = "rail_empty";
    private static final BlockPos NAVIGATION_MARK = new BlockPos(2, 2, 2);

    private TradeMapGameTests() {
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 20,
              batch = "trade_map_navigation_access")
    public static void unboundBeaconCanBeNamedButDoesNotBroadcast(GameTestHelper helper) {
        BlockState state = ModBlocks.PLAYER_TRADE_BEACON.get().defaultBlockState();
        for (var part : PlayerTradeBeaconBlock.Part.values()) {
            helper.setBlock(part.position(NAVIGATION_MARK, Direction.NORTH),
                state.setValue(PlayerTradeBeaconBlock.PART, part));
        }
        PlayerTradePointAuxiliaryBlockEntity beacon = helper.getBlockEntity(NAVIGATION_MARK);
        var player = FakePlayerFactory.getMinecraft(helper.getLevel());
        player.setPos(beacon.getBlockPos().getCenter());
        beacon.recordPlacement(player.getUUID());
        helper.assertTrue(beacon.updateBeaconBroadcastName(player, "North Gate"),
            "Unbound beacon rejected a name change");
        var data = TradeMapSharedMarkerSavedData.get(helper.getLevel().getServer());
        helper.assertTrue(!beacon.beaconBroadcasting() && beacon.beaconRotorAngle(0.5F) == 0
            && data.navigationMarkers().stream().noneMatch(marker -> marker.position().equals(beacon.getBlockPos()))
            && data.playerTradePoints().stream().noneMatch(marker -> marker.position().equals(beacon.getBlockPos())),
            "Unbound beacon broadcast or animated");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 20, batch = "trade_map_beacon_binding")
    public static void bindingPublishesAndUnbindingOrDestructionWithdrawsTheMarker(GameTestHelper helper) {
        BlockState beaconState = ModBlocks.PLAYER_TRADE_BEACON.get().defaultBlockState();
        for (var part : PlayerTradeBeaconBlock.Part.values()) {
            helper.setBlock(part.position(NAVIGATION_MARK, Direction.NORTH),
                beaconState.setValue(PlayerTradeBeaconBlock.PART, part));
        }
        BlockPos corePos = new BlockPos(6, 2, 2);
        BlockState coreState = ModBlocks.PLAYER_TRADE_POINT.get().defaultBlockState();
        for (var part : PlayerTradePointBlock.Part.values()) {
            helper.setBlock(part.position(corePos, Direction.NORTH),
                coreState.setValue(PlayerTradePointBlock.PART, part));
        }
        PlayerTradePointBlockEntity core = helper.getBlockEntity(corePos);
        PlayerTradePointAuxiliaryBlockEntity beacon = helper.getBlockEntity(NAVIGATION_MARK);
        var player = FakePlayerFactory.getMinecraft(helper.getLevel());
        core.setOwner(player.getUUID(), "Owner");
        core.setTradePointDisplayName("Test Trade Point");
        var data = TradeMapSharedMarkerSavedData.get(helper.getLevel().getServer());
        helper.assertTrue(beacon.bindTo(core), "Beacon could not bind to core");
        var marker = data.playerTradePoints().stream()
            .filter(value -> value.position().equals(beacon.getBlockPos())).findFirst().orElseThrow();
        helper.assertTrue(beacon.beaconBroadcasting()
            && beacon.beaconRotorAngle(0.5F) != beacon.beaconRotorAngle(0), "Bound beacon did not animate");
        helper.assertTrue(marker.visibleTo(java.util.UUID.randomUUID()), "Bound marker was not publicly visible");
        beacon.unbind();
        helper.assertTrue(data.playerTradePoint(marker.markerId()) == null && !beacon.beaconBroadcasting(),
            "Unbinding retained a live broadcast");
        helper.assertTrue(beacon.bindTo(core), "Beacon could not rebind");
        helper.getLevel().removeBlock(beacon.getBlockPos(), false);
        helper.assertTrue(data.playerTradePoint(marker.markerId()) == null, "Breaking the beacon retained its marker");
        helper.succeed();
    }

}
