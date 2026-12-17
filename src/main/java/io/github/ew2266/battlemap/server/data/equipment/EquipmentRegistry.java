package io.github.ew2266.battlemap.server.data.equipment;

import io.github.ew2266.battlemap.rules.data.equipment.ArmorDefinition;
import io.github.ew2266.battlemap.rules.data.equipment.ArmorResult;
import io.github.ew2266.battlemap.rules.data.equipment.ArmorSlot;
import io.github.ew2266.battlemap.rules.data.equipment.WeaponDefinition;
import io.github.ew2266.battlemap.rules.data.equipment.WeaponMatch;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Loaded weapon and armor data (server side), replaced on every datapack reload. */
public final class EquipmentRegistry {
    public static final String UNARMED_STRIKE = "ewbattlemap:unarmed_strike";
    public static final String WAR_PICK = "ewbattlemap:war_pick";
    public static final String IMPROVISED_SHOVEL = "ewbattlemap:improvised_shovel";
    public static final String IMPROVISED_HOE = "ewbattlemap:improvised_hoe";
    public static final String IMPROVISED_OTHER = "ewbattlemap:improvised_other";

    private static volatile WeaponIndex weapons = WeaponIndex.EMPTY;
    private static volatile ArmorIndex armor = ArmorIndex.EMPTY;

    private EquipmentRegistry() { }

    public static WeaponIndex weapons() { return weapons; }
    public static ArmorIndex armor() { return armor; }
    static void setWeapons(WeaponIndex index) { weapons = index; }
    static void setArmor(ArmorIndex index) { armor = index; }

    /** Item id exists in the item registry; getOptional has no air fallback (DefaultedMappedRegistry.java:63). */
    public static boolean itemExists(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl != null && BuiltInRegistries.ITEM.getOptional(rl).isPresent();
    }

    public static String itemId(Item item) { return BuiltInRegistries.ITEM.getKey(item).toString(); }

    /**
     * Weapon for a held stack: empty -> unarmed strike; listed in a file's tiers -> that weapon and tier;
     * pickaxe / shovel / hoe tag -> war pick / improvised shovel / improvised hoe (tier 0); else improvised other.
     * Null only if the needed fallback file is missing from the loaded data.
     */
    public static WeaponMatch weaponFor(ItemStack stack) {
        WeaponIndex w = weapons;
        if (stack == null || stack.isEmpty()) return fallback(w, UNARMED_STRIKE);
        WeaponMatch listed = w.forItem(itemId(stack.getItem()));
        if (listed != null) return listed;
        // Tags are checked at lookup time: they are bound after reload listeners run.
        if (stack.is(ItemTags.PICKAXES)) return fallback(w, WAR_PICK);
        if (stack.is(ItemTags.SHOVELS)) return fallback(w, IMPROVISED_SHOVEL);
        if (stack.is(ItemTags.HOES)) return fallback(w, IMPROVISED_HOE);
        return fallback(w, IMPROVISED_OTHER);
    }

    private static WeaponMatch fallback(WeaponIndex w, String id) {
        WeaponDefinition def = w.weapon(id);
        return def == null ? null : new WeaponMatch(def, 0);
    }

    /** Body armor or shield for an item, or null if no armor file lists it. */
    public static ArmorDefinition armorFor(Item item) { return armor.forItem(itemId(item)); }

    /**
     * Armor rule for an entity's worn head/chest/legs/feet slots and both hands. Items in armor slots that no
     * armor file lists (and are not an elytra in the chest slot) count as empty.
     */
    public static ArmorResult armorFor(LivingEntity entity, int dexMod, int strScore) {
        ArmorIndex a = armor;
        Map<ArmorSlot, ArmorDefinition> worn = new EnumMap<>(ArmorSlot.class);
        boolean elytra = false;
        for (ArmorSlot slot : ArmorSlot.values()) {
            ItemStack stack = entity.getItemBySlot(toEquipmentSlot(slot));
            if (stack.isEmpty()) continue;
            if (slot == ArmorSlot.CHEST && stack.getItem() instanceof ElytraItem) {
                elytra = true;
                continue;
            }
            ArmorDefinition def = a.forItem(itemId(stack.getItem()));
            if (def != null && !def.isShield()) worn.put(slot, def);
        }
        ArmorDefinition shield = shieldIn(a, entity.getMainHandItem());
        if (shield == null) shield = shieldIn(a, entity.getOffhandItem());
        return a.rule().compute(worn, elytra, shield, isDrawingOrLoading(entity), dexMod, strScore);
    }

    /** A bow being drawn or a crossbow being loaded, in either hand (the entity is using that item). */
    public static boolean isDrawingOrLoading(LivingEntity entity) {
        if (!entity.isUsingItem()) return false;
        Item used = entity.getUseItem().getItem();
        return used instanceof BowItem || used instanceof CrossbowItem;
    }

    private static ArmorDefinition shieldIn(ArmorIndex a, ItemStack stack) {
        if (stack.isEmpty()) return null;
        ArmorDefinition def = a.forItem(itemId(stack.getItem()));
        return def != null && def.isShield() ? def : null;
    }

    public static EquipmentSlot toEquipmentSlot(ArmorSlot slot) {
        return switch (slot) {
            case HEAD -> EquipmentSlot.HEAD;
            case CHEST -> EquipmentSlot.CHEST;
            case LEGS -> EquipmentSlot.LEGS;
            case FEET -> EquipmentSlot.FEET;
        };
    }
}
