package io.github.ew2266.battlemap.server.action;

import io.github.ew2266.battlemap.BattleMapMod;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Server → client: the receiving player's action bar (docs/proposals/action-bar.md). Empty when it is not their turn
 * or they are not in combat. Built by the server from the two hands every time they or the turn budget change.
 * Lead-owned contract.
 *
 * @param entries the actions in display order (index + 1 = number key)
 */
public record ActionBarPayload(List<Entry> entries) implements CustomPacketPayload {
    /** Most entries sent. */
    public static final int MAX_ENTRIES = 16;
    public static final ActionBarPayload EMPTY = new ActionBarPayload(List.of());

    public static final Type<ActionBarPayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(BattleMapMod.MODID, "action_bar"));

    /**
     * One button.
     *
     * @param kind    the action
     * @param offHand the action comes from the off-hand item (false: main hand, or no item for DASH / END_TURN)
     * @param icon    the item shown on the button (empty for DASH / END_TURN / unarmed)
     * @param cost    what it spends (normally the kind's; a rules mod can change what eating and drinking cost)
     * @param enabled usable right now (cost affordable, ammo present, ...)
     * @param reason  why it is disabled (empty when enabled), shown as a tooltip
     * @param range   Jump: how far the player leaps right now, in blocks; else 0
     */
    public record Entry(ActionKind kind, boolean offHand, ItemStack icon, ActionKind.Cost cost, boolean enabled, Component reason,
                        float range) {
        static final StreamCodec<RegistryFriendlyByteBuf, Entry> STREAM_CODEC = StreamCodec.of(
            (buf, e) -> {
                ByteBufCodecs.VAR_INT.encode(buf, e.kind().ordinal());
                ByteBufCodecs.BOOL.encode(buf, e.offHand());
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, e.icon());
                ByteBufCodecs.VAR_INT.encode(buf, e.cost().ordinal());
                ByteBufCodecs.BOOL.encode(buf, e.enabled());
                ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, e.reason());
                buf.writeFloat(e.range());
            },
            buf -> new Entry(ActionKind.byId(ByteBufCodecs.VAR_INT.decode(buf)), ByteBufCodecs.BOOL.decode(buf),
                ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                ActionKind.Cost.values()[ByteBufCodecs.VAR_INT.decode(buf)], ByteBufCodecs.BOOL.decode(buf),
                ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf), buf.readFloat()));
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, ActionBarPayload> STREAM_CODEC = StreamCodec.of(
        (buf, p) -> {
            ByteBufCodecs.VAR_INT.encode(buf, p.entries().size());
            for (Entry e : p.entries()) Entry.STREAM_CODEC.encode(buf, e);
        },
        buf -> {
            int n = ByteBufCodecs.VAR_INT.decode(buf);
            if (n < 0 || n > MAX_ENTRIES) throw new IllegalArgumentException("action_bar: bad size " + n);
            List<Entry> list = new ArrayList<>(n);
            for (int i = 0; i < n; i++) list.add(Entry.STREAM_CODEC.decode(buf));
            return new ActionBarPayload(list);
        });

    public ActionBarPayload {
        if (entries.size() > MAX_ENTRIES) throw new IllegalArgumentException("too many action bar entries");
        entries = List.copyOf(entries);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
