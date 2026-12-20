package com.smartzombies;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;

/** Raises the shield when enemies are near or aiming; drops it briefly in melee to counter-attack. */
public class ShieldGoal extends Goal {
    private final Zombie z;
    private int raisedTicks;
    private int lowerTicks;

    public ShieldGoal(Zombie z) {
        this.z = z;
    }

    @Override
    public boolean canUse() {
        LivingEntity t = z.getTarget();
        return t != null && t.isAlive() && z.getOffhandItem().is(Items.SHIELD);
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
    public void stop() {
        lower();
        raisedTicks = 0;
        lowerTicks = 0;
    }

    @Override
    public void tick() {
        LivingEntity t = z.getTarget();
        if (t == null) return;
        double d = z.distanceTo(t);
        boolean ranged = t.isUsingItem() && t.getUseItem().getItem() instanceof ProjectileWeaponItem;

        if (lowerTicks > 0 && !ranged) {
            lowerTicks--;
            lower();
            return;
        }
        if (d > 9.0D && !ranged) {
            lower();
            raisedTicks = 0;
            return;
        }
        raise();
        if (d < 3.2D) {
            if (++raisedTicks > 30) {
                raisedTicks = 0;
                lowerTicks = 12; // counter-attack window
                lower();
            }
        } else {
            raisedTicks = 0;
        }
    }

    private void raise() {
        if (!z.isUsingItem()) z.startUsingItem(InteractionHand.OFF_HAND);
    }

    private void lower() {
        if (z.isUsingItem() && z.getUsedItemHand() == InteractionHand.OFF_HAND) z.stopUsingItem();
    }
}
