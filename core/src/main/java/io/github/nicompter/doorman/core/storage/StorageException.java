package io.github.nicompter.doorman.core.storage;

/** A database call failed. */
public final class StorageException extends RuntimeException {
    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
