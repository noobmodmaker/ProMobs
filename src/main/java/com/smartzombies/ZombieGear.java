package com.smartzombies;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

/** Stores a zombie's spare weapon and building blocks in its persistent data so they survive saving. */
final class ZombieGear {
    private static final String ALT = "SmartZombieAlt";
    private static final String BLOCKS = "SmartZombieBlocks";
    static final String ALT_KEEP = "SmartZombieAltKeep";
    static final String IGNORE = "SmartZombieIgnore";

    private ZombieGear() {}

    static ItemStack getAlt(Mob m) {
        return read(m, ALT);
    }

    static void setAlt(Mob m, ItemStack s) {
        write(m, ALT, s);
    }

    static ItemStack getBlocks(Mob m) {
        return read(m, BLOCKS);
    }

    static void setBlocks(Mob m, ItemStack s) {
        write(m, BLOCKS, s);
    }

    private static ItemStack read(Mob m, String key) {
        CompoundTag t = m.getPersistentData();
        return t.contains(key, 10) ? ItemStack.of(t.getCompound(key)) : ItemStack.EMPTY;
    }

    private static void write(Mob m, String key, ItemStack s) {
        if (s.isEmpty()) m.getPersistentData().remove(key);
        else m.getPersistentData().put(key, s.save(new CompoundTag()));
    }

    static void swap(Mob m) {
        ItemStack current = m.getMainHandItem().copy();
        ItemStack alt = getAlt(m);
        m.setItemSlot(EquipmentSlot.MAINHAND, alt);
        setAlt(m, current);
        m.playSound(SoundEvents.ARMOR_EQUIP_IRON, 0.6F, 1.0F);
    }
}
