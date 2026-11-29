package cn.or15.cargoverse.assembly;

import cn.or15.cargoverse.block.AssemblyCoreBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

public record AssemblyRecipe(ResourceLocation id, BlockPos anchor, Direction front, List<Cell> cells,
                             Map<Block, MatchRule> rules, List<ItemStack> results) {
    public static final int MAX_CELLS = 512;
    public static final int MAX_SIZE = 9;
    public static final int MAX_RESULTS = 16;

    public AssemblyRecipe {
        cells = List.copyOf(cells);
        rules = Map.copyOf(rules);
        results = List.copyOf(results);
    }

    List<Cell> inWorld(BlockPos target, Direction facing) {
        Rotation rotation = switch (Math.floorMod(facing.get2DDataValue() - front.get2DDataValue(), 4)) {
            case 1 -> Rotation.CLOCKWISE_90;
            case 2 -> Rotation.CLOCKWISE_180;
            case 3 -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
        return cells.stream().map(cell -> new Cell(target.offset(cell.pos().subtract(anchor).rotate(rotation)),
            cell.state().rotate(rotation))).toList();
    }

    boolean matches(BlockState actual, BlockState expected) {
        if (expected.getBlock() instanceof AssemblyCoreBlock) return actual == expected;
        MatchRule rule = rules.get(expected.getBlock());
        if (rule == null) return actual.is(expected.getBlock());
        if (rule.tag() == null ? !actual.is(expected.getBlock()) : !actual.is(rule.tag())) return false;
        for (String name : rule.properties()) {
            Property<?> expectedProperty = expected.getBlock().getStateDefinition().getProperty(name);
            Property<?> actualProperty = actual.getBlock().getStateDefinition().getProperty(name);
            if (actualProperty == null || !value(actual, actualProperty).equals(value(expected, expectedProperty))) return false;
        }
        return true;
    }

    private static <T extends Comparable<T>> String value(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property));
    }

    public record Cell(BlockPos pos, BlockState state) {}

    record MatchRule(@Nullable TagKey<Block> tag, List<String> properties) {}
}
