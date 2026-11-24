package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.blockentity.EnclosureCoreBlockEntity;
import cn.or15.cargoverse.playertrade.PlayerTradeStorageAccess.EnclosureStorage;
import java.util.HashSet;
import java.util.List;
import net.minecraft.world.entity.Mob;

/** Plays the intake effect at the source of an already committed capture. */
final class EnclosureCargoIntake {
    private EnclosureCargoIntake() {}

    static void animate(List<EnclosureStorage> enclosures, List<Mob> captured) {
        var animated = new HashSet<EnclosureCoreBlockEntity>();
        for (var mob : captured) {
            for (var enclosure : enclosures) {
                if (enclosure.region().contains(mob.position())) {
                    if (animated.add(enclosure.core())) enclosure.core().startIntakeAnimation();
                    break;
                }
            }
        }
    }
}
