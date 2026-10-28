package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.cargo.CargoContainerInstance;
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
    /** Safety bound, not a display budget: oversize input is rejected, never partially rendered. */
    public static final int MAX_PREVIEW_BLOCKS = 65_536;
    public static final int MAX_DIMENSION = 4096;
    private static final int FORMAT = -1;
    private static final Map<String, CargoStructurePreviewSnapshot> CACHE = new LinkedHashMap<>(64,0.75f,true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String,CargoStructurePreviewSnapshot> eldest) { return size()>128; }
    };

    public CargoStructurePreviewSnapshot {
        validateDimensions(sizeX, sizeY, sizeZ);
        validateCount(blocks.size());
        // Cache geometry hashing at decode/construction time, not on a first dense render frame.
        blocks = blocks instanceof PreviewBlocks ? blocks : new PreviewBlocks(blocks);
        for (PreviewBlock block : blocks) validateBlock(block, sizeX, sizeY, sizeZ);
    }

    public static CargoStructurePreviewSnapshot read(ServerLevel level, cn.or15.cargoverse.cargo.CargoDisplaySnapshot snapshot) {
        if (level == null || snapshot == null || snapshot.templateId().isBlank()) return EMPTY;
        ResourceLocation templateId = ResourceLocation.tryParse(snapshot.templateId());
        if (templateId == null) return EMPTY;
        String key = "snapshot|" + templateId + "|" + snapshot.cargoGood() + "|" + snapshot.affixIdsRaw() + "|" + snapshot.mass() + "|" + decalFor(snapshot.cargoGood());
        synchronized (CACHE) {
            CargoStructurePreviewSnapshot cached = CACHE.get(key);
            if (cached != null) return cached;
        }
        CargoStructurePreviewSnapshot loaded = load(
            level, templateId, snapshot.cargoGood(),
            cn.or15.cargoverse.cargo.transport.model.TransportLabels.parse(snapshot.affixIdsRaw()), snapshot.mass()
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
        ResourceLocation decal = asset.hasCargo() && asset.load().content() != null
            ? asset.load().content().transport().decal() : cn.or15.cargoverse.cargo.transport.ItemPropertyDefinition.DEFAULT_DECAL;
        var presentation=cn.or15.cargoverse.cargo.CargoDecalPresentation.of(asset);
        var physics=cn.or15.cargoverse.physics.CargoPhysicsAdapters.current();
        boolean live=asset.physical()!=null && physics.isContainerLoaded(level,asset.physical());
        String key = "container|" + asset.containerId()+"|"+templateId + "|" + cargoGood + "|" + presentation.conditions() + "|" + asset.totalMass() + "|" + decal
            +"|"+live+"|"+(asset.physical()==null?"":asset.physical().physicsId());
        synchronized (CACHE) {
            CargoStructurePreviewSnapshot cached = CACHE.get(key);
            if (cached != null) return cached;
        }
        CargoStructurePreviewSnapshot loaded = live?readPhysical(level,asset,presentation):load(level, templateId, presentation, asset.totalMass());
        synchronized (CACHE) { CACHE.put(key, loaded); }
        return loaded;
    }

    private static CargoStructurePreviewSnapshot readPhysical(ServerLevel level,CargoContainerInstance asset,cn.or15.cargoverse.cargo.CargoDecalPresentation picture) {
        var physical=asset.physical();
        if((long)physical.sizeX()*physical.sizeY()*physical.sizeZ()>MAX_PREVIEW_BLOCKS) return EMPTY;
        var access=cn.or15.cargoverse.physics.CargoPhysicsAdapters.current().blockAccess(level,physical);
        if(access.isEmpty()) return EMPTY;
        var blocks=access.get(); var out=new ArrayList<PreviewBlock>();
        for(int x=0;x<physical.sizeX();x++) for(int y=0;y<physical.sizeY();y++) for(int z=0;z<physical.sizeZ();z++) {
            var pos=blocks.templateOrigin().offset(x,y,z); var state=blocks.level().getBlockState(pos);
            if(blocks.level().getBlockEntity(pos) instanceof cn.or15.cargoverse.blockentity.CargoDecalAnchorBlockEntity anchor
                && anchor.containerId()==asset.containerId()) {
                boolean condition=state.is(cn.or15.cargoverse.registry.ModBlocks.CARGO_CONDITION_DISPLAY_ANCHOR.get());
                state=cn.or15.cargoverse.cargo.CargoDecalPresentation.resolve(state,picture.artwork(condition,
                    condition?state.getValue(cn.or15.cargoverse.block.AffixDecalMarkerBlock.SLOT):0));
            }
            if(!isHiddenBlock(state)) out.add(new PreviewBlock(x,y,z,Block.getId(state)));
        }
        out.sort(Comparator.comparingInt((PreviewBlock b)->b.x()+b.z()).thenComparingInt(PreviewBlock::y));
        return new CargoStructurePreviewSnapshot(physical.sizeX(),physical.sizeY(),physical.sizeZ(),asset.totalMass(),out);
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
        return load(level, templateId, decalFor(cargoGood), affixes, configuredMass);
    }

    private static ResourceLocation decalFor(String cargoGood) {
        return cn.or15.cargoverse.cargo.data.CargoDataReloadListener.INSTANCE.get()
            .good(ResourceLocation.tryParse(cargoGood)).map(option -> option.transport().decal())
            .orElse(cn.or15.cargoverse.cargo.transport.ItemPropertyDefinition.DEFAULT_DECAL);
    }

    private static CargoStructurePreviewSnapshot load(ServerLevel level, ResourceLocation templateId, ResourceLocation decal, List<String> affixes, double configuredMass) {
        var names=affixes.stream().map(cn.or15.cargoverse.cargo.transport.model.TransportLabels::decalArtwork)
            .filter(name->!name.isEmpty()).distinct().sorted().toList();
        return load(level,templateId,new cn.or15.cargoverse.cargo.CargoDecalPresentation(decal,names),configuredMass);
    }

    private static CargoStructurePreviewSnapshot load(ServerLevel level, ResourceLocation templateId, cn.or15.cargoverse.cargo.CargoDecalPresentation picture, double configuredMass) {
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
            CompoundTag root = NbtIo.readCompressed(input, NbtAccounter.create(32L * 1024L * 1024L));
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
                if(state.is(cn.or15.cargoverse.registry.ModBlocks.CARGO_CLASS_DECAL_MARKER.get()))
                    state=cn.or15.cargoverse.cargo.CargoDecalPresentation.resolve(state,picture.cargoArtwork());
                else if(state.is(cn.or15.cargoverse.registry.ModBlocks.AFFIX_DECAL_MARKER.get()))
                    state=cn.or15.cargoverse.cargo.CargoDecalPresentation.resolve(state,
                        picture.artwork(true,state.getValue(cn.or15.cargoverse.block.AffixDecalMarkerBlock.SLOT)));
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
                if (out.size() >= MAX_PREVIEW_BLOCKS) throw new IllegalArgumentException("Preview exceeds safety limit " + MAX_PREVIEW_BLOCKS);
                out.add(new PreviewBlock(blockPos.getX(), blockPos.getY(), blockPos.getZ(), Block.getId(state)));
            }
            out.sort(Comparator.comparingInt((PreviewBlock block) -> block.x() + block.z()).thenComparingInt(PreviewBlock::y));
            double targetMass = configuredMass > 0.0D ? Math.max(configuredMass, structuralMass) : structuralMass;
            return new CargoStructurePreviewSnapshot(Math.max(1, sizeX), Math.max(1, sizeY), Math.max(1, sizeZ), targetMass, List.copyOf(out));
        } catch (Exception failure) {
            cn.or15.cargoverse.CargoVerseMod.LOGGER.warn("Cannot load complete preview {}: {}", templateId, failure.toString());
            return EMPTY;
        }
    }

    public static void write(FriendlyByteBuf buf, CargoStructurePreviewSnapshot snapshot) {
        CargoStructurePreviewSnapshot safe = snapshot == null ? EMPTY : snapshot;
        buf.writeVarInt(safe.sizeX());
        buf.writeVarInt(safe.sizeY());
        buf.writeVarInt(safe.sizeZ());
        buf.writeDouble(Math.max(0.0D, safe.mass()));
        buf.writeVarInt(FORMAT);
        Packed packed = safe.pack();
        buf.writeVarInt(packed.palette.length);
        for (int state : packed.palette) buf.writeVarInt(state);
        buf.writeVarInt(safe.blocks.size());
        for (int value : packed.blocks) buf.writeVarInt(value);
    }

    public static CargoStructurePreviewSnapshot read(FriendlyByteBuf buf) {
        int sizeX = Math.max(1, buf.readVarInt());
        int sizeY = Math.max(1, buf.readVarInt());
        int sizeZ = Math.max(1, buf.readVarInt());
        double mass = Math.max(0.0D, buf.readDouble());
        validateDimensions(sizeX, sizeY, sizeZ);
        int header = buf.readVarInt();
        int[] palette = null;
        if (header == FORMAT) {
            int size = buf.readVarInt();
            validateCount(size);
            if (size > buf.readableBytes()) throw new IllegalArgumentException("Truncated preview palette");
            palette = new int[size];
            for (int i = 0; i < size; i++) {
                palette[i] = buf.readVarInt();
                if (palette[i] < 0) throw new IllegalArgumentException("Invalid preview state");
            }
            header = buf.readVarInt();
        }
        int count = header;
        validateCount(count);
        if ((long) count * 4 > buf.readableBytes()) throw new IllegalArgumentException("Truncated preview blocks");
        List<PreviewBlock> blocks = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            int x = buf.readVarInt(), y = buf.readVarInt(), z = buf.readVarInt(), state = buf.readVarInt();
            blocks.add(new PreviewBlock(x, y, z, palette == null ? state : paletteState(palette, state)));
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
        Packed packed = pack();
        tag.putInt("PreviewFormat", 1);
        tag.putIntArray("Palette", packed.palette);
        tag.putIntArray("BlockData", packed.blocks);
        return tag;
    }

    public static CargoStructurePreviewSnapshot readFromTag(CompoundTag tag) {
        if (tag == null || tag.isEmpty()) return EMPTY;
        int sizeX = Math.max(1, tag.getInt("SizeX"));
        int sizeY = Math.max(1, tag.getInt("SizeY"));
        int sizeZ = Math.max(1, tag.getInt("SizeZ"));
        double mass = Math.max(0.0D, tag.getDouble("Mass"));
        if (tag.contains("PreviewFormat")) {
            if (tag.getInt("PreviewFormat") != 1) throw new IllegalArgumentException("Unknown preview format");
            int[] palette = tag.getIntArray("Palette"), data = tag.getIntArray("BlockData");
            validateCount(palette.length);
            if (data.length % 4 != 0) throw new IllegalArgumentException("Invalid packed preview length");
            validateCount(data.length / 4);
            List<PreviewBlock> decoded = new ArrayList<>(data.length / 4);
            for (int i = 0; i < data.length; i += 4) decoded.add(new PreviewBlock(data[i], data[i + 1], data[i + 2], paletteState(palette, data[i + 3])));
            return new CargoStructurePreviewSnapshot(sizeX, sizeY, sizeZ, mass, decoded);
        }
        // Existing saved block entities keep working; only new writes use the compact format.
        ListTag blockTags = tag.getList("Blocks", Tag.TAG_COMPOUND);
        int count = blockTags.size();
        validateCount(count);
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

    private Packed pack() {
        Map<Integer, Integer> indices = new LinkedHashMap<>();
        int[] data = new int[blocks.size() * 4];
        int offset = 0;
        for (PreviewBlock block : blocks) {
            data[offset++] = block.x;
            data[offset++] = block.y;
            data[offset++] = block.z;
            data[offset++] = indices.computeIfAbsent(block.stateId, ignored -> indices.size());
        }
        int[] palette = indices.keySet().stream().mapToInt(Integer::intValue).toArray();
        return new Packed(palette, data);
    }

    private static int paletteState(int[] palette, int index) {
        if (index < 0 || index >= palette.length || palette[index] < 0) throw new IllegalArgumentException("Invalid preview palette index");
        return palette[index];
    }

    private static void validateCount(int count) {
        if (count < 0 || count > MAX_PREVIEW_BLOCKS) throw new IllegalArgumentException("Preview exceeds safety limit: " + count);
    }

    private static void validateDimensions(int x, int y, int z) {
        if (x < 1 || y < 1 || z < 1 || x > MAX_DIMENSION || y > MAX_DIMENSION || z > MAX_DIMENSION)
            throw new IllegalArgumentException("Invalid preview dimensions");
    }

    private static void validateBlock(PreviewBlock block, int sx, int sy, int sz) {
        if (block.x < 0 || block.y < 0 || block.z < 0 || block.x >= sx || block.y >= sy || block.z >= sz || block.stateId < 0)
            throw new IllegalArgumentException("Invalid preview block");
    }

    private record Packed(int[] palette, int[] blocks) {}

    private static final class PreviewBlocks extends java.util.AbstractList<PreviewBlock> implements java.util.RandomAccess {
        private final PreviewBlock[] values;
        private final int hash;
        PreviewBlocks(List<PreviewBlock> source) {
            values = source.toArray(PreviewBlock[]::new);
            int computed = 1;
            for (PreviewBlock block : values) computed = 31 * computed + java.util.Objects.requireNonNull(block).hashCode();
            hash = computed;
        }
        @Override public PreviewBlock get(int index) { return values[index]; }
        @Override public int size() { return values.length; }
        @Override public int hashCode() { return hash; }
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
