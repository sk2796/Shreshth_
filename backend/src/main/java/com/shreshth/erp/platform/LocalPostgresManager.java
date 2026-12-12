package com.shreshth.erp.platform;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Manages a bundled/portable PostgreSQL instance for offline-first Windows desktop mode.
 * Data is persisted in {@code pgDataDir} (e.g. %APPDATA%\ShreshthAgroERP\pgdata) across restarts.
 */
public final class LocalPostgresManager {

    private static final Logger log = LoggerFactory.getLogger(LocalPostgresManager.class);

    private LocalPostgresManager() {
    }

    public static void ensureStartedIfConfigured() {
        boolean enabled = Boolean.parseBoolean(System.getProperty("shreshth.desktop.embedded-pg", "false"));
        if (!enabled) {
            return;
        }

        String binDirProp = System.getProperty("shreshth.desktop.pg-bin-dir", "./pgsql/bin");
        String dataDirProp = System.getProperty("shreshth.desktop.pg-data-dir",
                Path.of(System.getProperty("user.home"), "ShreshthAgroERP", "pgdata").toString());
        String port = System.getProperty("shreshth.desktop.pg-port", "5433");
        String user = System.getProperty("shreshth.desktop.pg-user", "shreshth");

        Path binDir = Path.of(binDirProp);
        Path dataDir = Path.of(dataDirProp);
        String ext = System.getProperty("os.name", "").toLowerCase().contains("win") ? ".exe" : "";
        Path initdb = binDir.resolve("initdb" + ext);
        Path pgCtl = binDir.resolve("pg_ctl" + ext);

        if (!Files.exists(pgCtl)) {
            log.warn("Bundled pg_ctl not found at {}; skipping embedded PostgreSQL startup", pgCtl);
            return;
        }

        try {
            Files.createDirectories(dataDir);
            if (!Files.exists(dataDir.resolve("PG_VERSION"))) {
                log.info("Initializing persistent local PostgreSQL data directory at {}", dataDir);
                runCommand(List.of(
                        initdb.toString(),
                        "-D", dataDir.toString(),
                        "-U", user,
                        "-A", "trust",
                        "-E", "UTF8"
                ));
            }

            log.info("Starting local PostgreSQL on port {} (data: {})", port, dataDir);
            runCommand(List.of(
                    pgCtl.toString(),
                    "-D", dataDir.toString(),
                    "-l", dataDir.resolve("postgres.log").toString(),
                    "-o", "-p " + port,
                    "start"
            ));

            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                try {
                    log.info("Stopping local PostgreSQL cleanly...");
                    runCommand(List.of(pgCtl.toString(), "-D", dataDir.toString(), "stop", "-m", "fast"));
                } catch (Exception ex) {
                    log.warn("Failed to stop local PostgreSQL cleanly: {}", ex.getMessage());
                }
            }, "local-pg-shutdown"));
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to start embedded local PostgreSQL", ex);
        }
    }

    private static void runCommand(List<String> cmd) throws IOException, InterruptedException {
        Process process = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        boolean finished = process.waitFor(30, TimeUnit.SECONDS);
        if (!finished || process.exitValue() != 0) {
            String output = new String(process.getInputStream().readAllBytes());
            throw new IllegalStateException("PostgreSQL command failed (" + String.join(" ", cmd) + "): " + output);
        }
    }
}
