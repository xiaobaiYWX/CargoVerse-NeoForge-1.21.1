package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.block.CargoRailBlock;
import cn.or15.cargoverse.blockentity.CargoRailBlockEntity;
import cn.or15.cargoverse.blockentity.CargoRailPathSavedData;
import cn.or15.cargoverse.rail.CargoRailPlacementPath;
import cn.or15.cargoverse.registry.ModItems;
import cn.or15.cargoverse.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record PlaceCargoRailPathPacket(BlockPos start, Direction.Axis startAxis, Direction startFace,
                                       BlockPos end, Direction.Axis endAxis, Direction endFace,
                                       boolean placeEndNode) implements CustomPacketPayload {
    public static final Type<PlaceCargoRailPathPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "place_cargo_rail_path"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PlaceCargoRailPathPacket> STREAM_CODEC =
        StreamCodec.of(PlaceCargoRailPathPacket::encode, PlaceCargoRailPathPacket::decode);

    @Override
    public Type<PlaceCargoRailPathPacket> type() { return TYPE; }

    private static void encode(RegistryFriendlyByteBuf buf, PlaceCargoRailPathPacket packet) {
        buf.writeBlockPos(packet.start);
        buf.writeEnum(packet.startAxis);
        buf.writeEnum(packet.startFace);
        buf.writeBlockPos(packet.end);
        buf.writeEnum(packet.endAxis);
        buf.writeEnum(packet.endFace);
        buf.writeBoolean(packet.placeEndNode);
    }

    private static PlaceCargoRailPathPacket decode(RegistryFriendlyByteBuf buf) {
        return new PlaceCargoRailPathPacket(buf.readBlockPos(), buf.readEnum(Direction.Axis.class),
            buf.readEnum(Direction.class), buf.readBlockPos(), buf.readEnum(Direction.Axis.class),
            buf.readEnum(Direction.class), buf.readBoolean());
    }

    public static void handle(PlaceCargoRailPathPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)
                || !player.getMainHandItem().is(ModItems.CARGO_RAIL.get())) return;
            ServerLevel level = player.serverLevel();
            if (!hasChunk(level, packet.start) || !hasChunk(level, packet.end)
                // The first node was selected earlier and may legitimately be
                // up to one complete rail section away. Only the node being
                // clicked to confirm this packet is subject to player reach;
                // the stored start is authenticated below through its loaded
                // block state and the deterministic path-length limit.
                || player.distanceToSqr(packet.end.getCenter()) > 64.0D
                || !(level.getBlockState(packet.start).getBlock() instanceof CargoRailBlock)
                || level.getBlockState(packet.start).getValue(CargoRailBlock.AXIS) != packet.startAxis
                || level.getBlockState(packet.start).getValue(CargoRailBlock.FACING) != packet.startFace
                || packet.start.distManhattan(packet.end) > CargoRailPlacementPath.MAX_PLACEMENT_BLOCKS) return;

            BlockState endState = level.getBlockState(packet.end);
            BlockState plannedEndState = ModBlocks.CARGO_RAIL.get().defaultBlockState()
                .setValue(CargoRailBlock.AXIS, packet.endAxis)
                .setValue(CargoRailBlock.FACING, packet.endFace)
                .setValue(CargoRailBlock.POWERED, false);
            if (packet.placeEndNode) {
                if ((!player.isCreative() && !hasNodeItem(player))
                    || !CargoRailBlock.canPlaceCompleteNode(level, packet.end, plannedEndState)) return;
            } else if (!(endState.getBlock() instanceof CargoRailBlock)
                || endState.getValue(CargoRailBlock.AXIS) != packet.endAxis
                || endState.getValue(CargoRailBlock.FACING) != packet.endFace) return;

            CargoRailPlacementPath path = CargoRailPlacementPath.solve(
                packet.start, packet.startAxis, packet.startFace,
                packet.end, packet.endAxis, packet.endFace);
            if (path == null || path.validate(level, packet.start, packet.end, packet.placeEndNode)
                != CargoRailPlacementPath.Validation.VALID) return;

            CargoRailPathSavedData pathData = CargoRailPathSavedData.get(level);
            if (!pathData.canConnect(packet.start) || (!packet.placeEndNode && !pathData.canConnect(packet.end))
                || pathData.hasConnection(packet.start, packet.end)) return;
            boolean placedNode = false;
            if (packet.placeEndNode) {
                placedNode = CargoRailBlock.placeCompleteNode(level, packet.end, plannedEndState);
                if (!placedNode) return;
            }
            CargoRailPathSavedData.Path stored = pathData
                .add(packet.start, packet.startFace, packet.end, packet.endFace, path);
            if (stored != null) {
                if (level.getBlockEntity(stored.startNode()) instanceof CargoRailBlockEntity rail) rail.setPath(stored);
                if (level.getBlockEntity(stored.endNode()) instanceof CargoRailBlockEntity rail) rail.setPath(stored);
                if (!player.isCreative()) {
                    player.getMainHandItem().shrink(1);
                    if (packet.placeEndNode) consumeNodeItem(player);
                }
            } else if (placedNode) {
                level.destroyBlock(packet.end, false);
            }
        });
    }

    private static boolean hasNodeItem(ServerPlayer player) {
        return player.getInventory().items.stream().anyMatch(stack -> stack.is(ModItems.CARGO_RAIL_NODE.get()));
    }

    private static boolean hasChunk(ServerLevel level, BlockPos pos) {
        return level.hasChunk(SectionPos.blockToSectionCoord(pos.getX()),
            SectionPos.blockToSectionCoord(pos.getZ()));
    }

    private static void consumeNodeItem(ServerPlayer player) {
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(ModItems.CARGO_RAIL_NODE.get())) {
                stack.shrink(1);
                return;
            }
        }
    }
}

