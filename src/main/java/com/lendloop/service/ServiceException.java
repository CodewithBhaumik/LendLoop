package com.lendloop.service;

/**
 * A business-rule violation with a message that is safe and friendly to show to the
 * user, e.g. "You can't borrow your own item." Unexpected technical failures use other
 * exception types and are shown with a generic message instead.
 */
public class ServiceException extends RuntimeException {

    public ServiceException(String message) {
        super(message);
    }
}
