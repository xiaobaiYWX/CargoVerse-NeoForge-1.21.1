package cn.or15.cargoverse.item;

import cn.or15.cargoverse.fluid.PortableTankItemFluidHandler;
import cn.or15.cargoverse.fluid.PortableTankStorage;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

public final class PortableTankBlockItem extends BlockItem {
    public PortableTankBlockItem(Block block, Properties properties) {
        super(block, properties.stacksTo(1));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context,
                                List<Component> tooltip,
                                TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        int amount = new PortableTankItemFluidHandler(stack).getFluid().getAmount();
        tooltip.add(Component.translatable(
            "item.cargoverse.portable_tank.amount", amount,
            PortableTankStorage.CAPACITY).withStyle(ChatFormatting.GRAY));
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return new PortableTankItemFluidHandler(stack).getFluid().getAmount() > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        int amount = new PortableTankItemFluidHandler(stack).getFluid().getAmount();
        return Math.round(13.0F * amount / PortableTankStorage.CAPACITY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x7963A6;
    }
}
