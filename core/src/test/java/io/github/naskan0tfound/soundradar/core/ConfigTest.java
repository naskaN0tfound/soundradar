package io.github.naskan0tfound.soundradar.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class ConfigTest {
    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    private final List<String> warnings = new ArrayList<>();

    private Path file() {
        return folder.getRoot().toPath().resolve("sub").resolve("soundradar.json");
    }

    @Test
    public void aMissingFileIsCreatedWithDefaults() {
        RadarConfig config = ConfigIO.load(file(), warnings::add);
        assertTrue(Files.exists(file()));
        assertEquals(58f, config.radius, 0f);
        assertTrue(warnings.isEmpty());
    }

    @Test
    public void settingsSurviveARoundTrip() {
        RadarConfig config = new RadarConfig();
        config.radius = 90f;
        config.offsetY = -40;
        config.showOwnSounds = true;
        config.volumeMode = VolumeMode.FOLLOW_ALL;
        config.setEnabled(SoundType.WATER, false);
        config.setCustomColor(SoundType.CHEST, 0x123456);
        config.soundOverrides.put("mod:x", "hostile");
        assertTrue(ConfigIO.save(file(), config, warnings::add));

        RadarConfig loaded = ConfigIO.load(file(), warnings::add);
        assertEquals(90f, loaded.radius, 0f);
        assertEquals(-40, loaded.offsetY);
        assertTrue(loaded.showOwnSounds);
        assertEquals(VolumeMode.FOLLOW_ALL, loaded.volumeMode);
        assertFalse(loaded.isEnabled(SoundType.WATER));
        assertEquals(ColorPreset.CUSTOM, loaded.colorPreset);
        assertEquals(0x123456, loaded.rgb(SoundType.CHEST));
        assertEquals("hostile", loaded.soundOverrides.get("mod:x"));
        assertFalse(Files.exists(file().resolveSibling("soundradar.json.tmp")));
    }

    @Test
    public void aBrokenFileIsKeptAsideAndReplacedByDefaults() throws IOException {
        Files.createDirectories(file().getParent());
        Files.writeString(file(), "{ \"radius\": 90,, ", StandardCharsets.UTF_8);
        RadarConfig config = ConfigIO.load(file(), warnings::add);
        assertEquals(58f, config.radius, 0f);
        assertTrue(Files.exists(file().resolveSibling("soundradar.json.broken")));
        assertFalse(warnings.isEmpty());
    }

    @Test
    public void badValuesAreRepaired() throws IOException {
        Files.createDirectories(file().getParent());
        Files.writeString(file(), "{\"radius\": 99999, \"iconSize\": -3, \"opacity\": 7, \"colorPreset\": \"NEON\","
                + " \"volumeMode\": null, \"categories\": null, \"customColors\": {\"chest\": \"red\"},"
                + " \"maxIndicators\": 500}", StandardCharsets.UTF_8);
        RadarConfig config = ConfigIO.load(file(), warnings::add);
        assertEquals(RadarConfig.MAX_RADIUS, config.radius, 0f);
        assertEquals(RadarConfig.MIN_ICON, config.iconSize, 0f);
        assertEquals(1f, config.opacity, 0f);
        assertEquals(ColorPreset.FORTNITE, config.colorPreset);
        assertEquals(VolumeMode.CATEGORIES, config.volumeMode);
        assertEquals(RadarConfig.MAX_INDICATORS, config.maxIndicators);
        assertTrue(config.isEnabled(SoundType.CHEST));
        assertTrue(config.customColors.isEmpty());
    }

    @Test
    public void resetKeepsHandWrittenOverrides() {
        RadarConfig config = new RadarConfig();
        config.radius = 120f;
        config.setEnabled(SoundType.DOOR, false);
        config.soundOverrides.put("mod:x", "hidden");
        config.resetToDefaults();
        assertEquals(58f, config.radius, 0f);
        assertTrue(config.isEnabled(SoundType.DOOR));
        assertEquals("hidden", config.soundOverrides.get("mod:x"));
    }

    @Test
    public void rgbParsing() {
        assertEquals(0xFFAA00, RadarConfig.parseRgb("#ffaa00"));
        assertEquals(0x000001, RadarConfig.parseRgb("000001"));
        assertEquals(-1, RadarConfig.parseRgb("#fff"));
        assertEquals(-1, RadarConfig.parseRgb("zzzzzz"));
        assertEquals(-1, RadarConfig.parseRgb(null));
        assertEquals("#00ABCD", RadarConfig.formatRgb(0xFF00ABCD));
    }

    @Test
    public void colorblindPresetsSeparateThreatsFromLoot() {
        for (ColorPreset preset : List.of(ColorPreset.DEUTERANOPIA, ColorPreset.PROTANOPIA,
                ColorPreset.TRITANOPIA, ColorPreset.HIGH_CONTRAST)) {
            assertTrue(preset.name(), preset.rgb(SoundType.HOSTILE) != preset.rgb(SoundType.CHEST));
            assertTrue(preset.name(), preset.rgb(SoundType.HOSTILE) != preset.rgb(SoundType.FOOTSTEPS));
        }
    }
}
