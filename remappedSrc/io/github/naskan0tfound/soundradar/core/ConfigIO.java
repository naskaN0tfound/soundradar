package io.github.naskan0tfound.soundradar.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.function.Consumer;

/** Loads and saves {@link RadarConfig} as JSON. Never throws: a bad file must not stop the game. */
public final class ConfigIO {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private ConfigIO() {
    }

    /**
     * Reads the config, creating it with defaults if missing. An unreadable file is moved aside to
     * {@code <name>.broken} so that hand edits are not lost.
     */
    public static RadarConfig load(Path file, Consumer<String> warn) {
        if (!Files.exists(file)) {
            RadarConfig defaults = new RadarConfig();
            save(file, defaults, warn);
            return defaults;
        }
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            RadarConfig config = GSON.fromJson(reader, RadarConfig.class);
            if (config != null) {
                return config.sanitize();
            }
            warn.accept("Config file is empty, using defaults: " + file);
        } catch (IOException | JsonParseException | NumberFormatException e) {
            warn.accept("Could not read " + file + ", using defaults: " + e.getMessage());
        }
        try {
            Files.move(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            warn.accept("Could not back up the old config: " + e.getMessage());
        }
        return new RadarConfig();
    }

    /** Writes through a temporary file so a crash cannot leave a half-written config. */
    public static boolean save(Path file, RadarConfig config, Consumer<String> warn) {
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (Writer writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                GSON.toJson(config, writer);
            }
            try {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException e) {
            warn.accept("Could not save " + file + ": " + e.getMessage());
            return false;
        }
    }
}
