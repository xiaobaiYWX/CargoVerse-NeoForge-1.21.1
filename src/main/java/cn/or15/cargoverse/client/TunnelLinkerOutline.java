package cn.or15.cargoverse.client;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.item.TunnelLinkerItem;
import cn.or15.cargoverse.playertrade.PlayerTradeLogisticsEndpoints;
import cn.or15.cargoverse.registry.ModItems;
import net.createmod.catnip.outliner.Outliner;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** The same short-lived, pulsing outline used by Create's configured stock links. */
@EventBusSubscriber(modid = CargoVerseMod.MOD_ID, value = Dist.CLIENT)
public final class TunnelLinkerOutline {
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level == null || minecraft.player == null) return;
        for (var hand : InteractionHand.values()) {
            var stack = minecraft.player.getItemInHand(hand);
            if (!stack.is(ModItems.TUNNEL_LINKER.get())) continue;
            var target = TunnelLinkerItem.target(stack);
            if (target == null || !target.dimension().equals(level.dimension().location().toString())
                || !level.getChunkSource().hasChunk(target.pos().getX() >> 4, target.pos().getZ() >> 4) || !minecraft.player.blockPosition().closerThan(target.pos(), 64)) continue;
            var state = level.getBlockState(target.pos());
            if (!TunnelLinkerItem.compatible(level.getBlockEntity(target.pos()))) continue;
            AABB bounds = null;
            for (var member : PlayerTradeLogisticsEndpoints.members(target.pos(), state)) {
                if (!level.getChunkSource().hasChunk(member.getX() >> 4, member.getZ() >> 4) || !level.getBlockState(member).is(state.getBlock())) continue;
                var shape = level.getBlockState(member).getShape(level, member);
                if (!shape.isEmpty()) bounds = bounds == null ? shape.bounds().move(member) : bounds.minmax(shape.bounds().move(member));
            }
            if (bounds != null) Outliner.getInstance().showAABB("cargoverse:tunnel_linker:" + hand, bounds.inflate(0.01), 2)
                .lineWidth(1 / 32f).disableLineNormals().colored(level.getGameTime() % 16 < 8 ? 0x708dad : 0x90adcd);
        }
    }
    private TunnelLinkerOutline() {}
}
