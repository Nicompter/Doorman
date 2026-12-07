package io.github.nicompter.doorman.core.storage;

/** The SQL differences between the supported databases. */
public enum Dialect {
    SQLITE("INTEGER PRIMARY KEY AUTOINCREMENT", "TEXT"),
    MYSQL("BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY", "MEDIUMTEXT");

    final String autoIncrementPrimaryKey;
    final String longText;

    Dialect(String autoIncrementPrimaryKey, String longText) {
        this.autoIncrementPrimaryKey = autoIncrementPrimaryKey;
        this.longText = longText;
    }
}
