package cn.or15.cargoverse.client.screen;

import net.minecraft.client.gui.Font;

import static cn.or15.cargoverse.client.screen.ShipIdentifierScreenLayout.*;

/** Owns list hit-testing, scrolling, and description dragging for the identifier terminal. */
final class ShipIdentifierInputController {
    private final ShipIdentifierScreenState state;
    private final ShipIdentifierUsePanel usePanel;

    ShipIdentifierInputController(ShipIdentifierScreenState state, ShipIdentifierUsePanel usePanel) {
        this.state = state;
        this.usePanel = usePanel;
    }

    boolean scroll(Font font, boolean configMode, int left, int top,
                   double mouseX, double mouseY, double scrollY) {
        if (!configMode && this.usePanel.isDescriptionArea(mouseX, mouseY, left, top)) {
            this.usePanel.scrollDescription(font, scrollY);
            return true;
        }
        if (configMode) {
            int relX = (int) mouseX - left - EDIT_LIST_X;
            int relY = (int) mouseY - top - EDIT_LIST_Y;
            if (relX >= 0 && relX < EDIT_LIST_W
                && relY >= 0 && relY < EDIT_ROW_H * EDIT_ROWS_VISIBLE) {
                if (scrollY > 0) this.state.setTaskOffset(this.state.taskOffset() - 1);
                else if (scrollY < 0) this.state.setTaskOffset(this.state.taskOffset() + 1);
                return true;
            }
        } else if (this.state.previews().size() > USE_ROWS_VISIBLE) {
            CargoScreenLayout.Rect list = CargoScreenLayout.fillArea(
                USE_LIST_X, USE_LIST_Y, USE_LIST_W, USE_LIST_H);
            int relX = (int) mouseX - left - list.x();
            int relY = (int) mouseY - top - list.y();
            if (relX >= 0 && relX < list.width() && relY >= 0 && relY < list.height()) {
                this.state.useScroll().setItemCount(this.state.previews().size());
                this.state.useScroll().scroll(scrollY);
                return true;
            }
        }
        return false;
    }

    boolean click(boolean configMode, int left, int top, double mouseX, double mouseY) {
        if (configMode) {
            int relX = (int) mouseX - left - EDIT_LIST_X;
            int relY = (int) mouseY - top - EDIT_LIST_Y;
            if (relX >= 0 && relX < EDIT_LIST_W
                && relY >= 0 && relY < EDIT_ROW_H * EDIT_ROWS_VISIBLE) {
                int index = this.state.taskOffset() + relY / EDIT_ROW_H;
                if (index >= 0 && index < this.state.taskPool().size()) {
                    this.state.selectTask(index);
                    return true;
                }
            }
        } else {
            CargoScreenLayout.Rect list = CargoScreenLayout.fillArea(
                USE_LIST_X, USE_LIST_Y, USE_LIST_W, USE_LIST_H);
            int relX = (int) mouseX - left - list.x();
            int relY = (int) mouseY - top - list.y();
            if (relX >= 0 && relX < list.width() && relY >= 0 && relY < list.height()) {
                int index = this.state.useScroll().indexAt(relY, USE_ROW_H);
                if (index >= 0 && index < this.state.previews().size()) {
                    this.state.selectPreview(index);
                    return true;
                }
            }
        }
        return false;
    }

    boolean drag(Font font, boolean configMode, int left, int top, double mouseX, double mouseY,
                 int button, double dragY) {
        if (button != 0 || configMode || Math.abs(dragY) < 1.0D
            || !this.usePanel.isDescriptionArea(mouseX, mouseY, left, top)) return false;
        this.usePanel.scrollDescription(font, dragY > 0 ? 1.0D : -1.0D);
        return true;
    }
}
