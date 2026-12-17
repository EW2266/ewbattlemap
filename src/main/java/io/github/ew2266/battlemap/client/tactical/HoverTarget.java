package io.github.ew2266.battlemap.client.tactical;

import io.github.ew2266.battlemap.rules.path.Cell;
import io.github.ew2266.battlemap.rules.path.PathResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;

/**
 * What the mouse is over in tactical mode.
 *
 * @param kind     what was hit
 * @param entity   the attackable entity ({@link Kind#ENTITY}), else null
 * @param blockHit the interactable block hit ({@link Kind#BLOCK}), else null
 * @param cell     the cell to walk to: the hovered cell ({@link Kind#CELL}), or the reach cell for an entity/block
 *                 (null when already in reach or when no reach cell was found)
 * @param path     path to {@link #cell}, or null if none / not needed
 * @param inReach  entity/block: the player can act from where it stands
 */
record HoverTarget(Kind kind, LivingEntity entity, BlockHitResult blockHit, Cell cell, PathResult path, boolean inReach) {
    enum Kind { CELL, ENTITY, BLOCK }

    /** Same thing under the cursor (ignores the computed path). */
    boolean sameTarget(HoverTarget other) {
        if (other == null || other.kind != kind) return false;
        return switch (kind) {
            case ENTITY -> other.entity == entity;
            case BLOCK -> other.blockHit.getBlockPos().equals(blockHit.getBlockPos());
            case CELL -> other.cell.equals(cell);
        };
    }
}
