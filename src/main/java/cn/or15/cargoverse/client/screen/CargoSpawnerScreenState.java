package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.cargo.CargoDefinitionSelection;
import cn.or15.cargoverse.cargo.CargoInstanceSnapshot;
import cn.or15.cargoverse.menu.CargoPricePreview;
import cn.or15.cargoverse.menu.CargoSpawnerMenu;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import cn.or15.cargoverse.client.screen.CargoSpawnerListItems.TaskListEntry;

/** Owns inventory, selection, scrolling, and editable pool state for the spawner UI. */
final class CargoSpawnerScreenState {
    private final CargoScrollArea useScroll;
    private final CargoDescriptionPanel description = new CargoDescriptionPanel();
    private List<TaskListEntry> displayed = List.of();
    private Map<String, Integer> stocks = Map.of();
    private int selectedDisplayed = -1;
    private final List<String> cargoDefinitionIds = new ArrayList<>();
    private final Map<String, Integer> weights = new LinkedHashMap<>();
    private List<TaskListEntry> taskPool = List.of();
    private int selectedTask = -1;
    private int taskOffset;

    CargoSpawnerScreenState(int visibleRows) { this.useScroll = new CargoScrollArea(visibleRows); }

    void loadEdit(String ids, String rawWeights, CargoSpawnerMenu menu, Function<String, String> missingTitle) {
        this.cargoDefinitionIds.clear();
        this.weights.clear();
        this.cargoDefinitionIds.addAll(CargoDefinitionSelection.parseCargoDefinitionIds(ids));
        this.weights.putAll(CargoDefinitionSelection.parseCargoDefinitionWeights(rawWeights));
        rebuildTaskPool(menu, missingTitle);
    }

    void rebuildDisplayed(CargoSpawnerMenu menu, Function<String, String> missingTitle) {
        List<TaskListEntry> entries = new ArrayList<>();
        for (String slot : menu.getSaleSlotKeys()) {
            String id = menu.getCargoDefinitionId(slot);
            CargoInstanceSnapshot snapshot = menu.getCargoDisplaySnapshot(slot);
            entries.add(snapshot.isEmpty()
                ? new TaskListEntry(slot, id, missingTitle.apply(id), CargoPricePreview.EMPTY, 1, 0)
                : new TaskListEntry(slot, id, snapshot.displayName(), menu.getSalePreview(slot), 1, remainingStock(menu, slot)));
        }
        this.displayed = List.copyOf(entries);
        this.selectedDisplayed = entries.isEmpty() ? -1 : Mth.clamp(this.selectedDisplayed, 0, entries.size() - 1);
        this.useScroll.reset(entries.size());
    }

    void applyStocks(Map<String, Integer> remainingStocks, CargoSpawnerMenu menu) {
        this.stocks = remainingStocks == null ? Map.of() : Map.copyOf(remainingStocks);
        this.displayed = this.displayed.stream()
            .map(entry -> entry.withRemainingStock(remainingStock(menu, entry.saleSlotKey()))).toList();
        this.selectedDisplayed = this.displayed.isEmpty() ? -1 : Mth.clamp(this.selectedDisplayed, 0, this.displayed.size() - 1);
    }

    boolean addTasks(List<String> incoming, CargoSpawnerMenu menu, Function<String, String> missingTitle) {
        boolean changed = false;
        for (String id : incoming) if (!this.cargoDefinitionIds.contains(id)) {
            this.cargoDefinitionIds.add(id);
            this.weights.putIfAbsent(id, 1);
            changed = true;
        }
        if (changed) rebuildTaskPool(menu, missingTitle);
        return changed;
    }

    void saveSelectedWeight(int weight, CargoSpawnerMenu menu, Function<String, String> missingTitle) {
        TaskListEntry selected = selectedTask();
        if (selected == null) return;
        this.weights.put(selected.cargoDefinitionId(), Math.max(1, weight));
        rebuildTaskPool(menu, missingTitle);
    }

    void removeSelectedTask(CargoSpawnerMenu menu, Function<String, String> missingTitle) {
        TaskListEntry selected = selectedTask();
        if (selected == null) return;
        this.cargoDefinitionIds.remove(selected.cargoDefinitionId());
        this.weights.remove(selected.cargoDefinitionId());
        if (this.selectedTask >= this.cargoDefinitionIds.size()) this.selectedTask = this.cargoDefinitionIds.size() - 1;
        rebuildTaskPool(menu, missingTitle);
    }

    private void rebuildTaskPool(CargoSpawnerMenu menu, Function<String, String> missingTitle) {
        List<TaskListEntry> entries = new ArrayList<>();
        for (String id : this.cargoDefinitionIds) {
            CargoInstanceSnapshot snapshot = menu.getCargoDisplaySnapshot(id);
            int weight = Math.max(1, this.weights.getOrDefault(id, 1));
            entries.add(new TaskListEntry(id, id, snapshot.isEmpty() ? missingTitle.apply(id) : snapshot.displayName(),
                CargoPricePreview.EMPTY, weight, 0));
        }
        this.taskPool = List.copyOf(entries);
        this.selectedTask = entries.isEmpty() ? -1 : Mth.clamp(this.selectedTask, 0, entries.size() - 1);
        setTaskOffset(this.taskOffset);
    }

    int remainingStock(CargoSpawnerMenu menu, String slot) {
        return this.stocks.containsKey(slot) ? Math.max(-1, this.stocks.get(slot)) : menu.getRemainingStock(slot);
    }
    List<TaskListEntry> displayed() { return this.displayed; }
    TaskListEntry selectedDisplayed() { return valid(this.selectedDisplayed, this.displayed) ? this.displayed.get(this.selectedDisplayed) : null; }
    int selectedDisplayedIndex() { return this.selectedDisplayed; }
    void selectDisplayed(int index) { if (valid(index, this.displayed)) { this.selectedDisplayed = index; this.description.reset(); } }
    CargoScrollArea useScroll() { return this.useScroll; }
    CargoDescriptionPanel description() { return this.description; }
    List<TaskListEntry> taskPool() { return this.taskPool; }
    TaskListEntry selectedTask() { return valid(this.selectedTask, this.taskPool) ? this.taskPool.get(this.selectedTask) : null; }
    int selectedTaskIndex() { return this.selectedTask; }
    void selectTask(int index) { if (valid(index, this.taskPool)) this.selectedTask = index; }
    int taskOffset() { return this.taskOffset; }
    void setTaskOffset(int value) { this.taskOffset = Mth.clamp(value, 0, Math.max(0, this.taskPool.size() - CargoSpawnerScreenLayout.EDIT_ROWS_VISIBLE)); }
    int maxTaskOffset() { return Math.max(0, this.taskPool.size() - CargoSpawnerScreenLayout.EDIT_ROWS_VISIBLE); }

    private static boolean valid(int index, List<?> list) { return index >= 0 && index < list.size(); }
}
