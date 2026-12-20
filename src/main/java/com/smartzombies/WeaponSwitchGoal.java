package com.smartzombies;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;

/** Swaps between main hand and spare weapon: bow at range, sword up close, axe vs shields. */
public class WeaponSwitchGoal extends Goal {
    private final Zombie z;
    private int cooldown;

    public WeaponSwitchGoal(Zombie z) {
        this.z = z;
    }

    @Override
    public boolean canUse() {
        return z.getTarget() != null && !ZombieGear.getAlt(z).isEmpty();
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        LivingEntity t = z.getTarget();
        if (t == null) return;
        if (z.isUsingItem() && z.getUsedItemHand() == InteractionHand.MAIN_HAND) return; // mid draw

        double d = z.distanceTo(t);
        boolean blocking = t.isBlocking();
        ItemStack alt = ZombieGear.getAlt(z);
        if (score(alt, d, blocking) > score(z.getMainHandItem(), d, blocking)) {
            ZombieGear.swap(z);
            cooldown = 40;
        }
    }

    private static int score(ItemStack s, double dist, boolean targetBlocking) {
        if (s.getItem() instanceof BowItem) return dist > 8.0D ? 10 : 0;
        if (s.getItem() instanceof AxeItem) return targetBlocking ? 9 : 5;
        if (s.getItem() instanceof SwordItem) return 6;
        return 1;
    }
}
