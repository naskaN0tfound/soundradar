package io.github.naskan0tfound.soundradar.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.naskan0tfound.soundradar.core.SoundRules;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

/**
 * Lets resource packs choose categories for their custom sounds with
 * {@code assets/soundradar/sound_categories.json}, for example
 * {@code {"mypack:boss.*": "hostile", "mypack:ambience": "hidden"}}. Higher packs win.
 */
final class PackRulesLoader implements ResourceManagerReloadListener {
    private final SoundRules rules;

    PackRulesLoader(SoundRules rules) {
        this.rules = rules;
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        Map<String, String> overrides = new LinkedHashMap<>();
        for (Resource resource : manager.getResourceStack(SoundRadarClient.id("sound_categories.json"))) {
            try (BufferedReader reader = resource.openAsReader()) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
                    if (entry.getValue().isJsonPrimitive()) {
                        overrides.put(entry.getKey(), entry.getValue().getAsString());
                    }
                }
            } catch (IOException | RuntimeException e) {
                SoundRadarClient.LOGGER.warn("Ignoring a broken sound_categories.json: {}", e.getMessage());
            }
        }
        rules.setPackOverrides(overrides);
    }
}
