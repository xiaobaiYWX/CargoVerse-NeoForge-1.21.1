package cn.or15.cargoverse.block;

import cn.or15.cargoverse.menu.CargoBlueprintPrinterMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Creative/operator blueprint dispenser, independent of trade-point offers and prices. */
public final class CargoBlueprintPrinterBlock extends Block {
    public CargoBlueprintPrinterBlock() {
        super(Properties.ofFullCopy(Blocks.CARTOGRAPHY_TABLE));
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server) {
            if (!CargoBlueprintPrinterMenu.allowed(server)) {
                server.displayClientMessage(
                        Component.translatable("message.cargoverse.creative_blueprint_printer.denied"), true);
                return InteractionResult.SUCCESS;
            }
            var catalog = CargoBlueprintPrinterMenu.catalog();
            server.openMenu(
                    new SimpleMenuProvider(
                            (id, inv, p) -> new CargoBlueprintPrinterMenu(id, inv, pos, catalog),
                            Component.translatable("block.cargoverse.cargo_blueprint_printer")),
                    buf -> {
                        buf.writeBlockPos(pos);
                        buf.writeVarInt(catalog.size());
                        for (var entry : catalog) {
                            buf.writeUtf(entry.id(), 256);
                            buf.writeUtf(entry.name(), 256);
                        }
                    });
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
