package io.github.naskan0tfound.soundradar.core;

import java.util.Set;

/**
 * Decides which {@link SoundType} a sound id belongs to.
 *
 * <p>Vanilla ids are structured ({@code block.chest.open}, {@code entity.zombie.step}), so they
 * are matched on their segments. Anything else (server or resource-pack sounds) is matched on
 * whole words, then on the game's sound category.
 */
public final class SoundClassifier {
    private static final String VANILLA = "minecraft";

    private static final Set<String> HOSTILE_MOBS = Set.of(
            "blaze", "bogged", "breeze", "camel_husk", "creaking", "creeper", "drowned",
            "elder_guardian", "ender_dragon", "enderman", "endermite", "evoker", "evoker_fangs",
            "ghast", "guardian", "hoglin", "hostile", "husk", "illusioner", "magma_cube", "parched",
            "phantom", "piglin", "piglin_brute", "pillager", "ravager", "shulker", "silverfish",
            "skeleton", "slime", "spider", "stray", "vex", "vindicator", "warden", "witch",
            "wither", "wither_skeleton", "zoglin", "zombie", "zombie_villager",
            "zombified_piglin");

    private static final Set<String> VEHICLE_ENTITIES = Set.of("minecart", "boat");

    private SoundClassifier() {
    }

    /**
     * @return the category, or {@code null} for sounds that must never be drawn (music, menu
     *         clicks, the intentionally empty sound).
     */
    public static SoundType classify(String namespace, String path, SoundSource source) {
        if (source == SoundSource.MUSIC || source == SoundSource.UI) {
            return null;
        }
        if (path.isEmpty() || path.equals("intentionally_empty")) {
            return null;
        }
        if (VANILLA.equals(namespace)) {
            SoundType vanilla = classifyVanilla(path, source);
            if (vanilla != null) {
                return vanilla;
            }
            String head = head(path);
            if (head.equals("ui") || head.equals("music")) {
                return null;
            }
        }
        return classifyByWords(path, source);
    }

    /** True for footsteps made by a hostile mob, which are tinted as a threat. */
    public static boolean isThreat(SoundType type, SoundSource source) {
        return type == SoundType.FOOTSTEPS && source == SoundSource.HOSTILE;
    }

    private static String head(String path) {
        int dot = path.indexOf('.');
        return dot < 0 ? path : path.substring(0, dot);
    }

    /** Returns {@code null} when the id does not look like a vanilla one. */
    private static SoundType classifyVanilla(String path, SoundSource source) {
        String[] seg = path.split("\\.");
        if (seg.length < 2) {
            return null;
        }
        String head = seg[0];
        String subject = seg[1];
        String verb = seg[seg.length - 1];
        return switch (head) {
            case "block" -> block(subject, verb, source);
            case "entity" -> entity(subject, verb, path, source);
            case "item" -> item(subject, verb);
            case "ambient" -> subject.equals("underwater") ? SoundType.WATER : SoundType.ENVIRONMENT;
            case "weather" -> SoundType.ENVIRONMENT;
            case "music_disc" -> SoundType.MUSIC;
            case "particle" -> SoundType.ENVIRONMENT;
            case "enchant" -> SoundType.COMBAT;
            case "event" -> subject.equals("raid") ? SoundType.HOSTILE : SoundType.ENVIRONMENT;
            default -> null;
        };
    }

    private static SoundType block(String subject, String verb, SoundSource source) {
        if (subject.equals("note_block")) {
            return SoundType.MUSIC;
        }
        if (subject.equals("sculk_shrieker") && verb.equals("shriek")) {
            return SoundType.HOSTILE;
        }
        if (verb.startsWith("step") || verb.equals("fall")) {
            return SoundType.FOOTSTEPS;
        }
        switch (verb) {
            case "break", "hit" -> {
                return SoundType.BLOCK_BREAK;
            }
            case "place" -> {
                return SoundType.BLOCK_PLACE;
            }
            default -> {
            }
        }
        if (subject.equals("water") || subject.equals("bubble_column") || verb.startsWith("drip_water")) {
            return SoundType.WATER;
        }
        if (subject.equals("lava") || subject.equals("fire") || subject.equals("campfire")
                || verb.startsWith("drip_lava") || verb.equals("extinguish") || verb.equals("fire_crackle")) {
            return SoundType.LAVA_FIRE;
        }
        if (subject.endsWith("door") || subject.endsWith("trapdoor") || subject.endsWith("fence_gate")) {
            return SoundType.DOOR;
        }
        if (subject.equals("barrel") || subject.equals("shulker_box") || subject.equals("vault")
                || subject.equals("decorated_pot") || subject.equals("ender_chest")
                || subject.startsWith("chest") || subject.startsWith("copper_chest")) {
            return SoundType.CHEST;
        }
        if (verb.equals("ambient") || verb.equals("loop") || verb.equals("idle") || verb.equals("idle_air")
                || subject.equals("portal") || subject.equals("end_portal") || subject.equals("end_gateway")
                || subject.equals("beehive") || subject.equals("conduit") || source == SoundSource.AMBIENT) {
            return SoundType.ENVIRONMENT;
        }
        return SoundType.MECHANISM;
    }

    private static SoundType entity(String subject, String verb, String path, SoundSource source) {
        // Sounds that mean the same thing whichever entity makes them.
        if (verb.startsWith("explode") || path.contains("wind_burst")) {
            return SoundType.EXPLOSION;
        }
        if (subject.equals("tnt")) {
            return SoundType.EXPLOSION;
        }
        if (subject.equals("creeper") && verb.equals("primed")) {
            return SoundType.EXPLOSION;
        }
        if (subject.equals("firework_rocket")) {
            return verb.startsWith("launch") || verb.startsWith("shoot")
                    ? SoundType.PROJECTILE
                    : SoundType.EXPLOSION;
        }
        if (subject.equals("lightning_bolt")) {
            return SoundType.ENVIRONMENT;
        }
        if (verb.equals("sonic_boom") || verb.equals("sonic_charge")) {
            return SoundType.HOSTILE;
        }
        if (VEHICLE_ENTITIES.contains(subject)) {
            return SoundType.VEHICLE;
        }
        if (subject.equals("item") && verb.equals("pickup") || subject.equals("experience_orb")) {
            return SoundType.PICKUP;
        }
        if (verb.equals("eat") || verb.equals("drink") || verb.equals("burp") || verb.equals("drink_milk")
                || verb.equals("drink_potion")) {
            return SoundType.CONSUME;
        }
        if (verb.startsWith("shoot") || verb.equals("throw") || subject.equals("arrow")
                || subject.equals("snowball") || subject.equals("egg") || subject.equals("ender_pearl")
                || subject.equals("ender_eye") || subject.equals("splash_potion")
                || subject.equals("lingering_potion") || subject.equals("experience_bottle")
                || subject.equals("fishing_bobber") || subject.equals("wind_charge")
                || subject.equals("shulker_bullet") || subject.equals("dragon_fireball")) {
            return SoundType.PROJECTILE;
        }

        if (subject.equals("generic")) {
            if (verb.equals("splash") || verb.equals("swim")) {
                return SoundType.WATER;
            }
            if (verb.equals("burn") || verb.equals("extinguish_fire")) {
                return SoundType.LAVA_FIRE;
            }
            if (verb.endsWith("fall")) {
                return SoundType.FOOTSTEPS;
            }
            return fromSource(source, SoundType.OTHER);
        }

        if (subject.equals("player")) {
            if (path.startsWith("entity.player.attack") || verb.startsWith("hurt") || verb.equals("death")) {
                return SoundType.COMBAT;
            }
            if (verb.equals("swim") || verb.startsWith("splash")) {
                return SoundType.WATER;
            }
            if (verb.endsWith("fall")) {
                return SoundType.FOOTSTEPS;
            }
            if (verb.equals("levelup")) {
                return SoundType.PICKUP;
            }
            return SoundType.PLAYER;
        }

        if (subject.equals("armor_stand") || subject.equals("item_frame") || subject.equals("glow_item_frame")
                || subject.equals("painting") || subject.equals("item")) {
            return verb.equals("place") ? SoundType.BLOCK_PLACE : SoundType.BLOCK_BREAK;
        }

        // Everything else is a mob. The game's own category is the most reliable hint.
        if (source == SoundSource.HOSTILE) {
            return SoundType.HOSTILE;
        }
        if (source == SoundSource.NEUTRAL) {
            return SoundType.PASSIVE;
        }
        return HOSTILE_MOBS.contains(subject) ? SoundType.HOSTILE : SoundType.PASSIVE;
    }

    private static SoundType item(String subject, String verb) {
        if (subject.equals("elytra") || verb.equals("equip_elytra")) {
            return SoundType.ELYTRA;
        }
        if (subject.equals("bucket")) {
            if (verb.contains("lava")) {
                return SoundType.LAVA_FIRE;
            }
            if (verb.contains("powder_snow")) {
                return verb.startsWith("fill") ? SoundType.BLOCK_BREAK : SoundType.BLOCK_PLACE;
            }
            return SoundType.WATER;
        }
        if (subject.equals("bottle")) {
            return verb.startsWith("fill_dragonbreath") ? SoundType.PLAYER : SoundType.WATER;
        }
        if (subject.equals("honey_bottle") || subject.equals("ominous_bottle") || verb.equals("eat")
                || verb.equals("drink")) {
            return SoundType.CONSUME;
        }
        if (subject.equals("firecharge") || subject.equals("flintandsteel")) {
            return SoundType.LAVA_FIRE;
        }
        if (subject.equals("crossbow") || subject.equals("trident")) {
            return SoundType.PROJECTILE;
        }
        if (subject.equals("shield") || subject.equals("mace") || subject.startsWith("spear")
                || subject.equals("armor") || subject.equals("totem") || subject.equals("wolf_armor")
                || subject.equals("horse_armor")) {
            return SoundType.COMBAT;
        }
        if (subject.equals("goat_horn")) {
            return SoundType.MUSIC;
        }
        if (subject.equals("bundle")) {
            return SoundType.PICKUP;
        }
        if (subject.equals("brush")) {
            return SoundType.BLOCK_BREAK;
        }
        if (subject.equals("crop") || subject.equals("nether_wart") || subject.equals("hoe")
                || subject.equals("shovel") || subject.equals("axe") || subject.equals("bone_meal")) {
            return SoundType.BLOCK_PLACE;
        }
        if (subject.equals("lodestone_compass")) {
            return SoundType.MECHANISM;
        }
        return SoundType.PLAYER;
    }

    /** Matches whole words, so that "eat" does not match "weather". */
    private static SoundType classifyByWords(String path, SoundSource source) {
        String[] words = path.split("[._/\\-]+");
        SoundType match = null;
        int bestRank = Integer.MAX_VALUE;
        for (String word : words) {
            int rank = rankOf(word);
            if (rank < bestRank) {
                bestRank = rank;
                match = typeOfRank(rank);
            }
        }
        if (match != null) {
            return match;
        }
        return source == SoundSource.RECORDS ? SoundType.MUSIC : fromSource(source, SoundType.OTHER);
    }

    /** Lower rank wins when a custom id contains several known words. */
    private static int rankOf(String word) {
        return switch (stripDigits(word)) {
            case "explosion", "explode", "explodes", "boom", "blast", "bomb", "grenade", "nuke" -> 0;
            case "shoot", "shot", "arrow", "bullet", "gun", "gunshot", "rifle", "pistol", "shotgun",
                    "fire_weapon", "launch", "throw", "projectile", "reload" -> 1;
            case "step", "steps", "footstep", "footsteps", "walk", "walking", "run", "running" -> 2;
            case "chest", "crate", "lootbox", "loot", "barrel" -> 3;
            case "door", "trapdoor", "gate" -> 4;
            case "elytra", "glider", "glide", "wings" -> 5;
            case "minecart", "cart", "car", "engine", "boat", "vehicle", "train", "plane" -> 6;
            case "pickup", "collect", "coin", "coins" -> 7;
            case "eat", "eating", "drink", "drinking", "burp", "chew" -> 8;
            case "break", "mine", "mining", "shatter" -> 9;
            case "place", "build" -> 10;
            case "attack", "hit", "hurt", "damage", "sword", "swing", "punch", "death" -> 11;
            case "water", "splash", "swim" -> 12;
            case "lava", "burn", "flame", "flames" -> 13;
            case "music", "song", "disc", "horn" -> 14;
            default -> Integer.MAX_VALUE;
        };
    }

    private static SoundType typeOfRank(int rank) {
        return switch (rank) {
            case 0 -> SoundType.EXPLOSION;
            case 1 -> SoundType.PROJECTILE;
            case 2 -> SoundType.FOOTSTEPS;
            case 3 -> SoundType.CHEST;
            case 4 -> SoundType.DOOR;
            case 5 -> SoundType.ELYTRA;
            case 6 -> SoundType.VEHICLE;
            case 7 -> SoundType.PICKUP;
            case 8 -> SoundType.CONSUME;
            case 9 -> SoundType.BLOCK_BREAK;
            case 10 -> SoundType.BLOCK_PLACE;
            case 11 -> SoundType.COMBAT;
            case 12 -> SoundType.WATER;
            case 13 -> SoundType.LAVA_FIRE;
            case 14 -> SoundType.MUSIC;
            default -> null;
        };
    }

    private static String stripDigits(String word) {
        int end = word.length();
        while (end > 0 && Character.isDigit(word.charAt(end - 1))) {
            end--;
        }
        return end == word.length() ? word : word.substring(0, end);
    }

    private static SoundType fromSource(SoundSource source, SoundType fallback) {
        return switch (source) {
            case HOSTILE -> SoundType.HOSTILE;
            case NEUTRAL -> SoundType.PASSIVE;
            case PLAYERS, VOICE -> SoundType.PLAYER;
            case BLOCKS -> SoundType.MECHANISM;
            case WEATHER, AMBIENT -> SoundType.ENVIRONMENT;
            case RECORDS -> SoundType.MUSIC;
            default -> fallback;
        };
    }
}
