package cn.or15.cargoverse.menu;

import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

/** Station binding shared by device settings menus, independent of their inventory controls. */
public interface PlayerTerminalBindingMenu {
    record Station(UUID id, String name, String owner, int distance) {}
    List<Station> stations();
    UUID boundStation();
    void acceptStations(List<Station> stations, UUID bound);
    void bind(ServerPlayer player, UUID station);
}
