package cn.or15.cargoverse.client.preview;

import java.util.ArrayDeque;
import java.util.function.LongSupplier;

/** One global render-thread budget; placing more projectors does not multiply the build allowance. */
final class PreviewBuildQueue {
    interface Task {
        /** One bounded unit of work; true means this task no longer needs scheduling. */
        boolean step();
    }
    private final ArrayDeque<Task> tasks = new ArrayDeque<>();
    void add(Task task) { tasks.addLast(task); }
    void clear() { tasks.clear(); }
    int size() { return tasks.size(); }

    int pump(int maxSteps, long maxNanos, LongSupplier clock) {
        long start = clock.getAsLong();
        int steps = 0;
        while (!tasks.isEmpty() && steps < maxSteps && clock.getAsLong() - start < maxNanos) {
            Task task = tasks.removeFirst();
            boolean done = task.step();
            if (!done) tasks.addLast(task);
            steps++;
        }
        return steps;
    }
}
