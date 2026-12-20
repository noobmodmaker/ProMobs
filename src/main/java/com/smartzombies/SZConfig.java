package com.smartzombies;

import net.minecraftforge.common.ForgeConfigSpec;

public class SZConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue SHIELDS, BOWS, WEAPON_SWITCH, NIGHT_BUFF, SEEK_SHADE, BREAK_DOORS;
    public static final ForgeConfigSpec.DoubleValue SHIELD_CHANCE, BOW_CHANCE, SPEED_BONUS, NIGHT_SPEED_BONUS, NIGHT_RANGE_BONUS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("features");
        SHIELDS = b.comment("Zombies can carry and use shields").define("shields", true);
        BOWS = b.comment("Some zombies spawn with bows and shoot from range").define("bows", true);
        WEAPON_SWITCH = b.comment("Zombies swap between bow/sword/axe depending on the situation").define("weaponSwitching", true);
        NIGHT_BUFF = b.comment("Night: faster, longer detection range, hordes call each other").define("nightBuff", true);
        SEEK_SHADE = b.comment("Unhelmeted zombies avoid sunlight during the day").define("seekShade", true);
        BREAK_DOORS = b.comment("All zombies can break wooden doors").define("breakDoors", true);
        b.pop();
        b.push("chances");
        SHIELD_CHANCE = b.defineInRange("shieldChance", 0.35, 0.0, 1.0);
        BOW_CHANCE = b.defineInRange("bowChance", 0.20, 0.0, 1.0);
        b.pop();
        b.push("buffs");
        SPEED_BONUS = b.comment("Permanent speed bonus (0.25 = +25%)").defineInRange("speedBonus", 0.25, 0.0, 2.0);
        NIGHT_SPEED_BONUS = b.comment("Extra speed bonus at night").defineInRange("nightSpeedBonus", 0.15, 0.0, 2.0);
        NIGHT_RANGE_BONUS = b.comment("Extra detection range in blocks at night").defineInRange("nightRangeBonus", 24.0, 0.0, 64.0);
        b.pop();
        SPEC = b.build();
    }
}
