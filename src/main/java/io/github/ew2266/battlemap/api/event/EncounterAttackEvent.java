package io.github.ew2266.battlemap.api.event;

import io.github.ew2266.battlemap.api.EncounterView;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.common.damagesource.DamageContainer;

/**
 * Damage from an encounter member on its own turn is about to land (melee, projectile, or anything else whose
 * {@link DamageSource#getEntity()} is the acting member: sweep hits, thorns, explosions). Posted from NeoForge's
 * {@code LivingIncomingDamageEvent}, after the engine's turn and action checks.
 * <p>
 * Cancel = the attack misses (no damage, no knockback). {@link #setAmount} changes the damage. The amount is
 * <b>before</b> vanilla armor, enchantments and shield blocking, and before the invulnerability-frame check;
 * {@link #getContainer()} lets a listener change those reductions (e.g. remove the ARMOR reduction when it applies its
 * own Armor Class). Without listeners, vanilla damage applies.
 */
public final class EncounterAttackEvent extends EncounterEvent implements ICancellableEvent {
    private final Entity attacker;
    private final LivingEntity target;
    private final DamageContainer container;
    private final boolean targetIsMember;

    public EncounterAttackEvent(EncounterView encounter, Entity attacker, LivingEntity target, DamageContainer container,
                                boolean targetIsMember) {
        super(encounter);
        this.attacker = attacker;
        this.target = target;
        this.container = container;
        this.targetIsMember = targetIsMember;
    }

    public Entity getAttacker() { return attacker; }
    public LivingEntity getTarget() { return target; }
    public DamageSource getSource() { return container.getSource(); }
    public DamageContainer getContainer() { return container; }

    /** False when the damage hits something outside the encounter (e.g. a sweep hit on a bystander). */
    public boolean isTargetMember() { return targetIsMember; }

    public float getAmount() { return container.getNewDamage(); }
    public void setAmount(float amount) { container.setNewDamage(Math.max(0, amount)); }
}
