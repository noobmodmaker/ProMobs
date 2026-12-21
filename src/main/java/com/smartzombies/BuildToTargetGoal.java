package com.smartzombies;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * When the target can't be reached by walking, a zombie that carries blocks
 * bridges gaps toward it, or jumps and pillars up when the target is higher.
 */
public class BuildToTargetGoal extends Goal {
    private final Zombie z;
    private int scanCd;
    private int placeCd;
    private int stuckTimer;
    private int stuck;
    private int checkTimer;
    private int ticks;
    private boolean done;
    private Vec3 lastPos = Vec3.ZERO;

    public BuildToTargetGoal(Zombie z) {
        this.z = z;
        this.scanCd = z.getRandom().nextInt(20);
        setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP, Flag.LOOK));
    }

    private boolean canReach(LivingEntity t) {
        Path p = z.getNavigation().createPath(t, 0);
        return p != null && p.canReach();
    }

    @Override
    public boolean canUse() {
        LivingEntity t = z.getTarget();
        if (t == null || !t.isAlive() || ZombieGear.getBlocks(z).isEmpty()) return false;
        if (--scanCd > 0) return false;
        scanCd = 20;
        if (!z.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return false;

        double dx = t.getX() - z.getX();
        double dz = t.getZ() - z.getZ();
        double h = Math.sqrt(dx * dx + dz * dz);
        double dy = t.getY() - z.getY();
        if (h > 20.0D || dy < -1.5D || dy > 14.0D) return false;
        return !canReach(t);
    }

    @Override
    public boolean canContinueToUse() {
        LivingEntity t = z.getTarget();
        return !done && ticks < 400 && t != null && t.isAlive() && !ZombieGear.getBlocks(z).isEmpty();
    }

    @Override
    public void start() {
        done = false;
        ticks = 0;
        stuck = 0;
        stuckTimer = 0;
        checkTimer = 0;
        lastPos = z.position();
        z.getNavigation().stop();
    }

    @Override
    public void stop() {
        halt();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    private void halt() {
        z.getNavigation().stop();
        z.getMoveControl().setWantedPosition(z.getX(), z.getY(), z.getZ(), 0.0D);
    }

    @Override
    public void tick() {
        LivingEntity t = z.getTarget();
        if (t == null) return;
        ticks++;
        if (placeCd > 0) placeCd--;
        z.getLookControl().setLookAt(t, 30.0F, 30.0F);

        if (++checkTimer >= 20) {
            checkTimer = 0;
            if (canReach(t)) { // we built enough, normal AI takes over
                done = true;
                return;
            }
        }
        if (++stuckTimer >= 10) {
            stuckTimer = 0;
            if (z.position().distanceToSqr(lastPos) < 0.04D) stuck++;
            else stuck = 0;
            lastPos = z.position();
        }

        double dx = t.getX() - z.getX();
        double dz = t.getZ() - z.getZ();
        double h = Math.sqrt(dx * dx + dz * dz);
        double dy = t.getY() - z.getY();

        // target is higher: jump and place a block under our feet
        boolean pillar = dy > 1.5D && (h < 2.0D || stuck >= 1);
        if (pillar) {
            halt();
            if (z.onGround()) {
                z.getJumpControl().jump();
            } else if (placeCd == 0) {
                place(BlockPos.containing(z.getX(), z.getY() - 1.0D, z.getZ()));
            }
            return;
        }

        if (h < 0.8D) {
            halt();
            return;
        }

        // bridge toward the target along the dominant axis
        double ax = 0.0D;
        double az = 0.0D;
        if (Math.abs(dx) >= Math.abs(dz)) ax = Math.signum(dx);
        else az = Math.signum(dz);

        BlockPos ahead = BlockPos.containing(z.getX() + ax, z.getY() - 0.5D, z.getZ() + az);
        if (z.level().getBlockState(ahead).getCollisionShape(z.level(), ahead).isEmpty()) {
            halt();
            if (z.onGround() && placeCd == 0) place(ahead);
            return;
        }
        z.getMoveControl().setWantedPosition(z.getX() + ax * 0.9D, t.getY(), z.getZ() + az * 0.9D, 1.0D);
    }

    private boolean place(BlockPos pos) {
        Level l = z.level();
        BlockState cur = l.getBlockState(pos);
        if (!(cur.isAir() || cur.getCollisionShape(l, pos).isEmpty())) return false;

        ItemStack stack = ZombieGear.getBlocks(z);
        if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem)) return false;
        Block b = ((BlockItem) stack.getItem()).getBlock();

        if (!l.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(-0.05D),
                e -> e != z && !e.isSpectator()).isEmpty()) return false;

        BlockState st = b.defaultBlockState();
        l.setBlock(pos, st, 3);
        l.playSound(null, pos, st.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1.0F, 0.8F);
        z.swing(InteractionHand.MAIN_HAND);

        ItemStack left = stack.copy();
        left.shrink(1);
        ZombieGear.setBlocks(z, left);
        placeCd = 6;
        return true;
    }
}
