package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.cargo.CargoInstanceSnapshot;
import cn.or15.cargoverse.menu.ShipIdentifierMenu;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import cn.or15.cargoverse.client.screen.ShipIdentifierListItems.PreviewEntry;
import cn.or15.cargoverse.client.screen.ShipIdentifierListItems.PriceMultiplierEntry;
import cn.or15.cargoverse.client.screen.ShipIdentifierListItems.TaskListEntry;

/** Owns selection, scrolling, feedback, and editable list state for the identifier UI. */
final class ShipIdentifierScreenState {
    private final CargoScrollArea useScroll;
    private final CargoDescriptionPanel description = new CargoDescriptionPanel();
    private List<PreviewEntry> previews = List.of();
    private int selectedPreview = -1;
    private String feedback = "";
    private boolean feedbackSuccess = true;
    private final List<String> cargoDefinitionIds = new ArrayList<>();
    private List<TaskListEntry> taskPool = List.of();
    private int selectedTask = -1;
    private int taskOffset;
    private final List<PriceMultiplierEntry> priceMultipliers = new ArrayList<>();
    private int selectedMultiplier = -1;
    private int multiplierOffset;

    ShipIdentifierScreenState(int visibleRows) { this.useScroll = new CargoScrollArea(visibleRows); }

    void rebuildPreviews(ShipIdentifierMenu menu) {
        List<PreviewEntry> out = new ArrayList<>();
        for (ShipIdentifierMenu.BuybackPreviewEntry entry : menu.getPreviewEntries()) {
            String title = entry.title();
            if (title == null || title.isBlank())
                title = entry.snapshot().displayName().isBlank() ? "Cargo " + entry.shipId() : entry.snapshot().displayName();
            out.add(new PreviewEntry(entry.shipId(), entry.cargoDefinitionId(), entry.cargoType(),
                entry.cargoLevel(), title, entry.mass(), entry.snapshot(), entry.pricePreview()));
        }
        this.previews = List.copyOf(out);
        this.selectedPreview = out.isEmpty() ? -1 : Mth.clamp(this.selectedPreview, 0, out.size() - 1);
        this.useScroll.reset(out.size());
    }

    void resetEditState(Function<String, CargoInstanceSnapshot> snapshots,
                        Function<String, String> missingTitle) {
        this.cargoDefinitionIds.clear();
        this.priceMultipliers.clear();
        rebuildTaskPool(snapshots, missingTitle);
    }

    boolean addTasks(List<String> incoming, Function<String, CargoInstanceSnapshot> snapshots,
                     Function<String, String> missingTitle) {
        boolean changed = false;
        for (String id : incoming) if (!this.cargoDefinitionIds.contains(id)) {
            this.cargoDefinitionIds.add(id);
            changed = true;
        }
        if (changed) rebuildTaskPool(snapshots, missingTitle);
        return changed;
    }

    void removeSelectedTask(Function<String, CargoInstanceSnapshot> snapshots,
                            Function<String, String> missingTitle) {
        TaskListEntry selected = selectedTask();
        if (selected == null) return;
        this.cargoDefinitionIds.remove(selected.cargoDefinitionId());
        if (this.selectedTask >= this.cargoDefinitionIds.size()) this.selectedTask = this.cargoDefinitionIds.size() - 1;
        rebuildTaskPool(snapshots, missingTitle);
    }

    private void rebuildTaskPool(Function<String, CargoInstanceSnapshot> snapshots,
                                 Function<String, String> missingTitle) {
        List<TaskListEntry> entries = new ArrayList<>();
        for (String id : this.cargoDefinitionIds) {
            CargoInstanceSnapshot snapshot = snapshots.apply(id);
            entries.add(new TaskListEntry(id, snapshot.isEmpty() ? missingTitle.apply(id) : snapshot.displayName()));
        }
        this.taskPool = List.copyOf(entries);
        this.selectedTask = entries.isEmpty() ? -1 : Mth.clamp(this.selectedTask, 0, entries.size() - 1);
        setTaskOffset(this.taskOffset);
    }

    void refreshTaskPool(Function<String, CargoInstanceSnapshot> snapshots,
                         Function<String, String> missingTitle) {
        rebuildTaskPool(snapshots, missingTitle);
    }

    void loadPriceMultipliers(String raw) {
        this.priceMultipliers.clear();
        for (String token : CargoTerminalScreenSupport.safe(raw).split("[,\\n\\r]+")) {
            String[] pieces = token.trim().split("[:=]", 2);
            if (pieces.length == 2 && !pieces[0].trim().isBlank() && !pieces[1].trim().isBlank())
                this.priceMultipliers.add(new PriceMultiplierEntry(pieces[0].trim(), pieces[1].trim()));
        }
        this.selectedMultiplier = this.priceMultipliers.isEmpty() ? -1 : 0;
        setMultiplierOffset(this.multiplierOffset);
    }

    boolean addPriceMultiplier(String type, String rawMultiplier) {
        if (type.isBlank() || rawMultiplier.isBlank()) return false;
        String multiplier;
        try { multiplier = CargoTerminalScreenSupport.formatMultiplier(Math.max(0.0D, Double.parseDouble(rawMultiplier))); }
        catch (NumberFormatException ignored) { return false; }
        for (int i = 0; i < this.priceMultipliers.size(); i++) {
            if (this.priceMultipliers.get(i).cargoType().equals(type)) {
                this.priceMultipliers.set(i, new PriceMultiplierEntry(type, multiplier));
                this.selectedMultiplier = i;
                return true;
            }
        }
        this.priceMultipliers.add(new PriceMultiplierEntry(type, multiplier));
        this.selectedMultiplier = this.priceMultipliers.size() - 1;
        setMultiplierOffset(this.multiplierOffset);
        return true;
    }

    void removeSelectedMultiplier() {
        if (this.selectedMultiplier < 0 || this.selectedMultiplier >= this.priceMultipliers.size()) return;
        this.priceMultipliers.remove(this.selectedMultiplier);
        if (this.selectedMultiplier >= this.priceMultipliers.size()) this.selectedMultiplier = this.priceMultipliers.size() - 1;
        setMultiplierOffset(this.multiplierOffset);
    }

    String serializePriceMultipliers() {
        return this.priceMultipliers.stream().filter(entry -> !entry.cargoType().isBlank() && !entry.multiplier().isBlank())
            .map(entry -> entry.cargoType() + "=" + entry.multiplier()).reduce((a, b) -> a + "," + b).orElse("");
    }

    List<PreviewEntry> previews() { return this.previews; }
    PreviewEntry selectedPreview() { return valid(this.selectedPreview, this.previews) ? this.previews.get(this.selectedPreview) : null; }
    int selectedPreviewIndex() { return this.selectedPreview; }
    void selectPreview(int index) { if (valid(index, this.previews)) { this.selectedPreview = index; this.description.reset(); } }
    CargoScrollArea useScroll() { return this.useScroll; }
    CargoDescriptionPanel description() { return this.description; }
    List<TaskListEntry> taskPool() { return this.taskPool; }
    TaskListEntry selectedTask() { return valid(this.selectedTask, this.taskPool) ? this.taskPool.get(this.selectedTask) : null; }
    int selectedTaskIndex() { return this.selectedTask; }
    void selectTask(int index) { if (valid(index, this.taskPool)) this.selectedTask = index; }
    int taskOffset() { return this.taskOffset; }
    void setTaskOffset(int value) { this.taskOffset = Mth.clamp(value, 0, Math.max(0, this.taskPool.size() - ShipIdentifierScreenLayout.EDIT_ROWS_VISIBLE)); }
    List<PriceMultiplierEntry> priceMultipliers() { return this.priceMultipliers; }
    int selectedMultiplierIndex() { return this.selectedMultiplier; }
    int multiplierOffset() { return this.multiplierOffset; }
    void selectMultiplier(int index) { if (valid(index, this.priceMultipliers)) this.selectedMultiplier = index; }
    void setMultiplierOffset(int value) { this.multiplierOffset = Mth.clamp(value, 0, Math.max(0, this.priceMultipliers.size() - ShipIdentifierScreenLayout.PREFERENCE_ROWS_VISIBLE)); }
    void feedback(String message, boolean success) { this.feedback = CargoTerminalScreenSupport.safe(message); this.feedbackSuccess = success; }
    String feedback() { return this.feedback; }
    boolean feedbackSuccess() { return this.feedbackSuccess; }

    private static boolean valid(int index, List<?> list) { return index >= 0 && index < list.size(); }
}
