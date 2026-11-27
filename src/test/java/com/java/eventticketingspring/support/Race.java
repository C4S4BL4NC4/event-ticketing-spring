package com.java.eventticketingspring.support;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/** Runs tasks on separate threads and releases them all at the same instant, to provoke real races. */
public final class Race {

    private Race() {}

    /** @return each task's result, in the order the tasks were given */
    public static <T> List<T> run(List<Callable<T>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        CountDownLatch ready = new CountDownLatch(tasks.size());
        CountDownLatch go = new CountDownLatch(1);
        try {
            List<Future<T>> futures = tasks.stream().map(task -> pool.submit(() -> {
                ready.countDown();
                go.await(); // every thread waits here until all are ready
                return task.call();
            })).toList();
            ready.await();
            go.countDown();

            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get(30, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    /** Convenience: the same task {@code times} times. */
    public static <T> List<T> run(int times, Callable<T> task) throws Exception {
        return run(java.util.Collections.nCopies(times, task));
    }
}
