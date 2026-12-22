package io.github.naskan0tfound.soundradar.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import org.junit.Test;

public class SoundClassifierTest {

    private static void expect(SoundType type, String path, SoundSource source) {
        assertEquals(path + " [" + source + "]", type, SoundClassifier.classify("minecraft", path, source));
    }

    @Test
    public void footsteps() {
        expect(SoundType.FOOTSTEPS, "block.grass.step", SoundSource.PLAYERS);
        expect(SoundType.FOOTSTEPS, "block.stone.fall", SoundSource.PLAYERS);
        expect(SoundType.FOOTSTEPS, "block.wool.step", SoundSource.HOSTILE);
        assertTrue(SoundClassifier.isThreat(SoundType.FOOTSTEPS, SoundSource.HOSTILE));
    }

    @Test
    public void mobsFollowTheGameCategory() {
        expect(SoundType.HOSTILE, "entity.zombie.ambient", SoundSource.HOSTILE);
        expect(SoundType.HOSTILE, "entity.zombie.step", SoundSource.HOSTILE);
        expect(SoundType.PASSIVE, "entity.cow.ambient", SoundSource.NEUTRAL);
        expect(SoundType.PASSIVE, "entity.wolf.ambient", SoundSource.NEUTRAL);
        // Played by command, so the category says nothing.
        expect(SoundType.HOSTILE, "entity.creeper.hurt", SoundSource.MASTER);
        expect(SoundType.PASSIVE, "entity.sheep.ambient", SoundSource.MASTER);
    }

    @Test
    public void containersDoorsAndBlocks() {
        expect(SoundType.CHEST, "block.chest.open", SoundSource.BLOCKS);
        expect(SoundType.CHEST, "block.ender_chest.close", SoundSource.BLOCKS);
        expect(SoundType.CHEST, "block.barrel.open", SoundSource.BLOCKS);
        expect(SoundType.CHEST, "block.shulker_box.open", SoundSource.BLOCKS);
        expect(SoundType.CHEST, "block.copper_chest_oxidized.open", SoundSource.BLOCKS);
        expect(SoundType.DOOR, "block.wooden_door.open", SoundSource.BLOCKS);
        expect(SoundType.DOOR, "block.iron_trapdoor.close", SoundSource.BLOCKS);
        expect(SoundType.DOOR, "block.fence_gate.open", SoundSource.BLOCKS);
        expect(SoundType.BLOCK_BREAK, "block.stone.break", SoundSource.BLOCKS);
        expect(SoundType.BLOCK_BREAK, "block.stone.hit", SoundSource.BLOCKS);
        expect(SoundType.BLOCK_PLACE, "block.wood.place", SoundSource.BLOCKS);
        expect(SoundType.BLOCK_BREAK, "block.wooden_door.break", SoundSource.BLOCKS);
        expect(SoundType.MECHANISM, "block.lever.click", SoundSource.BLOCKS);
        expect(SoundType.MUSIC, "block.note_block.harp", SoundSource.RECORDS);
    }

    @Test
    public void dangers() {
        expect(SoundType.EXPLOSION, "entity.generic.explode", SoundSource.BLOCKS);
        expect(SoundType.EXPLOSION, "entity.creeper.primed", SoundSource.HOSTILE);
        expect(SoundType.EXPLOSION, "entity.tnt.primed", SoundSource.BLOCKS);
        expect(SoundType.EXPLOSION, "entity.dragon_fireball.explode", SoundSource.HOSTILE);
        expect(SoundType.PROJECTILE, "entity.arrow.shoot", SoundSource.NEUTRAL);
        expect(SoundType.PROJECTILE, "entity.arrow.hit", SoundSource.NEUTRAL);
        expect(SoundType.PROJECTILE, "entity.skeleton.shoot", SoundSource.HOSTILE);
        expect(SoundType.PROJECTILE, "item.crossbow.shoot", SoundSource.PLAYERS);
        expect(SoundType.PROJECTILE, "item.trident.throw", SoundSource.PLAYERS);
        expect(SoundType.HOSTILE, "entity.warden.sonic_boom", SoundSource.HOSTILE);
        expect(SoundType.HOSTILE, "block.sculk_shrieker.shriek", SoundSource.BLOCKS);
        expect(SoundType.COMBAT, "entity.player.attack.sweep", SoundSource.PLAYERS);
        expect(SoundType.COMBAT, "item.shield.block", SoundSource.PLAYERS);
        expect(SoundType.COMBAT, "item.spear.lunge_1", SoundSource.PLAYERS);
    }

    @Test
    public void liquidsVehiclesAndItems() {
        expect(SoundType.WATER, "block.water.ambient", SoundSource.BLOCKS);
        expect(SoundType.WATER, "entity.generic.splash", SoundSource.PLAYERS);
        expect(SoundType.WATER, "item.bucket.empty", SoundSource.BLOCKS);
        expect(SoundType.LAVA_FIRE, "block.lava.pop", SoundSource.BLOCKS);
        expect(SoundType.LAVA_FIRE, "item.bucket.fill_lava", SoundSource.BLOCKS);
        expect(SoundType.LAVA_FIRE, "block.fire.ambient", SoundSource.BLOCKS);
        expect(SoundType.VEHICLE, "entity.minecart.riding", SoundSource.NEUTRAL);
        expect(SoundType.VEHICLE, "entity.boat.paddle_water", SoundSource.NEUTRAL);
        expect(SoundType.ELYTRA, "item.elytra.flying", SoundSource.PLAYERS);
        expect(SoundType.ELYTRA, "item.armor.equip_elytra", SoundSource.PLAYERS);
        expect(SoundType.PICKUP, "entity.item.pickup", SoundSource.PLAYERS);
        expect(SoundType.PICKUP, "entity.experience_orb.pickup", SoundSource.PLAYERS);
        expect(SoundType.CONSUME, "entity.generic.eat", SoundSource.PLAYERS);
        expect(SoundType.CONSUME, "entity.generic.drink", SoundSource.PLAYERS);
        expect(SoundType.CONSUME, "entity.player.burp", SoundSource.PLAYERS);
        expect(SoundType.ENVIRONMENT, "ambient.cave", SoundSource.AMBIENT);
        expect(SoundType.ENVIRONMENT, "weather.rain", SoundSource.WEATHER);
        expect(SoundType.ENVIRONMENT, "entity.lightning_bolt.thunder", SoundSource.WEATHER);
        expect(SoundType.MUSIC, "music_disc.cat", SoundSource.RECORDS);
    }

    @Test
    public void menusAndMusicAreNeverShown() {
        assertNull(SoundClassifier.classify("minecraft", "ui.button.click", SoundSource.MASTER));
        assertNull(SoundClassifier.classify("minecraft", "ui.button.click", SoundSource.UI));
        assertNull(SoundClassifier.classify("minecraft", "music.game", SoundSource.MUSIC));
        assertNull(SoundClassifier.classify("minecraft", "music.creative", SoundSource.MASTER));
        assertNull(SoundClassifier.classify("minecraft", "intentionally_empty", SoundSource.BLOCKS));
    }

    @Test
    public void everyVanillaSoundHasACategory() throws IOException {
        List<String> ids = vanillaIds();
        assertTrue("fixture looks truncated", ids.size() > 1800);
        EnumSet<SoundType> used = EnumSet.noneOf(SoundType.class);
        List<String> other = new ArrayList<>();
        for (String id : ids) {
            boolean silent = id.startsWith("ui.") || id.startsWith("music.") || id.equals("intentionally_empty");
            SoundType type = SoundClassifier.classify("minecraft", id, SoundSource.BLOCKS);
            if (silent) {
                if (id.equals("ui.hud.bubble_pop")) {
                    continue;
                }
                assertNull(id, type);
                continue;
            }
            assertNotNull(id, type);
            used.add(type);
            if (type == SoundType.OTHER) {
                other.add(id);
            }
        }
        assertEquals("vanilla sounds must not fall through to OTHER", List.of(), other);
        assertEquals("every category except OTHER is reachable", EnumSet.complementOf(EnumSet.of(SoundType.OTHER)),
                used);
    }

    @Test
    public void customSoundsMatchWholeWords() {
        assertEquals(SoundType.EXPLOSION,
                SoundClassifier.classify("mypack", "weapons.grenade_2", SoundSource.MASTER));
        assertEquals(SoundType.PROJECTILE,
                SoundClassifier.classify("guns", "rifle.shot1", SoundSource.MASTER));
        assertEquals(SoundType.FOOTSTEPS,
                SoundClassifier.classify("mypack", "monster/footstep3", SoundSource.HOSTILE));
        assertEquals(SoundType.CHEST,
                SoundClassifier.classify("minecraft", "custom.lootbox.open", SoundSource.MASTER));
        // "eat" must not match inside "weather" or "heartbeat".
        assertEquals(SoundType.OTHER, SoundClassifier.classify("mypack", "weathervane", SoundSource.MASTER));
        assertEquals(SoundType.OTHER, SoundClassifier.classify("mypack", "heartbeat", SoundSource.MASTER));
    }

    @Test
    public void unknownCustomSoundsUseTheGameCategory() {
        assertEquals(SoundType.HOSTILE, SoundClassifier.classify("mod", "gribbly", SoundSource.HOSTILE));
        assertEquals(SoundType.PASSIVE, SoundClassifier.classify("mod", "gribbly", SoundSource.NEUTRAL));
        assertEquals(SoundType.ENVIRONMENT, SoundClassifier.classify("mod", "gribbly", SoundSource.AMBIENT));
        assertEquals(SoundType.MUSIC, SoundClassifier.classify("mod", "gribbly", SoundSource.RECORDS));
        assertEquals(SoundType.OTHER, SoundClassifier.classify("mod", "gribbly", SoundSource.MASTER));
    }

    private static List<String> vanillaIds() throws IOException {
        List<String> ids = new ArrayList<>();
        try (InputStream in = SoundClassifierTest.class.getResourceAsStream("/vanilla_sounds_1.21.11.txt");
                BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                if (!line.isBlank() && !line.startsWith("#")) {
                    ids.add(line.trim());
                }
            }
        }
        return ids;
    }
}
