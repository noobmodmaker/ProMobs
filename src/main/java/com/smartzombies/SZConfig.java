package com.smartzombies;

import net.minecraftforge.common.ForgeConfigSpec;

public class SZConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue SHIELDS, BOWS, WEAPON_SWITCH, NIGHT_BUFF, SEEK_SHADE, BREAK_DOORS,
            PICKUP_LOOT, BUILD, GRIND, GRIND_NIGHT_ONLY, GRIND_PERSIST, START_GEAR, SUN_IMMUNITY;
    public static final ForgeConfigSpec.DoubleValue SHIELD_CHANCE, BOW_CHANCE, BUILDER_CHANCE,
            SPEED_BONUS, NIGHT_SPEED_BONUS, NIGHT_RANGE_BONUS, GRIND_PLAYER_DISTANCE;
    public static final ForgeConfigSpec.IntValue GRIND_RADIUS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("features");
        SHIELDS = b.comment("Zombies can use shields").define("shields", true);
        BOWS = b.comment("Zombies holding bows shoot from range").define("bows", true);
        WEAPON_SWITCH = b.comment("Zombies swap between bow/sword/axe depending on the situation").define("weaponSwitching", true);
        NIGHT_BUFF = b.comment("Night: faster, longer detection range, hordes call each other").define("nightBuff", true);
        SEEK_SHADE = b.comment("Unhelmeted zombies avoid sunlight during the day").define("seekShade", true);
        BREAK_DOORS = b.comment("All zombies can break wooden doors").define("breakDoors", true);
        PICKUP_LOOT = b.comment("Zombies walk to dropped weapons/armor/shields/blocks and use them (needs mobGriefing)").define("pickupLoot", true);
        BUILD = b.comment("Zombies with blocks bridge gaps and pillar up to reach you (needs mobGriefing)").define("buildToReach", true);
        START_GEAR = b.comment("If true zombies spawn with random gear (sword/bow/shield/blocks). If false they start empty-handed and must earn gear").define("startWithGear", false);
        b.pop();

        b.push("grind");
        GRIND = b.comment("Zombies chop trees, craft tools, mine and work up to better gear when no player is near (needs mobGriefing)").define("enabled", true);
        GRIND_NIGHT_ONLY = b.comment("Only grind at night (Overworld)").define("onlyAtNight", true);
        GRIND_PLAYER_DISTANCE = b.comment("Zombies only grind when no player is within this many blocks").defineInRange("playerDistance", 40.0, 4.0, 128.0);
        GRIND_RADIUS = b.comment("How far (blocks) a zombie searches for trees/stone/ore. Bigger = more lag").defineInRange("searchRadius", 16, 8, 32);
        GRIND_PERSIST = b.comment("Grinding zombies never despawn").define("persistent", true);
        SUN_IMMUNITY = b.comment("Zombies that have started grinding don't burn in daylight (so progress isn't lost)").define("sunImmunity", true);
        b.pop();

        b.push("chances");
        SHIELD_CHANCE = b.defineInRange("shieldChance", 0.35, 0.0, 1.0);
        BOW_CHANCE = b.defineInRange("bowChance", 0.20, 0.0, 1.0);
        BUILDER_CHANCE = b.comment("Chance a zombie spawns carrying building blocks").defineInRange("builderChance", 0.30, 0.0, 1.0);
        b.pop();
        b.push("buffs");
        SPEED_BONUS = b.comment("Permanent speed bonus (0.25 = +25%)").defineInRange("speedBonus", 0.25, 0.0, 2.0);
        NIGHT_SPEED_BONUS = b.comment("Extra speed bonus at night").defineInRange("nightSpeedBonus", 0.15, 0.0, 2.0);
        NIGHT_RANGE_BONUS = b.comment("Extra detection range in blocks at night").defineInRange("nightRangeBonus", 24.0, 0.0, 64.0);
        b.pop();
        SPEC = b.build();
    }
}
