package com.lendloop.controller;

import javax.swing.SwingWorker;
import java.util.concurrent.Callable;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

/**
 * Runs database work on a background thread and delivers the result on the Swing event
 * thread. The UI therefore never freezes while MySQL is being queried.
 */
public final class UiTask {

    private UiTask() {
    }

    public static <T> void run(Callable<T> work, Consumer<T> onSuccess, Consumer<Throwable> onError) {
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return work.call();
            }

            @Override
            protected void done() {
                try {
                    T result = get();
                    if (onSuccess != null) {
                        onSuccess.accept(result);
                    }
                } catch (ExecutionException e) {
                    if (onError != null) {
                        onError.accept(e.getCause() != null ? e.getCause() : e);
                    }
                } catch (InterruptedException | CancellationException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }
}
