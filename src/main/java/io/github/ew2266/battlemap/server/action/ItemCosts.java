package io.github.ew2266.battlemap.server.action;

import io.github.ew2266.battlemap.api.event.ItemCostEvent;
import io.github.ew2266.battlemap.api.event.ItemCostEvent.Cost;
import io.github.ew2266.battlemap.api.event.ItemCostEvent.Use;
import io.github.ew2266.battlemap.server.action.ActionBar.Reasons;
import io.github.ew2266.battlemap.server.encounter.CombatEncounter;
import io.github.ew2266.battlemap.server.encounter.EncounterManager;
import java.util.function.Predicate;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PlaceOnWaterBlockItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;

/**
 * What items cost in an encounter outside attacks, shots and throws (user decision 2026-12-19): placing a block, emptying
 * or filling a bucket, making fire, an end crystal and pulling a creature with a fishing rod take the action; eating,
 * drinking and changing equipment ask {@link ItemCostEvent}. Every way to do these runs through the vanilla calls wrapped
 * by the mixins ({@code ServerPlayerGameModeMixin}, {@code AbstractContainerMenuMixin}), so first person and the action
 * bar pay alike. Refused before anything happens, paid only if it worked. Server thread.
 */
public final class ItemCosts {
    private ItemCosts() { }

    // ---------------------------------------------------------------- asking and paying

    public static Cost cost(CombatEncounter enc, ServerPlayer player, ItemStack stack, Use use) {
        return NeoForge.EVENT_BUS.post(new ItemCostEvent(enc, player, stack, use)).getCost();
    }

    /** Why the player can't pay {@code cost} now, or null. */
    @Nullable
    public static Component refusal(CombatEncounter enc, ServerPlayer player, Cost cost, Use use) {
        return switch (cost) {
            case NONE -> use == Use.CONSUME && !enc.isActing(player) ? Reasons.notYourTurn() : null;
            case FORBIDDEN -> use == Use.ARMOR ? Reasons.armorInCombat() : Reasons.forbidden();
            case ACTION -> !enc.isActing(player) ? Reasons.notYourTurn() : enc.hasActionLeft(player) ? null : Reasons.noAction();
            case BONUS_ACTION -> !enc.isActing(player) ? Reasons.notYourTurn()
                : enc.hasBonusActionLeft(player) ? null : Reasons.noBonusAction();
        };
    }

    private static void refuse(ServerPlayer player, Component reason) {
        player.displayClientMessage(reason.copy().withStyle(ChatFormatting.RED), true);
        player.inventoryMenu.sendAllDataToRemote(); // the client has already played it out
    }

    /** Runs {@code use} if the player may pay the action, and pays if {@code worked}; otherwise returns {@code refused}. */
    private static <T> T forAction(CombatEncounter enc, ServerPlayer player, String kind, T refused, Supplier<T> use, Predicate<T> worked) {
        Component reason = refusal(enc, player, Cost.ACTION, Use.CONSUME);
        if (reason != null) {
            refuse(player, reason);
            return refused;
        }
        T result = use.get();
        if (worked.test(result)) enc.spend(player, Cost.ACTION, kind);
        return result;
    }

    // ---------------------------------------------------------------- items used on the world

    /** Changes the world when used on a block: blocks (TNT too), flint and steel, fire charge, end crystal. */
    public static boolean isPlaceable(ItemStack stack) {
        return stack.getItem() instanceof BlockItem || isFireStarter(stack) || stack.is(Items.END_CRYSTAL);
    }

    private static boolean isFireStarter(ItemStack stack) {
        return stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE);
    }

    /** Everything the bar's Place covers. Food that can be planted (berries, carrots) is only Use there. */
    public static boolean isPlaceAction(ItemStack stack) {
        return (isPlaceable(stack) || stack.getItem() instanceof BucketItem) && !ActionItems.isUsable(stack);
    }

    /** {@code ItemStack.useOn} of a player. */
    public static <T> T useOn(@Nullable Player user, ItemStack stack, T refused, Supplier<T> use, Predicate<T> worked) {
        if (!(user instanceof ServerPlayer player) || !isPlaceable(stack)) return use.get();
        CombatEncounter enc = EncounterManager.find(player).orElse(null);
        return enc == null ? use.get() : forAction(enc, player, "place", refused, use, worked);
    }

    /** A block that reacts to the held item itself: only lighting TNT costs something. */
    public static <T> T useItemOnBlock(Player user, BlockState state, ItemStack stack, T refused, Supplier<T> use, Predicate<T> worked) {
        return state.is(Blocks.TNT) && isFireStarter(stack) ? useOn(user, stack, refused, use, worked) : use.get();
    }

    /** {@code ItemStack.use} of a player: buckets, lily pads, fishing rods and armor worn with a right click. */
    public static <T> T use(Player user, ItemStack stack, T refused, Supplier<T> use, Predicate<T> worked) {
        if (!(user instanceof ServerPlayer player)) return use.get();
        CombatEncounter enc = EncounterManager.find(player).orElse(null);
        if (enc == null) return use.get();
        if (stack.getItem() instanceof BucketItem || stack.getItem() instanceof PlaceOnWaterBlockItem) {
            return forAction(enc, player, "place", refused, use, worked);
        }
        if (stack.getItem() instanceof FishingRodItem) {
            // Casting and reeling in are free on your turn; pulling a creature is the action.
            if (player.fishing != null && player.fishing.getHookedIn() instanceof LivingEntity) {
                return forAction(enc, player, "pull", refused, use, worked);
            }
            if (enc.isActing(player)) return use.get();
            refuse(player, Reasons.notYourTurn());
            return refused;
        }
        if (Equipable.get(stack) != null && isArmor(player, stack)) {
            Cost cost = cost(enc, player, stack, Use.ARMOR);
            Component reason = refusal(enc, player, cost, Use.ARMOR);
            if (reason != null) {
                refuse(player, reason);
                return refused;
            }
            T result = use.get();
            if (worked.test(result)) enc.spend(player, cost, "equip");
            return result;
        }
        return use.get();
    }

    // ---------------------------------------------------------------- equipment

    private static boolean isArmor(Player player, ItemStack stack) {
        return !stack.isEmpty() && player.getEquipmentSlotForItem(stack).getType() == EquipmentSlot.Type.HUMANOID_ARMOR;
    }

    /** {@code AbstractContainerMenu.clicked}: runs the click unless it would change equipment the player can't pay for. */
    public static void click(AbstractContainerMenu menu, int slotId, int button, ClickType type, Player clicker, Runnable click) {
        CombatEncounter enc = clicker instanceof ServerPlayer sp ? EncounterManager.find(sp).orElse(null) : null;
        if (enc == null) {
            click.run();
            return;
        }
        ServerPlayer player = (ServerPlayer) clicker;
        Inventory inv = player.getInventory();
        Slot slot = slotId >= 0 && slotId < menu.slots.size() ? menu.slots.get(slotId) : null;
        int own = slot != null && slot.container == inv ? slot.getContainerSlot() : -1;
        ItemStack inSlot = slot == null ? ItemStack.EMPTY : slot.getItem();
        boolean numberKey = type == ClickType.SWAP && button >= 0 && button < 9;
        boolean offHandKey = type == ClickType.SWAP && button == Inventory.SLOT_OFFHAND;
        boolean shift = type == ClickType.QUICK_MOVE && menu instanceof InventoryMenu;
        ItemStack incoming = numberKey ? inv.getItem(button) : offHandKey ? inv.offhand.get(0) : menu.getCarried();

        Use use = null;
        ItemStack stack = ItemStack.EMPTY;
        if (own >= 36 && own < Inventory.SLOT_OFFHAND) {
            use = Use.ARMOR;
            stack = inSlot.isEmpty() ? incoming : inSlot;
        } else if (shift && isArmor(player, inSlot) && player.getItemBySlot(player.getEquipmentSlotForItem(inSlot)).isEmpty()) {
            use = Use.ARMOR;
            stack = inSlot;
        } else if (own == Inventory.SLOT_OFFHAND || offHandKey
            || shift && ActionItems.isShield(inSlot) && player.getOffhandItem().isEmpty()) {
            stack = ActionItems.isShield(inSlot) ? inSlot : incoming;
            if (ActionItems.isShield(stack)) use = Use.SHIELD;
        }
        if (use == null || stack.isEmpty()) {
            click.run();
            return;
        }
        Cost cost = cost(enc, player, stack.copy(), use);
        Component reason = refusal(enc, player, cost, use);
        if (reason != null) {
            refuse(player, reason);
            return;
        }
        ItemStack[] before = worn(player);
        click.run();
        ItemStack[] after = worn(player);
        for (int i = 0; i < before.length; i++) {
            if (!ItemStack.matches(before[i], after[i])) {
                enc.spend(player, cost, "equip");
                return;
            }
        }
    }

    private static ItemStack[] worn(ServerPlayer player) {
        Inventory inv = player.getInventory();
        ItemStack[] items = new ItemStack[5];
        for (int i = 0; i < 4; i++) items[i] = inv.armor.get(i).copy();
        items[4] = inv.offhand.get(0).copy();
        return items;
    }

    /** The swap-hands key. Returns true to cancel; otherwise the cost has been paid. */
    public static boolean onSwapHands(ServerPlayer player) {
        CombatEncounter enc = EncounterManager.find(player).orElse(null);
        if (enc == null) return false;
        ItemStack off = player.getOffhandItem(), main = player.getMainHandItem();
        ItemStack shield = ActionItems.isShield(off) ? off : ActionItems.isShield(main) ? main : ItemStack.EMPTY;
        if (shield.isEmpty()) return false;
        Cost cost = cost(enc, player, shield, Use.SHIELD);
        Component reason = refusal(enc, player, cost, Use.SHIELD);
        if (reason != null) {
            refuse(player, reason);
            return true;
        }
        enc.spend(player, cost, "equip");
        return false;
    }
}
