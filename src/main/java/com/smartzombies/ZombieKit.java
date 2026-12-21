package com.smartzombies;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A grinding zombie's inventory, crafting ladder and tool tiers (stored in persistent data). */
final class ZombieKit {
    enum Res {
        LOG("logs"), STONE("stone"), IRON("iron"), DIAMOND("diamond");
        final String key;
        Res(String key) { this.key = key; }
    }

    enum Kind { KIT, SHIELD, ARMOR }

    record Step(Kind kind, int level, EquipmentSlot slot, int logs, Res res, int amt) {}

    /** The order in which a zombie progresses. */
    static final Step[] STEPS = {
        new Step(Kind.KIT, 1, null, 4, null, 0),                    // wooden sword/axe/pickaxe
        new Step(Kind.KIT, 2, null, 2, Res.STONE, 8),               // stone tools
        new Step(Kind.KIT, 3, null, 2, Res.IRON, 8),                // iron tools
        new Step(Kind.SHIELD, 3, null, 2, Res.IRON, 1),             // shield
        new Step(Kind.ARMOR, 3, EquipmentSlot.CHEST, 0, Res.IRON, 8),
        new Step(Kind.ARMOR, 3, EquipmentSlot.LEGS, 0, Res.IRON, 7),
        new Step(Kind.ARMOR, 3, EquipmentSlot.HEAD, 0, Res.IRON, 5),
        new Step(Kind.ARMOR, 3, EquipmentSlot.FEET, 0, Res.IRON, 4),
        new Step(Kind.KIT, 4, null, 2, Res.DIAMOND, 8),             // diamond tools
        new Step(Kind.ARMOR, 4, EquipmentSlot.CHEST, 0, Res.DIAMOND, 8),
        new Step(Kind.ARMOR, 4, EquipmentSlot.LEGS, 0, Res.DIAMOND, 7),
        new Step(Kind.ARMOR, 4, EquipmentSlot.HEAD, 0, Res.DIAMOND, 5),
        new Step(Kind.ARMOR, 4, EquipmentSlot.FEET, 0, Res.DIAMOND, 4),
    };

    private static final Item[] SWORD = {null, Items.WOODEN_SWORD, Items.STONE_SWORD, Items.IRON_SWORD, Items.DIAMOND_SWORD};
    private static final Item[] PICK = {null, Items.WOODEN_PICKAXE, Items.STONE_PICKAXE, Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE};
    private static final Item[] AXE = {null, Items.WOODEN_AXE, Items.STONE_AXE, Items.IRON_AXE, Items.DIAMOND_AXE};

    private ZombieKit() {}

    // ---- storage ----
    private static CompoundTag data(Zombie z) {
        CompoundTag t = z.getPersistentData();
        if (!t.contains("SZKit", 10)) t.put("SZKit", new CompoundTag());
        return t.getCompound("SZKit");
    }

    static int get(Zombie z, String key) {
        return data(z).getInt(key);
    }

    static void set(Zombie z, String key, int v) {
        data(z).putInt(key, v);
    }

    static void add(Zombie z, String key, int d) {
        set(z, key, get(z, key) + d);
    }

    static boolean hasProgress(Zombie z) {
        return z.getPersistentData().contains("SZKit", 10)
                && (get(z, "step") > 0 || get(z, "axe") > 0 || get(z, "logs") > 0);
    }

    // ---- progression ----
    static Step currentStep(Zombie z) {
        int i = get(z, "step");
        return i < STEPS.length ? STEPS[i] : null;
    }

    /** Which resource the zombie should gather next, or null if it can craft / is finished. */
    static Res neededResource(Zombie z) {
        Step s = currentStep(z);
        if (s == null) return null;
        if (get(z, "logs") < s.logs()) return Res.LOG;
        if (s.res() != null && get(z, s.res().key) < s.amt()) return s.res();
        return null;
    }

    /** Crafts every step that is affordable. Returns true if anything was crafted. */
    static boolean tryCraft(Zombie z) {
        boolean any = false;
        while (true) {
            Step s = currentStep(z);
            if (s == null) break;
            if (s.kind() == Kind.SHIELD && !SZConfig.SHIELDS.get()) {
                set(z, "step", get(z, "step") + 1);
                continue;
            }
            if (get(z, "logs") < s.logs()) break;
            if (s.res() != null && get(z, s.res().key) < s.amt()) break;
            add(z, "logs", -s.logs());
            if (s.res() != null) add(z, s.res().key, -s.amt());
            apply(z, s);
            set(z, "step", get(z, "step") + 1);
            any = true;
        }
        return any;
    }

    private static void apply(Zombie z, Step s) {
        switch (s.kind()) {
            case KIT -> {
                set(z, "sword", Math.max(get(z, "sword"), s.level()));
                set(z, "pick", Math.max(get(z, "pick"), s.level()));
                set(z, "axe", Math.max(get(z, "axe"), s.level()));
                refreshCombat(z);
                z.playSound(SoundEvents.ANVIL_USE, 0.5F, 1.4F);
            }
            case SHIELD -> {
                if (z.getOffhandItem().isEmpty()) {
                    z.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
                    z.setDropChance(EquipmentSlot.OFFHAND, 0.5F);
                }
                z.playSound(SoundEvents.ANVIL_USE, 0.5F, 1.2F);
            }
            case ARMOR -> {
                ArmorItem it = (ArmorItem) armor(s.level(), s.slot());
                ItemStack cur = z.getItemBySlot(s.slot());
                if (cur.getItem() instanceof ArmorItem && ((ArmorItem) cur.getItem()).getDefense() >= it.getDefense()) return;
                z.setItemSlot(s.slot(), new ItemStack(it));
                z.setDropChance(s.slot(), 0.5F);
                z.playSound(s.level() >= 4 ? SoundEvents.ARMOR_EQUIP_DIAMOND : SoundEvents.ARMOR_EQUIP_IRON, 1.0F, 1.0F);
            }
        }
    }

    private static Item armor(int level, EquipmentSlot slot) {
        boolean d = level >= 4;
        return switch (slot) {
            case HEAD -> d ? Items.DIAMOND_HELMET : Items.IRON_HELMET;
            case CHEST -> d ? Items.DIAMOND_CHESTPLATE : Items.IRON_CHESTPLATE;
            case LEGS -> d ? Items.DIAMOND_LEGGINGS : Items.IRON_LEGGINGS;
            default -> d ? Items.DIAMOND_BOOTS : Items.IRON_BOOTS;
        };
    }

    // ---- tools in hand ----
    static boolean isMade(ItemStack s) {
        if (s.isEmpty()) return false;
        Item i = s.getItem();
        for (int k = 1; k <= 4; k++) {
            if (i == SWORD[k] || i == PICK[k] || i == AXE[k]) return true;
        }
        return false;
    }

    /** Puts crafted sword in main hand and crafted axe in the spare slot (never overwrites looted gear). */
    static void refreshCombat(Zombie z) {
        int sw = get(z, "sword");
        int ax = get(z, "axe");
        if (sw > 0) {
            ItemStack main = z.getMainHandItem();
            if (main.isEmpty() || isMade(main)) z.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(SWORD[sw]));
        }
        if (ax > 0 && SZConfig.WEAPON_SWITCH.get()) {
            ItemStack alt = ZombieGear.getAlt(z);
            if (alt.isEmpty() || isMade(alt)) ZombieGear.setAlt(z, new ItemStack(AXE[ax]));
        }
    }

    static void equipTool(Zombie z, Res r) {
        int tier = toolTier(z, r);
        if (tier <= 0) return;
        ItemStack main = z.getMainHandItem();
        if (main.isEmpty() || isMade(main)) {
            z.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(r == Res.LOG ? AXE[tier] : PICK[tier]));
        }
    }

    static void restoreMain(Zombie z) {
        if (isMade(z.getMainHandItem())) {
            int sw = get(z, "sword");
            z.setItemSlot(EquipmentSlot.MAINHAND, sw > 0 ? new ItemStack(SWORD[sw]) : ItemStack.EMPTY);
        }
    }

    static int toolTier(Zombie z, Res r) {
        return r == Res.LOG ? get(z, "axe") : get(z, "pick");
    }

    static int mineTicks(Zombie z, Res r) {
        int base = switch (r) {
            case LOG -> 60;
            case STONE -> 70;
            case IRON -> 110;
            case DIAMOND -> 150;
        };
        return Math.max(12, (int) (base / (1.0D + toolTier(z, r) * 0.8D)));
    }
}
