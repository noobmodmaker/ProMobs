package com.smartzombies;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;

@Mod(SmartZombies.MODID)
public class SmartZombies {
    public static final String MODID = "smartzombies";

    public SmartZombies() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, SZConfig.SPEC);
        MinecraftForge.EVENT_BUS.register(new ZombieEvents());
    }
}
