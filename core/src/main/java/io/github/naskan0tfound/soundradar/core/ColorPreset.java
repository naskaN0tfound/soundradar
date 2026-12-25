package io.github.naskan0tfound.soundradar.core;

/**
 * Built-in color sets. In each colorblind set the nine color groups stay clearly apart as seen with
 * the matching kind of color blindness (checked by {@code ColorPresetTest}); icons also differ in
 * shape, so color is never the only cue.
 */
public enum ColorPreset {
    //          threat    blast     movement  loot      world     travel    nature    fire      other
    FORTNITE(0xFF4655, 0xFF8A1F, 0xFFFFFF, 0xFFD23F, 0xD9C3A5, 0xB388FF, 0x6FE3C1, 0xFF6A2A, 0xC9D1D9),
    DEUTERANOPIA(0xFF6670, 0xFFD666, 0xFFFFFF, 0xFFFF00, 0xEBB2FF, 0x7066FF, 0x2483B2, 0xE62E00, 0x9E9E9E),
    PROTANOPIA(0xE62E3A, 0xE66B00, 0xFFFFFF, 0xF1FF33, 0x9BCC8F, 0x667AFF, 0x66CCFF, 0xFFD666, 0x9E9E9E),
    TRITANOPIA(0xE62E77, 0xCC7252, 0xFFFFFF, 0xFFCC00, 0x62B28D, 0xB85CE6, 0x33FFBB, 0xFF0000, 0x9E9E9E),
    HIGH_CONTRAST(0xFF0D00, 0xFF8C00, 0xFFFFFF, 0xFFD900, 0xA066FF, 0x40FF00, 0x00CCFF, 0xFF004D, 0x8F8F8F),
    MONOCHROME(0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF),
    /** Colors come from the config file; this row is the starting point. */
    CUSTOM(0xFF4655, 0xFF8A1F, 0xFFFFFF, 0xFFD23F, 0xD9C3A5, 0xB388FF, 0x6FE3C1, 0xFF6A2A, 0xC9D1D9);

    private final int threat;
    private final int blast;
    private final int movement;
    private final int loot;
    private final int world;
    private final int travel;
    private final int nature;
    private final int fire;
    private final int other;

    ColorPreset(int threat, int blast, int movement, int loot, int world, int travel, int nature, int fire,
            int other) {
        this.threat = threat;
        this.blast = blast;
        this.movement = movement;
        this.loot = loot;
        this.world = world;
        this.travel = travel;
        this.nature = nature;
        this.fire = fire;
        this.other = other;
    }

    /** RGB (no alpha) for a category. */
    public int rgb(SoundType type) {
        return switch (type) {
            case HOSTILE, COMBAT -> threat;
            case EXPLOSION, PROJECTILE -> blast;
            case FOOTSTEPS, PLAYER -> movement;
            case CHEST, PICKUP, CONSUME -> loot;
            case BLOCK_BREAK, BLOCK_PLACE, DOOR, MECHANISM -> world;
            case VEHICLE, ELYTRA, MUSIC -> travel;
            case PASSIVE, WATER, ENVIRONMENT -> nature;
            case LAVA_FIRE -> fire;
            case OTHER -> other;
        };
    }
}
