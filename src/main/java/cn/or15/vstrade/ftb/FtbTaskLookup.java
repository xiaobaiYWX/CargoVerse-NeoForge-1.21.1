package cn.or15.vstrade.ftb;

import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.task.Task;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

public final class FtbTaskLookup {
    private FtbTaskLookup() {
    }

    public static Collection<Task> getAllTasks() {
        Object questFile = ServerQuestFile.INSTANCE;
        if (questFile == null) {
            return List.of();
        }
        return unwrapTasksReflectively(questFile);
    }

    public static Task findTaskById(long id) {
        for (Task task : getAllTasks()) {
            if (task != null && task.getId() == id) {
                return task;
            }
        }
        return null;
    }

    static Collection<Task> unwrapTasksReflectively(Object questFile) {
        for (String methodName : List.of("getAllTasks", "getTasks")) {
            try {
                Method method = questFile.getClass().getMethod(methodName);
                Object value = method.invoke(questFile);
                Collection<Task> converted = unwrapTasks(value);
                if (!converted.isEmpty()) {
                    return converted;
                }
            } catch (Exception ignored) {
            }
        }

        for (String fieldName : List.of("tasks", "allTasks")) {
            try {
                Field field = questFile.getClass().getDeclaredField(fieldName);
                field.setAccessible(true);
                Object value = field.get(questFile);
                Collection<Task> converted = unwrapTasks(value);
                if (!converted.isEmpty()) {
                    return converted;
                }
            } catch (Exception ignored) {
            }
        }

        return List.of();
    }

    private static Collection<Task> unwrapTasks(Object value) {
        if (value instanceof Collection<?> collection) {
            List<Task> out = new ArrayList<>();
            for (Object element : collection) {
                if (element instanceof Task task) {
                    out.add(task);
                }
            }
            return out;
        }

        if (value instanceof Map<?, ?> map) {
            List<Task> out = new ArrayList<>();
            for (Object element : map.values()) {
                if (element instanceof Task task) {
                    out.add(task);
                }
            }
            return out;
        }

        return List.of();
    }
}
