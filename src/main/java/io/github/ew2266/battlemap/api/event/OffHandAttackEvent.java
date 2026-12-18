package io.github.ew2266.battlemap.api.event;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.Event;

/**
 * Asks whether {@code entity} may make an off-hand attack (Bonus Action, after taking the Attack action this turn)
 * with what it holds. Posted when the action bar is built and again when the attack runs. The engine's vanilla default:
 * allowed when the off hand holds a melee weapon (a sword, axe, mace or trident). Listeners (EW's D20: the SRD 5.2.1
 * Light property for two-weapon fighting) overwrite it with {@link #setAllowed}.
 */
public final class OffHandAttackEvent extends Event {
    private final LivingEntity entity;
    private final ItemStack mainHand;
    private final ItemStack offHand;
    private boolean allowed;

    public OffHandAttackEvent(LivingEntity entity, ItemStack mainHand, ItemStack offHand, boolean allowed) {
        this.entity = entity;
        this.mainHand = mainHand;
        this.offHand = offHand;
        this.allowed = allowed;
    }

    public LivingEntity getEntity() { return entity; }
    /** The main-hand item (do not modify). */
    public ItemStack getMainHand() { return mainHand; }
    /** The off-hand item (do not modify). */
    public ItemStack getOffHand() { return offHand; }

    public boolean isAllowed() { return allowed; }
    public void setAllowed(boolean value) { this.allowed = value; }
}
