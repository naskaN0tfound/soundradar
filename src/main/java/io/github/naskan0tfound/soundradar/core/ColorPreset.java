package io.github.naskan0tfound.soundradar.core;

/**
 * Built-in color sets. The colorblind sets avoid the color pairs each condition confuses; icons
 * differ in shape as well, so color is never the only cue.
 */
public enum ColorPreset {
    //          threat    blast     movement  loot      world     travel    nature    fire      other
    FORTNITE(0xFF4655, 0xFF8A1F, 0xFFFFFF, 0xFFD23F, 0xD9C3A5, 0xB388FF, 0x6FE3C1, 0xFF6A2A, 0xC9D1D9),
    DEUTERANOPIA(0xDC267F, 0xFE6100, 0xFFFFFF, 0xFFD94A, 0xC4C4C4, 0x9D8CFF, 0x4EA8FF, 0xFE6100, 0x9E9E9E),
    PROTANOPIA(0xFF9E1B, 0xFFC857, 0xFFFFFF, 0xFFF275, 0xC4C4C4, 0xB49CFF, 0x4EA8FF, 0xFF9E1B, 0x9E9E9E),
    TRITANOPIA(0xFF3344, 0xFF7BAC, 0xFFFFFF, 0x2FE0CF, 0xC4C4C4, 0xFFB3C7, 0x1FA89A, 0xE8384F, 0x9E9E9E),
    HIGH_CONTRAST(0xFF2020, 0xFF9500, 0xFFFFFF, 0xFFFF00, 0xFFFFFF, 0x39FF14, 0x00E5FF, 0xFF6A00, 0xFF40FF),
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
