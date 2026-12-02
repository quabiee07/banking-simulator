package com.example.banking_simulator.util;

import com.example.banking_simulator.exceptions.AtmException;
import com.example.banking_simulator.exceptions.ValidationException;
import javafx.concurrent.Task;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

public class BackgroundTasks {
    private static final AtomicInteger COUNTER = new AtomicInteger();

    /**
     * Daemon threads so a pending task never keeps the JVM alive after the windows close.
     */
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "atm-worker-" + COUNTER.incrementAndGet());
        t.setDaemon(true);
        return t;
    });


    private BackgroundTasks() {
    }

    public static <T> Task<T> run(Callable<T> work, Consumer<T> onSuccess, Consumer<String> onError) {
        Task<T> task = new Task<>() {
            @Override
            protected T call() throws Exception {
                return work.call();                       // worker thread
            }
        };
        task.setOnSucceeded(e -> onSuccess.accept(task.getValue()));          // FX thread
        task.setOnFailed(e -> onError.accept(friendlyMessage(task.getException()))); // FX thread
        EXECUTOR.submit(task);
        return task;
    }

    public static String friendlyMessage(Throwable t) {
        if (t instanceof ValidationException || t instanceof AtmException) {
            if (t.getCause() != null) {
                System.err.println("[ATM] " + t.getMessage() + " Cause: " + t.getCause());
            }
            return t.getMessage();
        }
        System.err.println("[ATM] Unexpected background error:");
        if (t != null) {
            t.printStackTrace();
        }
        return "Something went wrong. Please try again.";
    }

}
