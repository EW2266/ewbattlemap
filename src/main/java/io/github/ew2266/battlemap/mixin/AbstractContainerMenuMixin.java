package io.github.ew2266.battlemap.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.ew2266.battlemap.server.action.ItemCosts;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;

/** Changing armor or a shield in an encounter can cost something (ItemCosts): equipment changes can't be cancelled by event. */
@Mixin(AbstractContainerMenu.class)
public abstract class AbstractContainerMenuMixin {
    @WrapMethod(method = "clicked")
    private void ewbattlemap$clicked(int slotId, int button, ClickType type, Player player, Operation<Void> original) {
        ItemCosts.click((AbstractContainerMenu) (Object) this, slotId, button, type, player,
            () -> original.call(slotId, button, type, player));
    }
}
