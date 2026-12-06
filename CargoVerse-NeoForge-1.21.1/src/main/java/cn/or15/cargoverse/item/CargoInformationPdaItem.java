package cn.or15.cargoverse.item;

import cn.or15.cargoverse.cargo.CargoInspectionService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

public final class CargoInformationPdaItem extends Item {
    public CargoInformationPdaItem(Properties properties){super(properties);}
    @Override public InteractionResult useOn(UseOnContext c) {
        if(c.getPlayer() instanceof ServerPlayer player) CargoInspectionService.open(player,c.getClickedPos());
        return InteractionResult.sidedSuccess(c.getLevel().isClientSide);
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        if(player instanceof ServerPlayer server&&player.pick(CargoInspectionService.REACH,1,false) instanceof BlockHitResult hit)
            CargoInspectionService.open(server,hit.getBlockPos());
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
    }
}
