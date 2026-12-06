package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.block.AffixDecalMarkerBlock;
import cn.or15.cargoverse.block.StaticDecalBlock;
import cn.or15.cargoverse.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import java.util.*;

/** Authored component positions frozen at assembly, independent of subsequent template reloads. */
public record CargoPhysicalLayout(boolean captured, List<DisplaySlot> displays, List<BlockPos> massAnchors) {
    public static final CargoPhysicalLayout UNRECORDED = new CargoPhysicalLayout(false,List.of(),List.of());
    public static final int MAX_COMPONENTS=4096;
    public CargoPhysicalLayout {
        displays=List.copyOf(displays);
        massAnchors=massAnchors.stream().map(BlockPos::immutable).toList();
        if(displays.size()+massAnchors.size()>MAX_COMPONENTS) throw new IllegalArgumentException("Too many cargo components");
        var positions=new HashSet<BlockPos>();
        for(var slot:displays) if(!positions.add(slot.position())) throw new IllegalArgumentException("Duplicate cargo component");
        for(var pos:massAnchors) if(!positions.add(pos)) throw new IllegalArgumentException("Duplicate cargo component");
    }
    public record DisplaySlot(BlockPos position, boolean condition, Direction facing, StaticDecalBlock.DecalSize size, int slot) {
        public DisplaySlot {
            position=position.immutable();
            if(!facing.getAxis().isHorizontal() || slot<0 || slot>AffixDecalMarkerBlock.MAX_SLOT) throw new IllegalArgumentException("Invalid display layout");
            Objects.requireNonNull(size);
        }
        public BlockState state() {
            var state=(condition?ModBlocks.CARGO_CONDITION_DISPLAY_ANCHOR:ModBlocks.CARGO_ARTWORK_DISPLAY_ANCHOR).get().defaultBlockState()
                .setValue(StaticDecalBlock.FACING,facing).setValue(StaticDecalBlock.SIZE,size);
            return condition?state.setValue(AffixDecalMarkerBlock.SLOT,slot):state;
        }
    }
    public static CargoPhysicalLayout capture(BlockGetter level,BlockPos origin,List<BlockPos> blocks) {
        var displays=new ArrayList<DisplaySlot>(); var masses=new ArrayList<BlockPos>();
        for(var pos:blocks) {
            var state=level.getBlockState(pos); var relative=pos.subtract(origin);
            if(state.is(ModBlocks.CARGO_MASS_PLACEHOLDER.get())) masses.add(relative);
            else if(state.is(ModBlocks.CARGO_ARTWORK_DISPLAY_ANCHOR.get()) || state.is(ModBlocks.CARGO_CONDITION_DISPLAY_ANCHOR.get())) {
                boolean condition=state.is(ModBlocks.CARGO_CONDITION_DISPLAY_ANCHOR.get());
                displays.add(new DisplaySlot(relative,condition,state.getValue(StaticDecalBlock.FACING),
                    state.getValue(StaticDecalBlock.SIZE),condition?state.getValue(AffixDecalMarkerBlock.SLOT):0));
            }
        }
        return new CargoPhysicalLayout(true,displays,masses);
    }
    public void validateBounds(int x,int y,int z) {
        for(var pos:java.util.stream.Stream.concat(displays.stream().map(DisplaySlot::position),massAnchors.stream()).toList())
            if(pos.getX()<0 || pos.getY()<0 || pos.getZ()<0 || pos.getX()>=x || pos.getY()>=y || pos.getZ()>=z)
                throw new IllegalArgumentException("Cargo component outside physical bounds");
    }
    public CompoundTag save() {
        var tag=new CompoundTag(); tag.putBoolean("Captured",captured);
        var slots=new ListTag();
        for(var s:displays) {
            var row=new CompoundTag(); row.putLong("Pos",s.position().asLong()); row.putBoolean("Condition",s.condition());
            row.putString("Facing",s.facing().getName()); row.putString("Size",s.size().getSerializedName()); row.putInt("Slot",s.slot()); slots.add(row);
        }
        tag.put("Displays",slots); tag.putLongArray("MassAnchors",massAnchors.stream().mapToLong(BlockPos::asLong).toArray()); return tag;
    }
    public static CargoPhysicalLayout load(CompoundTag tag) {
        if (!tag.contains("Captured", Tag.TAG_BYTE) || !tag.contains("Displays", Tag.TAG_LIST)
            || !tag.contains("MassAnchors", Tag.TAG_LONG_ARRAY)) {
            throw new IllegalArgumentException("Missing saved cargo component layout");
        }
        var rows=tag.getList("Displays",Tag.TAG_COMPOUND); var masses=tag.getLongArray("MassAnchors");
        if(rows.size()+masses.length>MAX_COMPONENTS) throw new IllegalArgumentException("Too many saved cargo components");
        var slots=new ArrayList<DisplaySlot>();
        for(int i=0;i<rows.size();i++) {
            var row=rows.getCompound(i); var facing=Direction.byName(row.getString("Facing"));
            var size=Arrays.stream(StaticDecalBlock.DecalSize.values()).filter(s->s.getSerializedName().equals(row.getString("Size"))).findFirst().orElseThrow();
            if(facing==null) throw new IllegalArgumentException("Invalid cargo display direction");
            if (!row.contains("Slot", Tag.TAG_INT)) throw new IllegalArgumentException("Missing cargo display slot");
            int slot = row.getInt("Slot");
            slots.add(new DisplaySlot(BlockPos.of(row.getLong("Pos")),row.getBoolean("Condition"),facing,size,slot));
        }
        return new CargoPhysicalLayout(tag.getBoolean("Captured"),slots,Arrays.stream(masses).mapToObj(BlockPos::of).toList());
    }
}
