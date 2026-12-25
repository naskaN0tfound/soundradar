package io.github.naskan0tfound.soundradar.client;

import io.github.naskan0tfound.soundradar.core.RadarConfig;
import io.github.naskan0tfound.soundradar.core.RadarEngine;
import io.github.naskan0tfound.soundradar.core.SoundRules;
import io.github.naskan0tfound.soundradar.core.SoundSource;
import io.github.naskan0tfound.soundradar.core.SoundType;
import io.github.naskan0tfound.soundradar.core.Spatial;
import io.github.naskan0tfound.soundradar.mixin.CameraAccessor;
import io.github.naskan0tfound.soundradar.mixin.EntityTrackingSoundInstanceAccessor;
import java.util.Arrays;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.ElytraOnPlayerSoundInstance;
import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Feeds the radar from the game's sound system.
 *
 * <p>Only what the game itself asks to play is ever seen, so silent entities and anything the
 * server did not send stay hidden. Loudness uses the game's own attenuation from the camera.
 * Long sounds (minecarts, elytra, jukeboxes) are re-read every tick while they play.
 */
public final class SoundCapture {
    private static final int MAX_TRACKED = 48;
    /** Ticks before "not playing" is trusted; a new sound needs a moment to get a channel. */
    private static final int START_GRACE_TICKS = 5;
    private static final double OWN_POSITION_RADIUS = 0.35;
    /**
     * Ordinal of the game's "no attenuation" mode ({@code NONE, LINEAR}). The constants have no
     * name in the mappings; the client game test checks this against a real menu sound.
     */
    public static final int ATTENUATION_NONE = 0;

    private static final SoundInstance[] TRACKED = new SoundInstance[MAX_TRACKED];
    private static final boolean[] TRACKED_OWN = new boolean[MAX_TRACKED];
    private static final int[] TRACKED_AGE = new int[MAX_TRACKED];
    private static final String[] TRACKED_ID = new String[MAX_TRACKED];
    private static int trackedCount;
    private static boolean reportedFailure;

    private static final SoundSource[] SOURCES = new SoundSource[net.minecraft.sounds.SoundSource.values().length];
    private static final RadarEngine.Listener LISTENER = new RadarEngine.Listener();
    private static Object lastWorld;

    static {
        for (net.minecraft.sounds.SoundSource category : net.minecraft.sounds.SoundSource.values()) {
            SOURCES[category.ordinal()] = SoundSource.byName(category.name());
        }
    }

    private SoundCapture() {
    }

    /**
     * The entry point for the sound system mixin. Another mod's odd sound instance (no id, no
     * category) must never be able to take the game down, so a failure is logged once and dropped.
     */
    public static void onSoundPlayedSafely(SoundInstance sound) {
        try {
            onSoundPlayed(sound);
        } catch (RuntimeException failure) {
            logFailure(failure);
        }
    }

    private static void logFailure(RuntimeException failure) {
        if (!reportedFailure) {
            reportedFailure = true;
            SoundRadarClient.LOGGER.error("SoundRadar could not read a sound and skipped it; "
                    + "further errors of this kind are not logged", failure);
        }
    }

    /** Called by the sound system mixin after the game has handled a play request. */
    static void onSoundPlayed(SoundInstance sound) {
        Minecraft client = Minecraft.getInstance();
        if (!client.isSameThread() || client.level == null || client.player == null) {
            return;
        }
        if (!isPositional(sound)) {
            return;
        }
        Sound resolved = resolve(client, sound);
        if (resolved == null) {
            return;
        }
        boolean own = OwnActions.active() || isFromPlayer(client.player, sound);
        boolean continuing = sound instanceof TickableSoundInstance || sound.isLooping()
                || sound.getSource() == net.minecraft.sounds.SoundSource.RECORDS;
        String id = sound.getIdentifier().toString();
        if (continuing) {
            track(sound, own, id);
        }
        report(client, sound, id, resolved, own, continuing ? sound : null);
    }

    static void tick(Minecraft client) {
        double now = RadarClock.now(client);
        if (client.level != lastWorld) {
            lastWorld = client.level;
            clear();
            return;
        }
        if (client.level == null || client.player == null || client.isPaused()) {
            return;
        }
        SoundRadarClient.engine().update(SoundRadarClient.config(), now);
        SoundManager manager = client.getSoundManager();
        for (int i = trackedCount - 1; i >= 0; i--) {
            SoundInstance sound = TRACKED[i];
            TRACKED_AGE[i]++;
            boolean finished = sound instanceof TickableSoundInstance tickable && tickable.isStopped()
                    || TRACKED_AGE[i] > START_GRACE_TICKS && !manager.isActive(sound);
            if (finished) {
                untrack(i);
                continue;
            }
            if (!isPositional(sound)) {
                continue;
            }
            try {
                Sound resolved = resolve(client, sound);
                if (resolved != null) {
                    report(client, sound, TRACKED_ID[i], resolved,
                            TRACKED_OWN[i] || isFromPlayer(client.player, sound), sound);
                }
            } catch (RuntimeException failure) {
                logFailure(failure);
                untrack(i);
            }
        }
    }

    public static int trackedCount() {
        return trackedCount;
    }

    private static void clear() {
        Arrays.fill(TRACKED, null);
        Arrays.fill(TRACKED_ID, null);
        trackedCount = 0;
        SoundRadarClient.engine().clear();
    }

    /** Menu clicks, music and other sounds with no place in the world have no direction. */
    private static boolean isPositional(SoundInstance sound) {
        return sound.canPlaySound() && !sound.isRelative()
                && sound.getAttenuation().ordinal() != ATTENUATION_NONE;
    }

    /** The concrete sound file entry, or null if nothing would be heard. */
    private static Sound resolve(Minecraft client, SoundInstance sound) {
        Sound resolved = sound.getSound();
        if (resolved == null) {
            // The game skips this step when audio is unavailable; the radar should still work.
            if (sound.resolve(client.getSoundManager()) == null) {
                return null;
            }
            resolved = sound.getSound();
        }
        if (resolved == null || resolved == SoundManager.EMPTY_SOUND
                || resolved == SoundManager.INTENTIONALLY_EMPTY_SOUND) {
            return null;
        }
        return resolved;
    }

    private static boolean isFromPlayer(LocalPlayer player, SoundInstance sound) {
        if (sound instanceof ElytraOnPlayerSoundInstance) {
            return true;
        }
        Entity vehicle = player.getVehicle();
        if (sound instanceof EntityBoundSoundInstance) {
            Entity source = ((EntityTrackingSoundInstanceAccessor) sound).soundradar$getEntity();
            return source == player || vehicle != null && source == vehicle;
        }
        // A horse's hooves, a boat's paddles and a minecart's wheels sound from the mount's own spot.
        if (vehicle != null && isAt(sound, vehicle.getX(), vehicle.getY(), vehicle.getZ())) {
            return true;
        }
        if (sound.getSource() != net.minecraft.sounds.SoundSource.PLAYERS) {
            return false;
        }
        return isAt(sound, player.getX(), player.getY(), player.getZ());
    }

    private static boolean isAt(SoundInstance sound, double x, double y, double z) {
        double dx = sound.getX() - x;
        double dy = sound.getY() - y;
        double dz = sound.getZ() - z;
        return dx * dx + dy * dy + dz * dz < OWN_POSITION_RADIUS * OWN_POSITION_RADIUS;
    }

    private static void report(Minecraft client, SoundInstance sound, String id, Sound resolved,
            boolean own, Object source) {
        RadarConfig config = SoundRadarClient.config();
        if (!config.enabled) {
            return;
        }
        net.minecraft.sounds.SoundSource category = sound.getSource();
        SoundRules.Result result = SoundRadarClient.rules()
                .classify(id, SOURCES[category.ordinal()]);
        SoundType type = result.type();
        if (type == null) {
            return;
        }
        aim(client, LISTENER);
        double x = sound.getX();
        double y = sound.getY();
        double z = sound.getZ();
        double dx = x - LISTENER.x;
        double dy = y - LISTENER.y;
        double dz = z - LISTENER.z;
        float gain = Spatial.gain(Math.sqrt(dx * dx + dy * dy + dz * dz), sound.getVolume(),
                resolved.getAttenuationDistance());
        gain *= config.volumeMode.factor(slider(client, net.minecraft.sounds.SoundSource.MASTER),
                category == net.minecraft.sounds.SoundSource.MASTER ? 1f : slider(client, category));
        // A pickup is news even though it happens next to the player.
        boolean self = own && type != SoundType.PICKUP;
        SoundRadarClient.engine().submit(config, LISTENER, type, result.threat(), x, y, z, gain, self, source,
                RadarClock.now(client));
    }

    private static float slider(Minecraft client, net.minecraft.sounds.SoundSource category) {
        return client.options.getSoundSourceOptionInstance(category).get().floatValue();
    }

    /** Points a listener where the player's ears are: the camera. */
    public static void aim(Minecraft client, RadarEngine.Listener listener) {
        Camera camera = client.gameRenderer.getMainCamera();
        Vec3 pos = ((CameraAccessor) camera).soundradar$getPos();
        listener.set(pos.x, pos.y, pos.z, camera.yRot());
    }

    private static void track(SoundInstance sound, boolean own, String id) {
        int slot = -1;
        for (int i = 0; i < trackedCount; i++) {
            if (TRACKED[i] == sound) {
                slot = i;
                break;
            }
        }
        if (slot < 0) {
            if (trackedCount < MAX_TRACKED) {
                slot = trackedCount++;
            } else {
                slot = 0;
                for (int i = 1; i < MAX_TRACKED; i++) {
                    if (TRACKED_AGE[i] > TRACKED_AGE[slot]) {
                        slot = i;
                    }
                }
            }
        }
        TRACKED[slot] = sound;
        TRACKED_OWN[slot] = own;
        TRACKED_AGE[slot] = 0;
        TRACKED_ID[slot] = id;
    }

    private static void untrack(int index) {
        int last = --trackedCount;
        TRACKED[index] = TRACKED[last];
        TRACKED_OWN[index] = TRACKED_OWN[last];
        TRACKED_AGE[index] = TRACKED_AGE[last];
        TRACKED_ID[index] = TRACKED_ID[last];
        TRACKED[last] = null;
        TRACKED_ID[last] = null;
    }
}
