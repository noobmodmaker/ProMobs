package com.smartzombies;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

/** Stores a zombie's spare weapon in its persistent data so it survives saving. */
final class ZombieGear {
    private static final String ALT = "SmartZombieAlt";

    private ZombieGear() {}

    static ItemStack getAlt(Mob m) {
        CompoundTag t = m.getPersistentData();
        return t.contains(ALT, 10) ? ItemStack.of(t.getCompound(ALT)) : ItemStack.EMPTY;
    }

    static void setAlt(Mob m, ItemStack s) {
        if (s.isEmpty()) m.getPersistentData().remove(ALT);
        else m.getPersistentData().put(ALT, s.save(new CompoundTag()));
    }

    static void swap(Mob m) {
        ItemStack current = m.getMainHandItem().copy();
        ItemStack alt = getAlt(m);
        m.setItemSlot(EquipmentSlot.MAINHAND, alt);
        setAlt(m, current);
        m.playSound(SoundEvents.ARMOR_EQUIP_IRON, 0.6F, 1.0F);
    }
}
