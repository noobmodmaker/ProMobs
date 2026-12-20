package com.smartzombies;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Zombies holding a bow stop, aim and shoot arrows from mid range. */
public class BowAttackGoal extends Goal {
    private static final double MIN_DIST = 5.0D;
    private static final double MAX_DIST = 24.0D;

    private final Zombie z;
    private int cooldown;

    public BowAttackGoal(Zombie z) {
        this.z = z;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity t = z.getTarget();
        if (t == null || !t.isAlive() || !(z.getMainHandItem().getItem() instanceof BowItem)) return false;
        double d = z.distanceTo(t);
        return d >= MIN_DIST && d <= MAX_DIST && z.hasLineOfSight(t);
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
        if (z.isUsingItem() && z.getUsedItemHand() == InteractionHand.MAIN_HAND) z.stopUsingItem();
    }

    @Override
    public void tick() {
        LivingEntity t = z.getTarget();
        if (t == null) return;
        z.getNavigation().stop();
        z.getLookControl().setLookAt(t, 30.0F, 30.0F);

        if (z.isUsingItem() && z.getUsedItemHand() != InteractionHand.MAIN_HAND) z.stopUsingItem();
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        if (!z.isUsingItem()) {
            z.startUsingItem(InteractionHand.MAIN_HAND);
            return;
        }
        if (z.getTicksUsingItem() >= 20) shoot(t);
    }

    private void shoot(LivingEntity t) {
        AbstractArrow arrow = ProjectileUtil.getMobArrow(z, new ItemStack(Items.ARROW), BowItem.getPowerForTime(20));
        double dx = t.getX() - z.getX();
        double dy = t.getY(0.3333333333333333D) - arrow.getY();
        double dz = t.getZ() - z.getZ();
        double h = Math.sqrt(dx * dx + dz * dz);
        float inaccuracy = 14 - z.level().getDifficulty().getId() * 4;
        arrow.shoot(dx, dy + h * 0.2D, dz, 1.6F, inaccuracy);
        z.playSound(SoundEvents.SKELETON_SHOOT, 1.0F, 1.0F / (z.getRandom().nextFloat() * 0.4F + 0.8F));
        z.level().addFreshEntity(arrow);
        z.stopUsingItem();
        cooldown = 30 + z.getRandom().nextInt(20);
    }
}
