package cn.or15.cargoverse.worldui.action;

@FunctionalInterface
public interface WorldUiActionHandler {
    WorldUiActionResult execute(WorldUiActionContext context);
}
