package cn.or15.cargoverse.client.screen;

/**
 * Keeps committed chapter/page selection separate from pending animation.
 */
final class PlayerShippingProfileNavigationState {
    private final PlayerShippingProfileContent content;
    private int chapterIndex;
    private int subPageIndex;

    PlayerShippingProfileNavigationState(
        PlayerShippingProfileContent content) {
        this.content = content;
    }

    int chapterIndex() {
        return chapterIndex;
    }

    int subPageIndex() {
        return subPageIndex;
    }

    int chapterCount() {
        return content.chapterCount();
    }

    boolean hasPreviousSubPage() {
        return subPageIndex > 0;
    }

    boolean hasNextSubPage() {
        return subPageIndex + 1 < content.subPageCount(chapterIndex);
    }

    Target chapterStart(int targetChapter) {
        validateChapter(targetChapter);
        return new Target(targetChapter, 0);
    }

    Target previousSubPage() {
        if (!hasPreviousSubPage()) {
            throw new IllegalStateException("Already at first sub-page");
        }
        return new Target(chapterIndex, subPageIndex - 1);
    }

    Target nextSubPage() {
        if (!hasNextSubPage()) {
            throw new IllegalStateException("Already at last sub-page");
        }
        return new Target(chapterIndex, subPageIndex + 1);
    }

    boolean isCurrent(Target target) {
        return chapterIndex == target.chapterIndex()
            && subPageIndex == target.subPageIndex();
    }

    boolean isForward(Target target) {
        return target.chapterIndex() > chapterIndex
            || target.chapterIndex() == chapterIndex
                && target.subPageIndex() > subPageIndex;
    }

    void commit(Target target) {
        validateChapter(target.chapterIndex());
        int subPageCount = content.subPageCount(target.chapterIndex());
        if (target.subPageIndex() < 0
            || target.subPageIndex() >= subPageCount) {
            throw new IndexOutOfBoundsException(
                "Sub-page index outside target chapter");
        }
        chapterIndex = target.chapterIndex();
        subPageIndex = target.subPageIndex();
    }

    private void validateChapter(int index) {
        if (index < 0 || index >= content.chapterCount()) {
            throw new IndexOutOfBoundsException(
                "Chapter index outside profile content");
        }
    }

    record Target(int chapterIndex, int subPageIndex) {
    }
}
