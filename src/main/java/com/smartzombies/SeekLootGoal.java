package com.smartzombies;

import java.util.EnumSet;
import java.util.List;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;

/** Idle zombies walk to nearby dropped weapons, armor, shields and building blocks. */
public class SeekLootGoal extends Goal {
    private final Zombie z;
    private ItemEntity item;
    private int scanCd;
    private int timeout;

    public SeekLootGoal(Zombie z) {
        this.z = z;
        this.scanCd = z.getRandom().nextInt(20);
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (!z.isAlive() || z.getTarget() != null) return false;
        if (--scanCd > 0) return false;
        scanCd = 20 + z.getRandom().nextInt(20);
        if (!z.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return false;

        List<ItemEntity> list = z.level().getEntitiesOfClass(ItemEntity.class,
                z.getBoundingBox().inflate(14.0D, 4.0D, 14.0D), this::wanted);
        ItemEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (ItemEntity ie : list) {
            double d = z.distanceToSqr(ie);
            if (d < bestD) {
                bestD = d;
                best = ie;
            }
        }
        if (best == null || z.getNavigation().createPath(best, 0) == null) return false;
        item = best;
        return true;
    }

    private boolean wanted(ItemEntity ie) {
        return !ie.isRemoved()
                && !ie.getPersistentData().getBoolean(ZombieGear.IGNORE)
                && LootLogic.pickup(z, ie.getItem(), true) > 0;
    }

    @Override
    public boolean canContinueToUse() {
        return item != null && !item.isRemoved() && z.getTarget() == null && timeout < 300
                && LootLogic.pickup(z, item.getItem(), true) > 0;
    }

    @Override
    public void start() {
        timeout = 0;
        z.getNavigation().moveTo(item, 1.1D);
    }

    @Override
    public void stop() {
        item = null;
        z.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (item == null) return;
        timeout++;
        if (z.distanceToSqr(item) < 2.6D) {
            if (!item.hasPickUpDelay()) take();
            return;
        }
        if (timeout % 10 == 0 || z.getNavigation().isDone()) z.getNavigation().moveTo(item, 1.1D);
    }

    private void take() {
        ItemStack st = item.getItem();
        int n = LootLogic.pickup(z, st, false);
        if (n > 0) {
            z.take(item, n);
            ItemStack rest = st.copy();
            rest.shrink(n);
            if (rest.isEmpty()) item.discard();
            else item.setItem(rest);
        }
        item = null;
    }
}
