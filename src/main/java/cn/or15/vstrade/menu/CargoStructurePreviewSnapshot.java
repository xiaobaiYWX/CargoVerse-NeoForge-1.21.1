package cn.or15.vstrade.menu;

import cn.or15.vstrade.cargo.CargoDefinition;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.Resource;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public record CargoStructurePreviewSnapshot(int sizeX, int sizeY, int sizeZ, List<Block> blocks) {
    public static final CargoStructurePreviewSnapshot EMPTY = new CargoStructurePreviewSnapshot(1, 1, 1, List.of());
    private static final int MAX_PREVIEW_BLOCKS = 2048;

    public static CargoStructurePreviewSnapshot read(ServerLevel level, CargoDefinition definition) {
        if (level == null || definition == null || definition.template() == null) {
            return EMPTY;
        }

        ResourceLocation templateId = definition.template();
        ResourceLocation resourceId = ResourceLocation.fromNamespaceAndPath(
            templateId.getNamespace(),
            "structure/" + templateId.getPath() + ".nbt"
        );
        Optional<Resource> resource = level.getServer().getResourceManager().getResource(resourceId);
        if (resource.isEmpty()) {
            return EMPTY;
        }

        try (InputStream input = resource.get().open()) {
            CompoundTag root = NbtIo.readCompressed(input, NbtAccounter.create(4L * 1024L * 1024L));
            ListTag sizeTag = root.getList("size", Tag.TAG_INT);
            int sizeX = sizeTag.size() > 0 ? sizeTag.getInt(0) : 1;
            int sizeY = sizeTag.size() > 1 ? sizeTag.getInt(1) : 1;
            int sizeZ = sizeTag.size() > 2 ? sizeTag.getInt(2) : 1;
            ListTag palette = root.getList("palette", Tag.TAG_COMPOUND);
            ListTag blocks = root.getList("blocks", Tag.TAG_COMPOUND);
            List<Block> out = new ArrayList<>();
            for (int i = 0; i < blocks.size() && out.size() < MAX_PREVIEW_BLOCKS; i++) {
                CompoundTag block = blocks.getCompound(i);
                String blockName = blockName(palette, block.getInt("state"));
                if (isHiddenBlock(blockName)) {
                    continue;
                }
                ListTag pos = block.getList("pos", Tag.TAG_INT);
                if (pos.size() < 3) {
                    continue;
                }
                out.add(new Block(pos.getInt(0), pos.getInt(1), pos.getInt(2), colorFor(blockName)));
            }
            out.sort(Comparator.comparingInt((Block block) -> block.x() + block.z()).thenComparingInt(Block::y));
            return new CargoStructurePreviewSnapshot(Math.max(1, sizeX), Math.max(1, sizeY), Math.max(1, sizeZ), List.copyOf(out));
        } catch (Exception ignored) {
            return EMPTY;
        }
    }

    public static void write(FriendlyByteBuf buf, CargoStructurePreviewSnapshot snapshot) {
        CargoStructurePreviewSnapshot safe = snapshot == null ? EMPTY : snapshot;
        buf.writeVarInt(safe.sizeX());
        buf.writeVarInt(safe.sizeY());
        buf.writeVarInt(safe.sizeZ());
        buf.writeVarInt(safe.blocks().size());
        for (Block block : safe.blocks()) {
            buf.writeVarInt(block.x());
            buf.writeVarInt(block.y());
            buf.writeVarInt(block.z());
            buf.writeInt(block.color());
        }
    }

    public static CargoStructurePreviewSnapshot read(FriendlyByteBuf buf) {
        int sizeX = Math.max(1, buf.readVarInt());
        int sizeY = Math.max(1, buf.readVarInt());
        int sizeZ = Math.max(1, buf.readVarInt());
        int count = Math.max(0, Math.min(MAX_PREVIEW_BLOCKS, buf.readVarInt()));
        List<Block> blocks = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            blocks.add(new Block(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readInt()));
        }
        return new CargoStructurePreviewSnapshot(sizeX, sizeY, sizeZ, List.copyOf(blocks));
    }

    public boolean isEmpty() {
        return this.blocks.isEmpty();
    }

    private static String blockName(ListTag palette, int stateIndex) {
        if (stateIndex < 0 || stateIndex >= palette.size()) {
            return "minecraft:air";
        }
        return palette.getCompound(stateIndex).getString("Name");
    }

    private static boolean isHiddenBlock(String blockName) {
        return blockName == null
            || blockName.isBlank()
            || "minecraft:air".equals(blockName)
            || "minecraft:cave_air".equals(blockName)
            || "minecraft:void_air".equals(blockName)
            || "minecraft:structure_void".equals(blockName);
    }

    private static int colorFor(String blockName) {
        int hash = blockName == null ? 0 : blockName.hashCode();
        int r = 90 + Math.floorMod(hash, 120);
        int g = 90 + Math.floorMod(hash >> 8, 120);
        int b = 90 + Math.floorMod(hash >> 16, 120);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    public record Block(int x, int y, int z, int color) {
    }
}
