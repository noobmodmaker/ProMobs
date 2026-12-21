package com.smartzombies;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.TntBlock;

/** Decides what a zombie wants from the ground and equips it. */
final class LootLogic {
    private LootLogic() {}

    /**
     * Returns how many items of the stack the zombie would take (0 = not interested).
     * With simulate=false the items are actually equipped / stored.
     */
    static int pickup(Zombie z, ItemStack s, boolean simulate) {
        if (s.isEmpty()) return 0;
        Item item = s.getItem();

        // building blocks
        if (isBuildable(s)) {
            if (!SZConfig.BUILD.get()) return 0;
            ItemStack cur = ZombieGear.getBlocks(z);
            if (!cur.isEmpty() && !ItemStack.isSameItemSameTags(cur, s)) return 0;
            int take = Math.min(64 - cur.getCount(), s.getCount());
            if (take <= 0) return 0;
            if (!simulate) {
                ItemStack n = s.copy();
                n.setCount(cur.getCount() + take);
                ZombieGear.setBlocks(z, n);
                z.setPersistenceRequired();
            }
            return take;
        }

        // armor
        if (item instanceof ArmorItem) {
            ArmorItem armor = (ArmorItem) item;
            EquipmentSlot slot = armor.getEquipmentSlot();
            ItemStack cur = z.getItemBySlot(slot);
            if (!cur.isEmpty() && armorValue(cur) >= armorValue(s)) return 0;
            if (!simulate) {
                dropOld(z, cur);
                equip(z, slot, one(s));
            }
            return 1;
        }

        // shield
        if (item instanceof ShieldItem) {
            if (!SZConfig.SHIELDS.get() || !z.getOffhandItem().isEmpty()) return 0;
            if (!simulate) equip(z, EquipmentSlot.OFFHAND, one(s));
            return 1;
        }

        // weapons
        boolean bow = item instanceof BowItem;
        boolean melee = item instanceof SwordItem || item instanceof AxeItem;
        if (!bow && !melee) return 0;
        if (bow && !SZConfig.BOWS.get()) return 0;

        ItemStack main = z.getMainHandItem();
        ItemStack alt = ZombieGear.getAlt(z);
        if (bow && (main.getItem() instanceof BowItem || alt.getItem() instanceof BowItem)) return 0;

        boolean canAlt = SZConfig.WEAPON_SWITCH.get();
        double ns = score(s);
        int slotIdx; // 0 = main hand, 1 = spare slot
        if (main.isEmpty()) {
            slotIdx = 0;
        } else if (alt.isEmpty() && canAlt) {
            slotIdx = 1;
        } else {
            double ms = score(main);
            double as = (canAlt && !alt.isEmpty()) ? score(alt) : Double.MAX_VALUE;
            if (ms <= as) {
                if (ns <= ms) return 0;
                slotIdx = 0;
            } else {
                if (ns <= as) return 0;
                slotIdx = 1;
            }
        }
        if (!simulate) {
            ItemStack n = one(s);
            if (slotIdx == 0) {
                dropOld(z, main);
                equip(z, EquipmentSlot.MAINHAND, n);
            } else {
                dropOld(z, alt);
                ZombieGear.setAlt(z, n);
                z.getPersistentData().putBoolean(ZombieGear.ALT_KEEP, true);
                z.setPersistenceRequired();
            }
        }
        return 1;
    }

    static boolean isBuildable(ItemStack s) {
        if (!(s.getItem() instanceof BlockItem)) return false;
        Block b = ((BlockItem) s.getItem()).getBlock();
        if (b instanceof FallingBlock || b instanceof EntityBlock || b instanceof TntBlock) return false;
        return b.defaultBlockState().isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    private static double score(ItemStack s) {
        if (s.getItem() instanceof BowItem) return 7.0D;
        double d = 0.0D;
        for (AttributeModifier m : s.getAttributeModifiers(EquipmentSlot.MAINHAND).get(Attributes.ATTACK_DAMAGE)) {
            d += m.getAmount();
        }
        return d;
    }

    private static double armorValue(ItemStack s) {
        if (!(s.getItem() instanceof ArmorItem)) return 0.0D;
        ArmorItem a = (ArmorItem) s.getItem();
        double v = a.getDefense() + a.getToughness() * 0.5D;
        if (s.isDamageableItem() && s.getMaxDamage() > 0) {
            v += 0.5D * (1.0D - (double) s.getDamageValue() / s.getMaxDamage());
        }
        return v;
    }

    private static ItemStack one(ItemStack s) {
        ItemStack c = s.copy();
        c.setCount(1);
        return c;
    }

    private static void equip(Zombie z, EquipmentSlot slot, ItemStack s) {
        z.setItemSlot(slot, s);
        z.setDropChance(slot, 2.0F);
        z.setPersistenceRequired();
    }

    private static void dropOld(Zombie z, ItemStack old) {
        if (old.isEmpty()) return;
        ItemEntity ie = z.spawnAtLocation(old.copy());
        if (ie != null) ie.getPersistentData().putBoolean(ZombieGear.IGNORE, true);
    }
}
