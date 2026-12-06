package cn.or15.cargoverse.client.handbook;

import net.minecraft.resources.ResourceLocation;

/** Per-screen reading bookmark without link history. Reading never mutates player/world state. */
public final class HandbookReadingState {
    private Bookmark current;

    public record Bookmark(ResourceLocation id, int page, HandbookLayout.Anchor anchor) { }
    public record Position(Bookmark current) { }

    public boolean isOpen() { return current != null; }
    public Bookmark current() { return current; }
    public void open(ResourceLocation id) {
        if (current != null && current.id().equals(id)) return;
        current = new Bookmark(id, 0, null);
    }
    public void update(int page, HandbookLayout.Anchor anchor) {
        if (current != null) current = new Bookmark(current.id(), Math.max(0, page), anchor);
    }
    public void home() { current = null; }
    public Position position() { return new Position(current); }
    public void restore(Position position) {
        current = position == null ? null : position.current();
    }
}
