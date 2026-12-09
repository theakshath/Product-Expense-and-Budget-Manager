package com.expensemanager.storage;

import java.io.IOException;
import java.nio.file.Path;

/**
 * Interface defining contract for persistent data storage.
 * Demonstrates Interfaces and Abstraction.
 */
public interface DataStorage<T> {
    T load() throws IOException;

    void save(T data) throws IOException;

    Path getFilePath();
}
