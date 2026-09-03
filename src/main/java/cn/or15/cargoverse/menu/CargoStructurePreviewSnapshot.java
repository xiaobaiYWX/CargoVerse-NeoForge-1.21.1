package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoDecalMarkerResolver;
import dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public record CargoStructurePreviewSnapshot(int sizeX, int sizeY, int sizeZ, double mass, List<PreviewBlock> blocks) {
    public static final CargoStructurePreviewSnapshot EMPTY = new CargoStructurePreviewSnapshot(1, 1, 1, 0.0D, List.of());
    private static final int MAX_PREVIEW_BLOCKS = 2048;
    private static final Map<String, CargoStructurePreviewSnapshot> CACHE = new LinkedHashMap<>();

    public static CargoStructurePreviewSnapshot read(ServerLevel level, cn.or15.cargoverse.cargo.CargoDisplaySnapshot snapshot) {
        if (level == null || snapshot == null || snapshot.templateId().isBlank()) return EMPTY;
        ResourceLocation templateId = ResourceLocation.tryParse(snapshot.templateId());
        if (templateId == null) return EMPTY;
        String key = "snapshot|" + templateId + "|" + snapshot.cargoGood() + "|" + snapshot.affixIdsRaw() + "|" + snapshot.mass();
        synchronized (CACHE) {
            CargoStructurePreviewSnapshot cached = CACHE.get(key);
            if (cached != null) return cached;
        }
        CargoStructurePreviewSnapshot loaded = load(
            level, templateId, snapshot.cargoGood(),
            cn.or15.cargoverse.cargo.CargoAffixHelper.parseAffixIds(snapshot.affixIdsRaw()), snapshot.mass()
        );
        synchronized (CACHE) {
            CACHE.put(key, loaded);
        }
        return loaded;
    }

    public static CargoStructurePreviewSnapshot read(ServerLevel level, CargoContainerInstance asset) {
        if (level == null || asset == null || asset.container().templateId().isBlank()) return EMPTY;
        ResourceLocation templateId = ResourceLocation.tryParse(asset.container().templateId());
        if (templateId == null) return EMPTY;
        String cargoGood = asset.hasCargo() ? asset.load().cargoGood() : "none";
        String affixIds = asset.hasCargo() ? asset.load().affixIdsRaw() : "";
        String key = "container|" + templateId + "|" + cargoGood + "|" + affixIds + "|" + asset.totalMass();
        synchronized (CACHE) {
            CargoStructurePreviewSnapshot cached = CACHE.get(key);
            if (cached != null) return cached;
        }
        CargoStructurePreviewSnapshot loaded = load(level, templateId, cargoGood,
            cn.or15.cargoverse.cargo.CargoAffixHelper.parseAffixIds(affixIds), asset.totalMass());
        synchronized (CACHE) { CACHE.put(key, loaded); }
        return loaded;
    }

    /** Reads a bare structure through the same server-side preview pipeline used by GUI menus. */
    public static CargoStructurePreviewSnapshot readTemplate(
        ServerLevel level, ResourceLocation templateId) {
        if (level == null || templateId == null) return EMPTY;
        String key = "template|" + templateId;
        synchronized (CACHE) {
            CargoStructurePreviewSnapshot cached = CACHE.get(key);
            if (cached != null) return cached;
        }
        CargoStructurePreviewSnapshot loaded = load(level, templateId,
            "none", List.of(), 0.0D);
        synchronized (CACHE) {
            CACHE.put(key, loaded);
        }
        return loaded;
    }

    public static void clearCache() {
        synchronized (CACHE) {
            CACHE.clear();
        }
    }

    private static CargoStructurePreviewSnapshot load(ServerLevel level, ResourceLocation templateId, String cargoGood, List<String> affixes, double configuredMass) {
        if (level == null || templateId == null) {
            return EMPTY;
        }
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
            List<PreviewBlock> out = new ArrayList<>();
            double structuralMass = 0.0D;
            for (int i = 0; i < blocks.size(); i++) {
                CompoundTag block = blocks.getCompound(i);
                BlockState state = blockState(level, palette, block.getInt("state"));
                state = CargoDecalMarkerResolver.resolve(state, cargoGood, affixes);
                if (isHiddenBlock(state)) {
                    continue;
                }
                ListTag pos = block.getList("pos", Tag.TAG_INT);
                if (pos.size() < 3) {
                    continue;
                }
                BlockPos blockPos = new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2));
                try {
                    structuralMass += Math.max(0.0D, PhysicsBlockPropertyHelper.getMass(level, blockPos, state));
                } catch (RuntimeException ignored) {
                    structuralMass += 1.0D;
                }
                if (out.size() < MAX_PREVIEW_BLOCKS) {
                    out.add(new PreviewBlock(blockPos.getX(), blockPos.getY(), blockPos.getZ(), Block.getId(state)));
                }
            }
            out.sort(Comparator.comparingInt((PreviewBlock block) -> block.x() + block.z()).thenComparingInt(PreviewBlock::y));
            double targetMass = configuredMass > 0.0D ? Math.max(configuredMass, structuralMass) : structuralMass;
            return new CargoStructurePreviewSnapshot(Math.max(1, sizeX), Math.max(1, sizeY), Math.max(1, sizeZ), targetMass, List.copyOf(out));
        } catch (Exception ignored) {
            return EMPTY;
        }
    }

    public static void write(FriendlyByteBuf buf, CargoStructurePreviewSnapshot snapshot) {
        CargoStructurePreviewSnapshot safe = snapshot == null ? EMPTY : snapshot;
        buf.writeVarInt(safe.sizeX());
        buf.writeVarInt(safe.sizeY());
        buf.writeVarInt(safe.sizeZ());
        buf.writeDouble(Math.max(0.0D, safe.mass()));
        buf.writeVarInt(safe.blocks().size());
        for (PreviewBlock block : safe.blocks()) {
            buf.writeVarInt(block.x());
            buf.writeVarInt(block.y());
            buf.writeVarInt(block.z());
            buf.writeVarInt(block.stateId());
        }
    }

    public static CargoStructurePreviewSnapshot read(FriendlyByteBuf buf) {
        int sizeX = Math.max(1, buf.readVarInt());
        int sizeY = Math.max(1, buf.readVarInt());
        int sizeZ = Math.max(1, buf.readVarInt());
        double mass = Math.max(0.0D, buf.readDouble());
        int count = Math.max(0, Math.min(MAX_PREVIEW_BLOCKS, buf.readVarInt()));
        List<PreviewBlock> blocks = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            blocks.add(new PreviewBlock(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));
        }
        return new CargoStructurePreviewSnapshot(sizeX, sizeY, sizeZ, mass, List.copyOf(blocks));
    }

    /** NBT transport used by block-entity preview surfaces. */
    public CompoundTag saveToTag() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("SizeX", Math.max(1, this.sizeX));
        tag.putInt("SizeY", Math.max(1, this.sizeY));
        tag.putInt("SizeZ", Math.max(1, this.sizeZ));
        tag.putDouble("Mass", Math.max(0.0D, this.mass));
        ListTag blockTags = new ListTag();
        for (PreviewBlock block : this.blocks) {
            CompoundTag blockTag = new CompoundTag();
            blockTag.putInt("X", block.x());
            blockTag.putInt("Y", block.y());
            blockTag.putInt("Z", block.z());
            blockTag.putInt("State", block.stateId());
            blockTags.add(blockTag);
        }
        tag.put("Blocks", blockTags);
        return tag;
    }

    public static CargoStructurePreviewSnapshot readFromTag(CompoundTag tag) {
        if (tag == null || tag.isEmpty()) return EMPTY;
        int sizeX = Math.max(1, tag.getInt("SizeX"));
        int sizeY = Math.max(1, tag.getInt("SizeY"));
        int sizeZ = Math.max(1, tag.getInt("SizeZ"));
        double mass = Math.max(0.0D, tag.getDouble("Mass"));
        ListTag blockTags = tag.getList("Blocks", Tag.TAG_COMPOUND);
        int count = Math.min(MAX_PREVIEW_BLOCKS, blockTags.size());
        List<PreviewBlock> blocks = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            CompoundTag blockTag = blockTags.getCompound(index);
            blocks.add(new PreviewBlock(blockTag.getInt("X"),
                blockTag.getInt("Y"), blockTag.getInt("Z"),
                blockTag.getInt("State")));
        }
        return new CargoStructurePreviewSnapshot(sizeX, sizeY, sizeZ,
            mass, List.copyOf(blocks));
    }

    public boolean isEmpty() {
        return this.blocks.isEmpty();
    }

    private static BlockState blockState(ServerLevel level, ListTag palette, int stateIndex) {
        if (stateIndex < 0 || stateIndex >= palette.size()) {
            return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        }
        return NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), palette.getCompound(stateIndex));
    }

    private static boolean isHiddenBlock(BlockState state) {
        return state == null
            || state.isAir()
            || state.is(net.minecraft.world.level.block.Blocks.STRUCTURE_VOID);
    }

    public record PreviewBlock(int x, int y, int z, int stateId) {
    }
}
