package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.registry.ModBlocks;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cargoverse")
@PrefixGameTestTemplate(false)
public final class TradeMapTableGameTests {
    private static final BlockPos TABLE = new BlockPos(3, 2, 3);
    private TradeMapTableGameTests() {}

    @GameTest(template = "rail_empty", timeoutTicks = 20, batch = "map_table_storage")
    public static void singleTablesStoreIndependentMapsAndSyncTheirItems(GameTestHelper helper) {
        var level = helper.getLevel();
        var state = ModBlocks.TRADE_MAP_TABLE.get().defaultBlockState();
        helper.assertTrue(state.getProperties().isEmpty(), "Map table retained directional/joining states");
        helper.setBlock(TABLE, state);
        helper.setBlock(TABLE.east(), state);
        TradeMapTableBlockEntity first = helper.getBlockEntity(TABLE);
        TradeMapTableBlockEntity second = helper.getBlockEntity(TABLE.east());
        var player = player(helper);
        var stack = MapItem.create(level, 0, 0, (byte) 0, true, false);
        var id = stack.get(DataComponents.MAP_ID);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Harbour"));
        stack.setCount(2);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var result = state.useItemOn(stack, level, player, InteractionHand.MAIN_HAND, hit(helper));
        helper.assertTrue(result.consumesAction() && stack.getCount() == 1 && first.map().getCount() == 1,
            "Inserting a map did not consume exactly one item");
        helper.assertTrue(second.map().isEmpty(), "Adjacent tables share inventory");
        helper.assertTrue(!first.placeMap(stack, player) && stack.getCount() == 1, "Occupied table consumed another map");
        helper.assertTrue(second.placeMap(stack, player) && stack.isEmpty(), "Adjacent single table could not store its map");
        first.rotateMap();
        first.rotateMap();
        var saved = first.saveWithoutMetadata(level.registryAccess());
        var restored = new TradeMapTableBlockEntity(helper.absolutePos(TABLE), state);
        restored.loadWithComponents(saved, level.registryAccess());
        helper.assertTrue(restored.rotation() == 2 && id.equals(restored.map().get(DataComponents.MAP_ID))
            && restored.map().getHoverName().getString().equals("Harbour"), "NBT lost identity, components or rotation");
        var synced = new TradeMapTableBlockEntity(helper.absolutePos(TABLE), state);
        synced.loadWithComponents(first.getUpdateTag(level.registryAccess()), level.registryAccess());
        helper.assertTrue(ItemStack.matches(synced.map(), first.map()) && synced.rotation() == 2,
            "Initial tracking tag lost the map or rotation");
        helper.assertTrue(!saved.contains("Blocks") && !saved.contains("Colors"), "Table serializes custom terrain/pixels");
        // Invalid/oversized saved inventories must not bypass the single-map contract.
        var malformed = saved.copy();
        var oversized = first.map().copyWithCount(16);
        malformed.put("Map", oversized.save(level.registryAccess()));
        malformed.putInt("MapRotation", -1);
        restored.loadWithComponents(malformed, level.registryAccess());
        helper.assertTrue(restored.map().getCount() == 1 && restored.rotation() == 3, "Malformed NBT bypassed slot limits");
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 20, batch = "map_table_interaction")
    public static void mapTableRotatesRetrievesAndRejectsNonMaps(GameTestHelper helper) {
        var level = helper.getLevel();
        var state = ModBlocks.TRADE_MAP_TABLE.get().defaultBlockState();
        helper.setBlock(TABLE, state);
        TradeMapTableBlockEntity table = helper.getBlockEntity(TABLE);
        var player = player(helper);
        helper.assertTrue(!table.placeMap(new ItemStack(Items.MAP), player)
            && !table.placeMap(new ItemStack(Items.STONE), player)
            && !table.placeMap(new ItemStack(Items.FILLED_MAP), player), "Empty, invalid or non-map item was accepted");
        var stack = MapItem.create(level, 0, 0, (byte) 0, true, false);
        var identity = stack.copy();
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        table.placeMap(stack, player);
        for (int i = 0; i < 4; i++) state.useWithoutItem(level, player, hit(helper));
        helper.assertTrue(table.rotation() == 0 && !table.map().isEmpty(), "Rotation did not wrap after four clicks");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setShiftKeyDown(true);
        state.useWithoutItem(level, player, hit(helper));
        helper.assertTrue(table.map().isEmpty() && player.getInventory().contains(
            candidate -> ItemStack.isSameItemSameComponents(candidate, identity)), "Empty-hand retrieval lost the map");
        helper.assertTrue(table.removeMap().isEmpty(), "Map could be removed twice");
        player.setShiftKeyDown(false);
        player.getInventory().clearContent();
        player.setGameMode(GameType.CREATIVE);
        var creativeMap = identity.copy();
        helper.assertTrue(table.placeMap(creativeMap, player) && creativeMap.getCount() == 1, "Creative insertion consumed a map");
        table.removeMap();
        player.setGameMode(GameType.SURVIVAL);
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 20, batch = "map_table_drop")
    public static void removingTableDropsItsMapExactlyOnce(GameTestHelper helper) {
        var level = helper.getLevel();
        helper.setBlock(TABLE, ModBlocks.TRADE_MAP_TABLE.get().defaultBlockState());
        TradeMapTableBlockEntity table = helper.getBlockEntity(TABLE);
        var stack = MapItem.create(level, 0, 0, (byte) 0, true, false);
        var id = stack.get(DataComponents.MAP_ID);
        table.placeMap(stack, player(helper));
        var pos = helper.absolutePos(TABLE);
        level.removeBlock(pos, false);
        var area = new AABB(pos).inflate(2);
        var drops = level.getEntitiesOfClass(ItemEntity.class, area, entity -> id.equals(entity.getItem().get(DataComponents.MAP_ID)));
        helper.assertTrue(drops.size() == 1 && drops.getFirst().getItem().getCount() == 1, "Removal lost or duplicated map");
        helper.assertTrue(table.map().isEmpty(), "Removed table retained map contents");
        level.removeBlock(pos, false);
        helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, area,
            entity -> id.equals(entity.getItem().get(DataComponents.MAP_ID))).size() == 1, "Repeated removal duplicated map");
        helper.succeed();
    }

    private static FakePlayer player(GameTestHelper helper) {
        var player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "MapTable"));
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().clearContent();
        player.setShiftKeyDown(false);
        player.setPos(Vec3.atCenterOf(helper.absolutePos(TABLE)).add(0, 1, 2));
        return player;
    }

    private static BlockHitResult hit(GameTestHelper helper) {
        var pos = helper.absolutePos(TABLE);
        return new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
    }
}
