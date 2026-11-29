package cn.or15.cargoverse.network;

import cn.or15.cargoverse.assembly.AssemblyRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

public record AssemblyScenesPacket(List<Scene> scenes, boolean first, boolean last) implements CustomPacketPayload {
    public static final int CHUNK_SIZE = 4;
    public static final Type<AssemblyScenesPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath("cargoverse", "assembly_scenes"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AssemblyScenesPacket> STREAM_CODEC = StreamCodec.composite(
        Scene.STREAM_CODEC.apply(ByteBufCodecs.list(CHUNK_SIZE)), AssemblyScenesPacket::scenes,
        ByteBufCodecs.BOOL, AssemblyScenesPacket::first,
        ByteBufCodecs.BOOL, AssemblyScenesPacket::last,
        AssemblyScenesPacket::new);

    @Override
    public Type<AssemblyScenesPacket> type() {
        return TYPE;
    }

    public static void handle(AssemblyScenesPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher.syncAssemblyScenes(packet));
    }

    public record Scene(ResourceLocation id, BlockPos anchor, List<AssemblyRecipe.Cell> cells, List<ItemStack> results) {
        private static final StreamCodec<RegistryFriendlyByteBuf, AssemblyRecipe.Cell> CELL_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, AssemblyRecipe.Cell::pos,
            ByteBufCodecs.idMapper(Block.BLOCK_STATE_REGISTRY), AssemblyRecipe.Cell::state,
            AssemblyRecipe.Cell::new);
        private static final StreamCodec<RegistryFriendlyByteBuf, Scene> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, Scene::id,
            BlockPos.STREAM_CODEC, Scene::anchor,
            CELL_CODEC.apply(ByteBufCodecs.list(AssemblyRecipe.MAX_CELLS)), Scene::cells,
            ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list(AssemblyRecipe.MAX_RESULTS)), Scene::results,
            Scene::new);
    }
}
