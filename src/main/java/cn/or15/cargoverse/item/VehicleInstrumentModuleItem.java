package cn.or15.cargoverse.item;

import cn.or15.cargoverse.blockentity.VehicleInstrumentBlockEntity;
import cn.or15.cargoverse.vehicleinstrument.VehicleInstrumentType;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;

/** A consumed dial module, not a placeable block or a shared configuration tool. */
public final class VehicleInstrumentModuleItem extends Item {
    private final VehicleInstrumentType type;

    public VehicleInstrumentModuleItem(VehicleInstrumentType type) {
        super(new Properties());
        if (type == null || !type.isModule()) throw new IllegalArgumentException("Not a dial module");
        this.type = type;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.cargoverse.instrument_module.hint").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        if (!(level.getBlockEntity(pos) instanceof VehicleInstrumentBlockEntity instrument)
                || instrument.isLoadMeter()) return InteractionResult.PASS;
        var player = context.getPlayer();
        if (player == null || player.isSpectator() || !player.getAbilities().mayBuild
                || !level.mayInteract(player, pos)) return InteractionResult.FAIL;
        if (!instrument.canAddModule()) {
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("message.cargoverse.instrument_base.full"), true);
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            if (!instrument.addModule(this.type)) return InteractionResult.FAIL;
            if (!player.getAbilities().instabuild) context.getItemInHand().shrink(1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
