package com.smartzombies;

import java.util.List;
import java.util.UUID;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FleeSunGoal;
import net.minecraft.world.entity.ai.goal.RestrictSunGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class ZombieEvents {
    private static final UUID SPEED_ID = UUID.fromString("5d0f2a52-1d1f-4c0a-9a41-0b6f8d1c0001");
    private static final UUID NIGHT_SPEED_ID = UUID.fromString("5d0f2a52-1d1f-4c0a-9a41-0b6f8d1c0002");
    private static final UUID NIGHT_RANGE_ID = UUID.fromString("5d0f2a52-1d1f-4c0a-9a41-0b6f8d1c0003");
    private static final String INIT_TAG = "SmartZombieInit";

    private static boolean supported(Zombie z) {
        EntityType<?> type = z.getType();
        return type == EntityType.ZOMBIE || type == EntityType.HUSK;
    }

    static boolean isNight(Level l) {
        if (l.dimension() != Level.OVERWORLD) return false;
        long t = l.getDayTime() % 24000L;
        return t >= 13000L && t < 23000L;
    }

    @SubscribeEvent
    public void onJoin(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide()) return;
        if (!(e.getEntity() instanceof Zombie)) return;
        Zombie z = (Zombie) e.getEntity();
        if (!supported(z)) return;

        boolean already = z.goalSelector.getAvailableGoals().stream().anyMatch(w ->
                w.getGoal() instanceof ShieldGoal || w.getGoal() instanceof BowAttackGoal
                        || w.getGoal() instanceof WeaponSwitchGoal || w.getGoal() instanceof RestrictSunGoal
                        || w.getGoal() instanceof SeekLootGoal || w.getGoal() instanceof BuildToTargetGoal
                        || w.getGoal() instanceof GrindGoal);
        if (!already) {
            if (SZConfig.SHIELDS.get()) z.goalSelector.addGoal(1, new ShieldGoal(z));
            if (SZConfig.BOWS.get()) z.goalSelector.addGoal(1, new BowAttackGoal(z));
            if (SZConfig.WEAPON_SWITCH.get()) z.goalSelector.addGoal(1, new WeaponSwitchGoal(z));
            if (SZConfig.BUILD.get()) z.goalSelector.addGoal(2, new BuildToTargetGoal(z));
            if (SZConfig.SEEK_SHADE.get() && z.getType() == EntityType.ZOMBIE) {
                z.goalSelector.addGoal(3, new RestrictSunGoal(z));
                z.goalSelector.addGoal(3, new FleeSunGoal(z, 1.1D));
            }
            if (SZConfig.PICKUP_LOOT.get()) z.goalSelector.addGoal(4, new SeekLootGoal(z));
            if (SZConfig.GRIND.get()) z.goalSelector.addGoal(5, new GrindGoal(z));
        }
        if (SZConfig.PICKUP_LOOT.get()) z.setCanPickUpLoot(false); // we handle pickup ourselves
        if (SZConfig.BREAK_DOORS.get()) z.setCanBreakDoors(true);

        if (!e.loadedFromDisk() && !z.getPersistentData().getBoolean(INIT_TAG)) {
            giveGear(z);
            z.getPersistentData().putBoolean(INIT_TAG, true);
        }
        SmartZombies.LOGGER.info("SmartZombies handled {} main={} off={} blocks={}",
                z.getType(), z.getMainHandItem(), z.getOffhandItem(), ZombieGear.getBlocks(z));
    }

    private void giveGear(Zombie z) {
        if (!SZConfig.START_GEAR.get()) return; // zombies start empty-handed and earn their gear
        RandomSource r = z.getRandom();
        if (z.getMainHandItem().isEmpty()) {
            if (SZConfig.BOWS.get() && r.nextDouble() < SZConfig.BOW_CHANCE.get()) {
                z.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
                ZombieGear.setAlt(z, new ItemStack(r.nextBoolean() ? Items.IRON_SWORD : Items.STONE_SWORD));
            } else {
                boolean iron = r.nextFloat() < 0.4F;
                z.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(iron ? Items.IRON_SWORD : Items.STONE_SWORD));
                if (SZConfig.WEAPON_SWITCH.get()) {
                    ZombieGear.setAlt(z, new ItemStack(iron ? Items.IRON_AXE : Items.STONE_AXE));
                }
            }
        }
        if (SZConfig.SHIELDS.get() && z.getOffhandItem().isEmpty()
                && !(z.getMainHandItem().getItem() instanceof BowItem)
                && r.nextDouble() < SZConfig.SHIELD_CHANCE.get()) {
            z.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        }
        if (SZConfig.BUILD.get() && r.nextDouble() < SZConfig.BUILDER_CHANCE.get()) {
            Item block = r.nextBoolean() ? Items.COBBLESTONE : Items.DIRT;
            ZombieGear.setBlocks(z, new ItemStack(block, 16 + r.nextInt(17)));
        }
    }

    @SubscribeEvent
    public void onDrops(LivingDropsEvent e) {
        if (!(e.getEntity() instanceof Zombie)) return;
        Zombie z = (Zombie) e.getEntity();
        if (z.level().isClientSide || !supported(z)) return;

        ItemStack alt = ZombieGear.getAlt(z);
        if (!alt.isEmpty() && (z.getPersistentData().getBoolean(ZombieGear.ALT_KEEP)
                || z.getRandom().nextFloat() < 0.085F)) {
            addDrop(e, z, alt);
        }
        ItemStack blocks = ZombieGear.getBlocks(z);
        if (!blocks.isEmpty()) addDrop(e, z, blocks);
    }

    private static void addDrop(LivingDropsEvent e, Zombie z, ItemStack s) {
        ItemEntity ie = new ItemEntity(z.level(), z.getX(), z.getY(), z.getZ(), s.copy());
        ie.setDefaultPickUpDelay();
        e.getDrops().add(ie);
    }

    @SubscribeEvent
    public void onTick(LivingEvent.LivingTickEvent e) {
        if (!(e.getEntity() instanceof Zombie)) return;
        Zombie z = (Zombie) e.getEntity();
        if (z.level().isClientSide || !supported(z)) return;
        if (SZConfig.SUN_IMMUNITY.get() && z.getRemainingFireTicks() > 0 && z.level().isDay()
                && !z.isInLava() && ZombieKit.hasProgress(z)) {
            z.clearFire(); // grinders survive the sunrise so their progress isn't lost
        }
        if (z.tickCount % 20 != 0) return;

        boolean night = SZConfig.NIGHT_BUFF.get() && isNight(z.level());
        setMod(z.getAttribute(Attributes.MOVEMENT_SPEED), SPEED_ID, "smartzombies.speed",
                SZConfig.SPEED_BONUS.get(), AttributeModifier.Operation.MULTIPLY_BASE, SZConfig.SPEED_BONUS.get() > 0);
        setMod(z.getAttribute(Attributes.MOVEMENT_SPEED), NIGHT_SPEED_ID, "smartzombies.night_speed",
                SZConfig.NIGHT_SPEED_BONUS.get(), AttributeModifier.Operation.MULTIPLY_BASE, night);
        setMod(z.getAttribute(Attributes.FOLLOW_RANGE), NIGHT_RANGE_ID, "smartzombies.night_range",
                SZConfig.NIGHT_RANGE_BONUS.get(), AttributeModifier.Operation.ADDITION, night);

        LivingEntity target = z.getTarget();
        if (night && target != null && z.tickCount % 40 == 0 && validTarget(target)) {
            List<Zombie> mates = z.level().getEntitiesOfClass(Zombie.class, z.getBoundingBox().inflate(24.0D),
                    o -> o != z && o.getTarget() == null && supported(o));
            for (Zombie o : mates) o.setTarget(target); // horde call
        }
    }

    private static boolean validTarget(LivingEntity t) {
        if (!t.isAlive()) return false;
        if (t instanceof Player) {
            Player p = (Player) t;
            return !p.isCreative() && !p.isSpectator();
        }
        return true;
    }

    private static void setMod(AttributeInstance inst, UUID id, String name, double amount,
                               AttributeModifier.Operation op, boolean on) {
        if (inst == null) return;
        AttributeModifier cur = inst.getModifier(id);
        if (!on) {
            if (cur != null) inst.removeModifier(id);
            return;
        }
        if (cur != null && cur.getAmount() == amount) return;
        if (cur != null) inst.removeModifier(id);
        inst.addTransientModifier(new AttributeModifier(id, name, amount, op));
    }
}
