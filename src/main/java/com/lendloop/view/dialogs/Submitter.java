package com.lendloop.view.dialogs;

import java.util.function.Consumer;

/**
 * How a dialog hands its data to a controller: the controller runs the work in the
 * background, then calls {@code onSuccess} (dialog closes) or {@code onError} (dialog
 * stays open and shows the message).
 */
@FunctionalInterface
public interface Submitter<T> {
    void submit(T data, Runnable onSuccess, Consumer<String> onError);
}
