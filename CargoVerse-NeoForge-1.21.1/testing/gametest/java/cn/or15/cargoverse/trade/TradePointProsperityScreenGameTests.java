package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.block.TradePointDisplayPanelBlock;
import cn.or15.cargoverse.blockentity.TradePointCommodityPanelBlockEntity;
import cn.or15.cargoverse.blockentity.TradePointDisplayPanelBlockEntity;
import cn.or15.cargoverse.blockentity.TradePointInformationCabinetBlockEntity;
import cn.or15.cargoverse.blockentity.TradePointProsperityPanelBlockEntity;
import cn.or15.cargoverse.cargo.content.CargoSelectors;
import cn.or15.cargoverse.registry.ModBlocks;
import cn.or15.cargoverse.registry.ModItems;
import cn.or15.cargoverse.trade.resource.TradePointResourceCatalog;
import com.mojang.authlib.GameProfile;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cargoverse_station")
@PrefixGameTestTemplate(false)
public final class TradePointProsperityScreenGameTests {
    private static final String PANEL_ID = "cargoverse:trade_point_prosperity_panel";

    @GameTest(template = "rail_empty", timeoutTicks = 60, batch = "prosperity_screen")
    public static void bothDisplayPanelsResistSurvivalMiningButCanBeEditedInCreative(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "DisplayPanelTest"));
        var prosperity = new BlockPos(7, 2, 4);
        var commodity = new BlockPos(7, 2, 10);
        var facing = Direction.NORTH;
        buildScreen(helper, prosperity, facing, TradePointScreenSize.SMALL);
        buildScreen(helper, commodity, facing, TradePointScreenSize.COMMODITY_SMALL,
            ModBlocks.TRADE_POINT_COMMODITY_PANEL.get());
        helper.runAfterDelay(3, () -> {
            assertScreen(helper, prosperity, facing, TradePointScreenSize.SMALL);
            assertScreen(helper, commodity, facing, TradePointScreenSize.COMMODITY_SMALL);
            var prosperityCorner = TradePointScreenSize.SMALL.upperRight(prosperity, facing);
            var commodityCorner = TradePointScreenSize.COMMODITY_SMALL.upperRight(commodity, facing);

            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
            for (BlockPos relative : List.of(prosperity, prosperityCorner, commodity, commodityCorner)) {
                var pos = helper.absolutePos(relative);
                var state = level.getBlockState(pos);
                player.setPos(pos.getCenter().relative(facing, 2));
                helper.assertTrue(state.getDestroyProgress(player, level, pos) == 0.0F
                    && state.is(BlockTags.WITHER_IMMUNE) && state.is(BlockTags.DRAGON_IMMUNE),
                    "Screen tile lacks survival protection at " + relative);
                player.gameMode.handleBlockBreakAction(pos, Action.START_DESTROY_BLOCK, facing, level.getMaxBuildHeight(), 0);
                player.gameMode.handleBlockBreakAction(pos, Action.ABORT_DESTROY_BLOCK, facing, level.getMaxBuildHeight(), 0);
                helper.assertTrue(level.getBlockState(pos) == state, "Survival mining removed a screen tile at " + relative);
            }

            player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            for (BlockPos relative : List.of(prosperityCorner, commodityCorner)) {
                var pos = helper.absolutePos(relative);
                player.setPos(pos.getCenter().relative(facing, 2));
                player.gameMode.handleBlockBreakAction(pos, Action.START_DESTROY_BLOCK, facing, level.getMaxBuildHeight(), 0);
                helper.assertTrue(level.isEmptyBlock(pos), "Creative could not remove a screen tile at " + relative);
            }
            helper.succeed();
        });
    }

    @GameTest(template = "rail_empty", timeoutTicks = 60, batch = "prosperity_screen")
    public static void formsSupportedSizesAndUsesOneController(GameTestHelper helper) {
        BlockPos small = new BlockPos(2, 2, 14);
        BlockPos medium = new BlockPos(4, 2, 3);
        BlockPos large = new BlockPos(16, 2, 5);
        buildScreen(helper, small, Direction.SOUTH, TradePointScreenSize.SMALL);
        buildScreen(helper, medium, Direction.WEST, TradePointScreenSize.MEDIUM);
        buildScreen(helper, large, Direction.NORTH, TradePointScreenSize.LARGE);
        helper.runAfterDelay(3, () -> {
            assertScreen(helper, small, Direction.SOUTH, TradePointScreenSize.SMALL);
            assertScreen(helper, medium, Direction.WEST, TradePointScreenSize.MEDIUM);
            assertScreen(helper, large, Direction.NORTH, TradePointScreenSize.LARGE);
            helper.succeed();
        });
    }

    @GameTest(template = "rail_empty", timeoutTicks = 60, batch = "prosperity_screen")
    public static void commodityScreensUseTheirOwnSizesAndPanels(GameTestHelper helper) {
        BlockPos small = new BlockPos(5, 1, 5);
        BlockPos large = new BlockPos(15, 1, 12);
        var commodity = ModBlocks.TRADE_POINT_COMMODITY_PANEL.get();
        var smallSize = TradePointScreenSize.COMMODITY_SMALL;
        var largeSize = TradePointScreenSize.COMMODITY_LARGE;
        var missing = smallSize.upperRight(small, Direction.NORTH);
        buildScreen(helper, small, Direction.NORTH, smallSize, commodity);
        buildScreen(helper, large, Direction.EAST, largeSize, commodity);
        placePanel(helper, missing, Direction.NORTH);
        placePanel(helper, small.east(), Direction.NORTH);
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(entityAt(helper, small) == null, "A prosperity tile completed a commodity screen");
            assertScreen(helper, large, Direction.EAST, largeSize);
            helper.setBlock(missing, commodity.defaultBlockState());
        });
        helper.runAfterDelay(6, () -> {
            assertScreen(helper, small, Direction.NORTH, smallSize);
            helper.setBlock(missing, Blocks.AIR);
        });
        helper.runAfterDelay(28, () -> {
            helper.assertTrue(entityAt(helper, small) == null, "Breaking a commodity tile left its controller");
            assertScreen(helper, large, Direction.EAST, largeSize);
            helper.succeed();
        });
    }

    @GameTest(template = "rail_empty", timeoutTicks = 250, batch = "prosperity_screen")
    public static void commodityScreenRotatesPublicSaleAndAcquisitionPrices(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos cabinetPos = new BlockPos(3, 1, 3);
        helper.setBlock(cabinetPos, ModBlocks.TRADE_POINT_INFORMATION_CABINET.get());
        var cabinet = (TradePointInformationCabinetBlockEntity) helper.getBlockEntity(cabinetPos);
        helper.assertTrue(cabinet.setTradePointDefinitionId("cargoverse:factory/sky_station/airship_yard"),
            "Could not register station");
        String point = cabinet.effectiveTradePointId();
        var definition = TradePointDefinitionResolver.resolve(level, point);
        var economy = TradePointEconomySavedData.get(level);
        var sale = ResourceLocation.withDefaultNamespace("bread");
        var fluid = CargoSelectors.fluid(ResourceLocation.withDefaultNamespace("water"));
        var catalog = new TradePointResourceCatalog(
            List.of(new TradePointResourceCatalog.SaleEntry("bread", sale, false, 0, 0, 0, 1.25, 10)),
            List.of(new TradePointResourceCatalog.AcquisitionEntry("water", fluid, false, 0, 0.75, 21, 0, 0)));
        economy.put(TradePointState.initial(point, level.getGameTime(), definition, catalog));

        BlockPos anchor = new BlockPos(10, 1, 10);
        var size = TradePointScreenSize.COMMODITY_SMALL;
        buildScreen(helper, anchor, Direction.NORTH, size, ModBlocks.TRADE_POINT_COMMODITY_PANEL.get());
        var seen = new HashSet<TradePointCommodityPanelBlockEntity.Offer>();
        helper.runAfterDelay(3, () -> {
            var panel = (TradePointCommodityPanelBlockEntity) assertScreen(helper, anchor, Direction.NORTH, size);
            helper.assertTrue(!panel.display().bound(), "A new screen already had a station");
            panel.bindTradePointInstance(point);
            helper.assertTrue(panel.display().bound() && panel.display().offer() != null,
                "Binding did not publish an offer immediately");
        });
        helper.onEachTick(() -> {
            if (!(entityAt(helper, anchor) instanceof TradePointCommodityPanelBlockEntity panel)
                || panel.display().offer() == null) return;
            if (!seen.add(panel.display().offer())) return;
            var client = new TradePointCommodityPanelBlockEntity(panel.getBlockPos(), panel.getBlockState());
            client.handleUpdateTag(panel.getUpdateTag(level.registryAccess()), level.registryAccess());
            helper.assertTrue(panel.display().equals(client.display()), "Client quotation or manufacturer differed");
        });
        helper.runAfterDelay(220, () -> {
            helper.assertTrue(seen.equals(Set.of(
                new TradePointCommodityPanelBlockEntity.Offer(sale, false, 13),
                new TradePointCommodityPanelBlockEntity.Offer(fluid, true, 16))),
                "Expected both public trade sides and one-operation prices, got " + seen);
            var panel = (TradePointCommodityPanelBlockEntity) entityAt(helper, anchor);
            panel.bindTradePointInstance("");
            helper.assertTrue(!panel.display().bound() && panel.display().offer() == null,
                "Unbinding left the previous quotation on screen");
            helper.succeed();
        });
    }

    @GameTest(template = "rail_empty", timeoutTicks = 90, batch = "prosperity_screen")
    public static void disassemblesOnRemovalOrExtensionAndReformsAfterRepair(GameTestHelper helper) {
        BlockPos anchor = new BlockPos(10, 2, 10);
        BlockPos missing = anchor.west().above();
        BlockPos extra = anchor.east();
        buildScreen(helper, anchor, Direction.NORTH, TradePointScreenSize.SMALL);
        helper.setBlock(missing, Blocks.AIR);
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(entityAt(helper, anchor) == null, "An incomplete rectangle formed");
            placePanel(helper, missing, Direction.NORTH);
        });
        helper.runAfterDelay(6, () -> {
            assertScreen(helper, anchor, Direction.NORTH, TradePointScreenSize.SMALL);
            placePanel(helper, extra, Direction.NORTH);
        });
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(entityAt(helper, anchor) == null, "An extra panel did not break the screen");
            helper.assertTrue(helper.getBlockState(missing).is(ModBlocks.TRADE_POINT_PROSPERITY_PANEL.get()),
                "Disassembly removed a tile");
            helper.setBlock(extra, Blocks.AIR);
        });
        helper.runAfterDelay(34, () -> {
            assertScreen(helper, anchor, Direction.NORTH, TradePointScreenSize.SMALL);
            helper.setBlock(missing, Blocks.AIR);
        });
        helper.runAfterDelay(58, () -> {
            helper.assertTrue(entityAt(helper, anchor) == null, "Breaking a member left a controller");
            helper.succeed();
        });
    }

    @GameTest(template = "rail_empty", timeoutTicks = 90, batch = "prosperity_screen")
    public static void generatedPanelsBindAndRefreshFromTheirStation(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos relativeCabinet = new BlockPos(3, 1, 3);
        helper.setBlock(relativeCabinet, ModBlocks.TRADE_POINT_INFORMATION_CABINET.get());
        var cabinet = (TradePointInformationCabinetBlockEntity) helper.getBlockEntity(relativeCabinet);
        // Offset the screen to cross a chunk boundary regardless of the test origin.
        int column = Math.floorMod(9 - helper.absolutePos(BlockPos.ZERO).getX(), 16);
        BlockPos anchor = new BlockPos(column, 1, 12);
        var size = TradePointScreenSize.LARGE;
        buildScreen(helper, anchor, Direction.SOUTH, size);
        BlockPos upperCorner = helper.absolutePos(size.upperRight(anchor, Direction.SOUTH));
        BoundingBox pieceBox = BoundingBox.fromCorners(cabinet.getBlockPos(), upperCorner);
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
            .get(ResourceLocation.parse("cargoverse:trade_point/factory/sky_station/airship_yard"));
        var start = new StructureStart(structure, new ChunkPos(cabinet.getBlockPos()), 0,
            new PiecesContainer(List.of(new TestStructurePiece(pieceBox))));
        for (int chunkX = pieceBox.minX() >> 4; chunkX <= pieceBox.maxX() >> 4; chunkX++) {
            int x = chunkX << 4;
            TradePointStructureGenerationBridge.afterChunkPlaced(start, level,
                new BoundingBox(x, pieceBox.minY(), pieceBox.minZ(), x + 15, pieceBox.maxY(), pieceBox.maxZ()));
        }
        String id = cabinet.effectiveTradePointId();
        var definition = TradePointDefinitionResolver.resolve(level, id);
        helper.runAfterDelay(3, () -> {
            var panel = (TradePointProsperityPanelBlockEntity) assertScreen(helper, anchor, Direction.SOUTH, size);
            helper.assertTrue(panel.boundTradePointInstanceId().equals(id), "Screen did not pick up the structure instance");
            helper.assertTrue(panel.display().bound() && panel.display().name().equals(definition.displayName())
                && panel.display().prosperity() == definition.initialProsperityLevel(),
                "Screen did not read the registered station name and initial level");
            var clientPanel = new TradePointProsperityPanelBlockEntity(panel.getBlockPos(), panel.getBlockState());
            clientPanel.handleUpdateTag(panel.getUpdateTag(level.registryAccess()), level.registryAccess());
            helper.assertTrue(ResourceLocation.parse("cargoverse:aui").equals(clientPanel.display().manufacturer()),
                "The bound AUI manufacturer was missing from the client snapshot");
            var stage = definition.supplyTable().stages().getFirst();
            var first = stage.getFirst();
            var economy = TradePointEconomySavedData.get(level);
            economy.put(TradePointDayProcessor.recoveredState(level, id).withSupply(0,
                new TradePointSupplyProgress(0, stage, Map.of(first.id(), first.target() / 2))));
        });
        helper.runAfterDelay(27, () -> {
            var panel = (TradePointProsperityPanelBlockEntity) assertScreen(helper, anchor, Direction.SOUTH, size);
            var display = panel.display();
            float expectedProgress = 0.5F / definition.supplyTable().stages().getFirst().size();
            helper.assertTrue(display.prosperity() == 0 && Math.abs(display.progress() - expectedProgress) < 1E-6
                && display.hasSupply() && !display.maxLevel(),
                "Screen did not reflect the station's updated progression");
            helper.succeed();
        });
    }

    @GameTest(template = "rail_empty", timeoutTicks = 40, batch = "prosperity_screen")
    public static void roundTripsTheRegisteredPanelWithoutRetainingChartTableData(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos relative = new BlockPos(5, 1, 5);
        BlockPos pos = helper.absolutePos(relative);
        var blockTag = new CompoundTag();
        blockTag.putString("Name", PANEL_ID);
        var blockState = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), blockTag);
        helper.assertTrue(blockState.is(ModBlocks.TRADE_POINT_PROSPERITY_PANEL.get()), "Panel block ID did not resolve");
        helper.assertTrue(NbtUtils.writeBlockState(blockState).getString("Name").equals(PANEL_ID),
            "Block state did not save its registered ID");
        helper.setBlock(relative, blockState);

        var itemTag = new CompoundTag();
        itemTag.putString("id", PANEL_ID);
        itemTag.putInt("count", 1);
        var item = ItemStack.parseOptional(level.registryAccess(), itemTag);
        helper.assertTrue(item.is(ModItems.TRADE_POINT_PROSPERITY_PANEL.get()), "Panel item ID did not resolve");
        helper.assertTrue(((CompoundTag) item.save(level.registryAccess())).getString("id").equals(PANEL_ID),
            "Item stack did not save its registered ID");

        var tag = new CompoundTag();
        tag.putString("id", PANEL_ID);
        tag.putInt("x", pos.getX());
        tag.putInt("y", pos.getY());
        tag.putInt("z", pos.getZ());
        ItemStack map = MapItem.create(level, 0, 0, (byte) 0, true, false);
        tag.put("Map", map.save(level.registryAccess()));
        var loaded = BlockEntity.loadStatic(pos, helper.getBlockState(relative), tag, level.registryAccess());
        helper.assertTrue(loaded instanceof TradePointProsperityPanelBlockEntity, "Could not read the prosperity panel");
        var saved = loaded.saveWithFullMetadata(level.registryAccess());
        helper.assertTrue(saved.getString("id").equals(PANEL_ID),
            "Block entity did not save its registered ID");
        helper.assertTrue(!saved.contains("Map"), "Current prosperity panel retained retired chart table data");
        level.setBlockEntity(loaded);
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(entityAt(helper, relative) == null, "Loose panel kept its block entity");
            var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2),
                drop -> ItemStack.isSameItemSameComponents(drop.getItem(), map));
            helper.assertTrue(drops.isEmpty(), "Prosperity panel still converted old chart table data into a map drop");
            helper.succeed();
        });
    }

    private static void buildScreen(GameTestHelper helper, BlockPos anchor, Direction facing, TradePointScreenSize size) {
        buildScreen(helper, anchor, facing, size, ModBlocks.TRADE_POINT_PROSPERITY_PANEL.get());
    }

    private static void buildScreen(GameTestHelper helper, BlockPos anchor, Direction facing,
                                    TradePointScreenSize size, Block block) {
        var state = block.defaultBlockState().setValue(TradePointDisplayPanelBlock.FACING, facing);
        for (int col = 0; col < size.width(); col++) {
            for (int row = 0; row < size.height(); row++) {
                helper.setBlock(anchor.relative(facing.getCounterClockWise(), col).above(row), state);
            }
        }
    }

    private static void placePanel(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, ModBlocks.TRADE_POINT_PROSPERITY_PANEL.get().defaultBlockState()
            .setValue(TradePointDisplayPanelBlock.FACING, facing));
    }

    private static TradePointDisplayPanelBlockEntity assertScreen(GameTestHelper helper, BlockPos anchor,
                                                                     Direction facing, TradePointScreenSize size) {
        var entity = entityAt(helper, anchor);
        helper.assertTrue(entity instanceof TradePointDisplayPanelBlockEntity panel && panel.size() == size,
            "Controller missing or wrong screen size at " + anchor);
        BlockPos corner = size.upperRight(anchor, facing);
        helper.assertTrue(entityAt(helper, corner) == null, "A member kept a block entity");
        helper.assertTrue(helper.absolutePos(anchor).equals(TradePointDisplayPanelBlock.findController(
            helper.getLevel(), helper.absolutePos(corner), helper.getBlockState(corner))),
            "Corner did not resolve to the controller");
        return (TradePointDisplayPanelBlockEntity) entity;
    }

    private static BlockEntity entityAt(GameTestHelper helper, BlockPos relative) {
        return helper.getLevel().getBlockEntity(helper.absolutePos(relative));
    }

    private static final class TestStructurePiece extends StructurePiece {
        private TestStructurePiece(BoundingBox bounds) {
            super(StructurePieceType.JIGSAW, 0, bounds);
        }

        @Override protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {}

        @Override public void postProcess(WorldGenLevel level, StructureManager manager, ChunkGenerator generator,
            RandomSource random, BoundingBox bounds, ChunkPos chunk, BlockPos position) {}
    }

    private TradePointProsperityScreenGameTests() {}
}
