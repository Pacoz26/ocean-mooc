package com.oceanmooc.backend.config;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;

/**
 * H2 silently opens an existing file database read-only when {@code <path>.mv.db}
 * is not writable (for example after a copy that preserved the Windows
 * read-only attribute). A portable restart would then serve reads but reject
 * every write with {@code The database is read only (90097)}.
 *
 * <p>Clear the read-only flag on the database files before the datasource is
 * created, or fail startup with the offending path instead of running in a
 * read-only state.</p>
 */
public class H2DatabaseFileEnvironmentPostProcessor
        implements EnvironmentPostProcessor, Ordered {

    private static final String H2_FILE_PREFIX = "jdbc:h2:file:";

    @Override
    public void postProcessEnvironment(
            ConfigurableEnvironment environment,
            SpringApplication application
    ) {
        String url;
        try {
            url = environment.getProperty("spring.datasource.url");
        } catch (IllegalArgumentException unresolvedPlaceholder) {
            return;
        }
        if (url == null || !url.toLowerCase(Locale.ROOT).startsWith(H2_FILE_PREFIX)) {
            return;
        }
        String rawPath = url.substring(H2_FILE_PREFIX.length());
        int optionStart = rawPath.indexOf(';');
        if (optionStart >= 0) {
            rawPath = rawPath.substring(0, optionStart);
        }
        rawPath = rawPath.trim();
        if (rawPath.isEmpty()) {
            return;
        }
        if (rawPath.startsWith("~")) {
            rawPath = System.getProperty("user.home") + rawPath.substring(1);
        }
        ensureWritable(Paths.get(rawPath).toAbsolutePath().normalize());
    }

    private void ensureWritable(Path databasePath) {
        Path parent = databasePath.getParent();
        if (parent != null) {
            try {
                Files.createDirectories(parent);
            } catch (IOException exception) {
                throw new IllegalStateException(
                        "Cannot create H2 database directory: " + parent, exception);
            }
            ensureWritableDirectory(parent);
        }
        String fileName = databasePath.getFileName().toString();
        if (parent != null && Files.isDirectory(parent)) {
            try (DirectoryStream<Path> files = Files.newDirectoryStream(parent)) {
                for (Path file : files) {
                    if (Files.isRegularFile(file)
                            && file.getFileName().toString().startsWith(fileName + ".")) {
                        ensureWritableFile(file);
                    }
                }
            } catch (IOException exception) {
                throw new IllegalStateException(
                        "Cannot inspect H2 database directory: " + parent, exception);
            }
        }
        Path mvFile = databasePath.resolveSibling(fileName + ".mv.db");
        if (Files.isRegularFile(mvFile)) {
            ensureWritableFile(mvFile);
        }
    }

    private void ensureWritableDirectory(Path directory) {
        if (canCreateTempFile(directory)) {
            return;
        }
        try {
            directory.toFile().setWritable(true);
        } catch (SecurityException ignored) {
            // The real write probe below is authoritative.
        }
        if (canCreateTempFile(directory)) {
            return;
        }
        throw new IllegalStateException("H2 database directory is not writable: " + directory);
    }

    /**
     * Some Windows restricted sessions report {@code Files.isWritable} as false
     * for directories where file creation, writing and deletion still succeed.
     * Probe an actual temp file instead of trusting the attribute check.
     */
    private boolean canCreateTempFile(Path directory) {
        if (!Files.isDirectory(directory)) {
            return false;
        }
        Path probe = null;
        try {
            probe = Files.createTempFile(directory, ".ocean-h2-write-probe-", ".tmp");
            Files.writeString(probe, "probe");
            if (!"probe".equals(Files.readString(probe))) {
                return false;
            }
            return true;
        } catch (IOException | SecurityException exception) {
            return false;
        } finally {
            if (probe != null) {
                try {
                    Files.deleteIfExists(probe);
                } catch (IOException | SecurityException ignored) {
                    // Best effort cleanup; write probe result is what matters.
                }
            }
        }
    }

    private void ensureWritableFile(Path file) {
        if (!Files.isRegularFile(file)) {
            return;
        }
        try {
            if (!Files.isWritable(file)) {
                file.toFile().setWritable(true);
            }
        } catch (SecurityException ignored) {
            // The real open-for-write probe below is authoritative.
        }
        try (RandomAccessFile ignored = new RandomAccessFile(file.toFile(), "rw")) {
            // Opening for write fails on read-only files and read-only ACLs.
        } catch (IOException | SecurityException exception) {
            throw new IllegalStateException("H2 database file is not writable: " + file, exception);
        }
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
