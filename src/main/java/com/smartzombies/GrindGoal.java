package com.smartzombies;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Survival loop: when no player is near (and it's night) the zombie finds a tree / stone / ore,
 * walks to it, mines it, and crafts better gear (see ZombieKit.STEPS).
 */
public class GrindGoal extends Goal {
    private static long budgetTime = -1;
    private static int budgetUsed = 0;

    private final Zombie z;
    private ZombieKit.Res res;
    private BlockPos target;
    private BlockPos stand;
    private final List<Long> blacklist = new ArrayList<>();
    private int scanCd;
    private int checkCd;
    private int mineTicks;
    private int mineNeeded;
    private int timeout;
    private int craftCd;

    public GrindGoal(Zombie z) {
        this.z = z;
        this.checkCd = z.getRandom().nextInt(40);
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    static boolean active(Zombie z) {
        if (!SZConfig.GRIND.get()) return false;
        Level l = z.level();
        if (SZConfig.GRIND_NIGHT_ONLY.get() && !ZombieEvents.isNight(l)) return false;
        return l.getNearestPlayer(z, SZConfig.GRIND_PLAYER_DISTANCE.get()) == null;
    }

    @Override
    public boolean canUse() {
        if (!z.isAlive() || z.getTarget() != null) return false;
        if (--checkCd > 0) return false;
        checkCd = 40;
        if (ZombieKit.currentStep(z) == null) return false;
        if (!z.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return false;
        return active(z);
    }

    @Override
    public boolean canContinueToUse() {
        return z.isAlive() && z.getTarget() == null && ZombieKit.currentStep(z) != null && active(z);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        if (SZConfig.GRIND_PERSIST.get()) z.setPersistenceRequired();
        res = null;
        target = null;
        scanCd = 0;
        craftCd = 0;
    }

    @Override
    public void stop() {
        clearProgress();
        target = null;
        res = null;
        ZombieKit.restoreMain(z);
        z.getNavigation().stop();
    }

    @Override
    public void tick() {
        Level l = z.level();

        if (--craftCd <= 0) {
            craftCd = 20;
            ZombieKit.tryCraft(z);
        }
        ZombieKit.Res want = ZombieKit.neededResource(z);
        if (want == null) return;
        if (want != res) {
            clearProgress();
            res = want;
            target = null;
        }
        if (target != null && !matches(l, target, res)) {
            clearProgress();
            target = null;
        }

        if (target == null) {
            if (scanCd > 0) {
                scanCd--;
                explore();
                return;
            }
            if (!takeBudget()) return;
            scanCd = 60;
            target = find(res);
            if (target == null) {
                explore();
                return;
            }
            stand = findStand(target);
            if (stand == null) {
                blacklist(target);
                target = null;
                return;
            }
            mineTicks = 0;
            timeout = 0;
            mineNeeded = ZombieKit.mineTicks(z, res);
        }

        if (++timeout > 700) {
            blacklist(target);
            clearProgress();
            target = null;
            return;
        }
        z.getLookControl().setLookAt(target.getX() + 0.5D, target.getY() + 0.5D, target.getZ() + 0.5D);

        if (inReach(target)) {
            z.getNavigation().stop();
            if (mineTicks == 0) ZombieKit.equipTool(z, res);
            mineTicks++;
            if (mineTicks % 6 == 0) z.swing(InteractionHand.MAIN_HAND);
            if (mineTicks % 5 == 0) {
                int stage = Math.min(9, mineTicks * 10 / mineNeeded);
                l.destroyBlockProgress(z.getId(), target, stage);
            }
            if (mineTicks >= mineNeeded) finish();
        } else {
            if (mineTicks > 0) {
                l.destroyBlockProgress(z.getId(), target, -1);
                mineTicks = 0;
            }
            if (z.getNavigation().isDone() || timeout % 20 == 0) {
                if (timeout % 100 == 0) stand = findStand(target);
                if (stand == null) {
                    blacklist(target);
                    target = null;
                    return;
                }
                z.getNavigation().moveTo(stand.getX() + 0.5D, stand.getY(), stand.getZ() + 0.5D, 1.0D);
            }
        }
    }

    // ---- helpers ----
    private boolean takeBudget() {
        long t = z.level().getGameTime();
        if (t != budgetTime) {
            budgetTime = t;
            budgetUsed = 0;
        }
        if (budgetUsed >= 2) return false;
        budgetUsed++;
        return true;
    }

    private void explore() {
        if (!z.getNavigation().isDone()) return;
        Vec3 p = LandRandomPos.getPos(z, 16, 5);
        if (p != null) z.getNavigation().moveTo(p.x, p.y, p.z, 1.0D);
    }

    private void clearProgress() {
        if (target != null && mineTicks > 0) z.level().destroyBlockProgress(z.getId(), target, -1);
        mineTicks = 0;
    }

    private void blacklist(BlockPos p) {
        blacklist.add(p.asLong());
        if (blacklist.size() > 64) blacklist.remove(0);
    }

    private boolean inReach(BlockPos pos) {
        Vec3 eye = z.getEyePosition();
        Vec3 c = Vec3.atCenterOf(pos);
        if (eye.distanceToSqr(c) > 16.0D) return false;
        BlockHitResult r = z.level().clip(new ClipContext(eye, c, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, z));
        return r.getType() == HitResult.Type.MISS || r.getBlockPos().equals(pos);
    }

    private static BlockState st(Level l, BlockPos p) {
        return l.hasChunkAt(p) ? l.getBlockState(p) : Blocks.AIR.defaultBlockState();
    }

    private static boolean solid(Level l, BlockPos p) {
        return !st(l, p).getCollisionShape(l, p).isEmpty();
    }

    private static boolean passable(Level l, BlockPos p) {
        BlockState s = st(l, p);
        return s.getCollisionShape(l, p).isEmpty() && s.getFluidState().isEmpty();
    }

    private static boolean standable(Level l, BlockPos s) {
        return passable(l, s) && passable(l, s.above()) && solid(l, s.below());
    }

    private BlockPos findStand(BlockPos t) {
        Level l = z.level();
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        List<BlockPos> cands = new ArrayList<>();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            cands.add(t.relative(d));
            cands.add(t.relative(d).below());
        }
        cands.add(t.above());
        for (BlockPos s : cands) {
            if (!standable(l, s)) continue;
            double dd = z.distanceToSqr(s.getX() + 0.5D, s.getY(), s.getZ() + 0.5D);
            if (dd < bestD) {
                bestD = dd;
                best = s;
            }
        }
        return best;
    }

    static boolean matches(Level l, BlockPos p, ZombieKit.Res r) {
        BlockState s = l.getBlockState(p);
        return switch (r) {
            case LOG -> s.is(BlockTags.LOGS);
            case STONE -> s.is(BlockTags.BASE_STONE_OVERWORLD);
            case IRON -> s.is(BlockTags.IRON_ORES);
            case DIAMOND -> s.is(BlockTags.DIAMOND_ORES);
        };
    }

    /** Exposed to air and not touching liquids (so zombies don't flood themselves). */
    private static boolean exposed(Level l, BlockPos p) {
        boolean air = false;
        for (Direction d : Direction.values()) {
            BlockPos n = p.relative(d);
            BlockState s = st(l, n);
            if (!s.getFluidState().isEmpty()) return false;
            if (s.getCollisionShape(l, n).isEmpty()) air = true;
        }
        return air;
    }

    /** A log that is the base of a natural tree (non-persistent leaves nearby above). */
    private static boolean naturalTreeBase(Level l, BlockPos base) {
        if (st(l, base.below()).is(BlockTags.LOGS)) return false;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                for (int dy = 2; dy <= 10; dy++) {
                    BlockState s = st(l, base.offset(dx, dy, dz));
                    if (s.is(BlockTags.LEAVES) && s.hasProperty(LeavesBlock.PERSISTENT)
                            && !s.getValue(LeavesBlock.PERSISTENT)) return true;
                }
            }
        }
        return false;
    }

    private BlockPos find(ZombieKit.Res r) {
        Level l = z.level();
        BlockPos o = z.blockPosition();
        int rad = SZConfig.GRIND_RADIUS.get();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (int dx = -rad; dx <= rad; dx++) {
            for (int dz = -rad; dz <= rad; dz++) {
                m.set(o.getX() + dx, o.getY(), o.getZ() + dz);
                if (!l.hasChunkAt(m)) continue;
                for (int dy = -8; dy <= 8; dy++) {
                    m.set(o.getX() + dx, o.getY() + dy, o.getZ() + dz);
                    if (l.isOutsideBuildHeight(m)) continue;
                    if (!matches(l, m, r)) continue;
                    double d = o.distSqr(m);
                    if (d >= bestD) continue;
                    if (blacklist.contains(m.asLong())) continue;
                    BlockPos p = m.immutable();
                    if (r == ZombieKit.Res.LOG) {
                        if (!naturalTreeBase(l, p)) continue;
                    } else if (!exposed(l, p)) {
                        continue;
                    }
                    best = p;
                    bestD = d;
                }
            }
        }
        return best;
    }

    private void finish() {
        Level l = z.level();
        BlockPos pos = target;
        clearProgress();
        if (matches(l, pos, res)) harvest(l, pos);
        target = null;
        scanCd = 0;
        ZombieKit.restoreMain(z);
        ZombieKit.tryCraft(z);
    }

    private void harvest(Level l, BlockPos pos) {
        switch (res) {
            case LOG -> {
                Set<BlockPos> logs = collectTree(l, pos);
                l.destroyBlock(pos, false, z);
                for (BlockPos p : logs) {
                    if (!p.equals(pos)) l.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                }
                ZombieKit.add(z, "logs", logs.size());
            }
            case STONE -> {
                l.destroyBlock(pos, false, z);
                ZombieKit.add(z, "stone", 1);
                ItemStack cur = ZombieGear.getBlocks(z);
                if (SZConfig.BUILD.get() && (cur.isEmpty() || cur.is(Items.COBBLESTONE)) && cur.getCount() < 64) {
                    ZombieGear.setBlocks(z, new ItemStack(Items.COBBLESTONE, cur.getCount() + 1));
                }
            }
            case IRON -> {
                l.destroyBlock(pos, false, z);
                ZombieKit.add(z, "iron", 1);
            }
            case DIAMOND -> {
                l.destroyBlock(pos, false, z);
                ZombieKit.add(z, "diamond", 1);
            }
        }
    }

    private Set<BlockPos> collectTree(Level l, BlockPos origin) {
        Set<BlockPos> found = new HashSet<>();
        Deque<BlockPos> q = new ArrayDeque<>();
        found.add(origin);
        q.add(origin);
        while (!q.isEmpty() && found.size() < 48) {
            BlockPos p = q.poll();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        BlockPos n = p.offset(dx, dy, dz);
                        if (found.contains(n)) continue;
                        if (Math.abs(n.getX() - origin.getX()) > 6 || Math.abs(n.getZ() - origin.getZ()) > 6) continue;
                        if (n.getY() < origin.getY()) continue;
                        if (st(l, n).is(BlockTags.LOGS)) {
                            found.add(n);
                            q.add(n);
                        }
                    }
                }
            }
        }
        return found;
    }
}
