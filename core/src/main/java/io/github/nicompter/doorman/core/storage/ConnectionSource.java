package io.github.nicompter.doorman.core.storage;

import java.sql.Connection;
import java.sql.SQLException;

/** Hands out JDBC connections, usually backed by a connection pool. */
@FunctionalInterface
public interface ConnectionSource {
    Connection getConnection() throws SQLException;
}
