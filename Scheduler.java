package com.kensei.util;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Tiny server-thread task scheduler (ticked from ServerTickEvent END). */
public final class Scheduler {
    private Scheduler() {}

    private static final class Task {
        final long at; final Runnable run;
        Task(long at, Runnable run) { this.at = at; this.run = run; }
    }

    private static final List<Task> TASKS = new ArrayList<>();
    private static long now = 0;

    public static void later(int ticks, Runnable r) {
        TASKS.add(new Task(now + Math.max(0, ticks), r));
    }

    public static void tick() {
        now++;
        if (TASKS.isEmpty()) return;
        List<Task> due = new ArrayList<>();
        for (Iterator<Task> it = TASKS.iterator(); it.hasNext(); ) {
            Task t = it.next();
            if (t.at <= now) { due.add(t); it.remove(); }
        }
        for (Task t : due) {
            try { t.run.run(); } catch (Throwable ex) { ex.printStackTrace(); }
        }
    }

    public static void clear() { TASKS.clear(); }
}
