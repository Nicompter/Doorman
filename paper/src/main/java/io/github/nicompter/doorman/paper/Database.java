package io.github.nicompter.doorman.paper;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import io.github.nicompter.doorman.core.storage.Dialect;

import java.io.File;

/** Opens the connection pool for the configured database. */
final class Database {

    private Database() {}

    record Opened(HikariDataSource dataSource, Dialect dialect) {}

    static Opened open(PluginSettings.Storage s, File dataFolder) {
        HikariConfig hc = new HikariConfig();
        hc.setPoolName("Doorman");
        Dialect dialect;
        if (s.mysql()) {
            hc.setDriverClassName("com.mysql.cj.jdbc.Driver");
            hc.setJdbcUrl("jdbc:mysql://" + s.host() + ":" + s.port() + "/" + s.database()
                    + "?useUnicode=true&characterEncoding=utf8&useSSL=false&allowPublicKeyRetrieval=true");
            hc.setUsername(s.username());
            hc.setPassword(s.password());
            hc.setMaximumPoolSize(s.poolSize());
            dialect = Dialect.MYSQL;
        } else {
            if (!s.type().equals("sqlite")) {
                throw new IllegalArgumentException("Unknown storage.type '" + s.type() + "', use sqlite or mysql");
            }
            dataFolder.mkdirs();
            hc.setDriverClassName("org.sqlite.JDBC");
            hc.setJdbcUrl("jdbc:sqlite:" + new File(dataFolder, "doorman.db").getAbsolutePath());
            // SQLite allows one writer at a time; one connection keeps it simple and safe.
            hc.setMaximumPoolSize(1);
            hc.addDataSourceProperty("journal_mode", "WAL");
            hc.addDataSourceProperty("busy_timeout", "5000");
            dialect = Dialect.SQLITE;
        }
        hc.setConnectionTimeout(10_000);
        return new Opened(new HikariDataSource(hc), dialect);
    }
}
