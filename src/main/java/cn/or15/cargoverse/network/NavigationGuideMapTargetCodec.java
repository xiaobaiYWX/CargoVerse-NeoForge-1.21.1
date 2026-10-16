package cn.or15.cargoverse.network;

import cn.or15.cargoverse.navigation.NavigationTarget;
import cn.or15.cargoverse.trademap.TradeMapMarkerNames;
import net.minecraft.network.RegistryFriendlyByteBuf;

/** Nullable destination snapshot shared by the guide map's two payloads. */
final class NavigationGuideMapTargetCodec {
    static void write(RegistryFriendlyByteBuf buffer, NavigationTarget target) {
        buffer.writeBoolean(target != null);
        if (target == null) return;
        buffer.writeResourceLocation(target.dimension());
        buffer.writeBlockPos(target.position());
        buffer.writeUtf(target.name(), TradeMapMarkerNames.MAX_NAME_LENGTH);
    }

    static NavigationTarget read(RegistryFriendlyByteBuf buffer) {
        return buffer.readBoolean() ? new NavigationTarget(buffer.readResourceLocation(), buffer.readBlockPos(),
            buffer.readUtf(TradeMapMarkerNames.MAX_NAME_LENGTH)) : null;
    }

    private NavigationGuideMapTargetCodec() {}
}
