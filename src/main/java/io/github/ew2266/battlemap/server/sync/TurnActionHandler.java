package io.github.ew2266.battlemap.server.sync;

import io.github.ew2266.battlemap.server.encounter.EncounterManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Server side of {@link TurnActionPayload}: runs the request and answers failures on the action bar. Server thread. */
public final class TurnActionHandler {
    private TurnActionHandler() { }

    /**
     * Performs the action for the player. Returns true if it succeeded; failures are reported to the player on the
     * action bar. Public for GameTests (the network handler delegates here).
     */
    public static boolean handle(ServerPlayer player, TurnActionPayload.Action action) {
        Component failure = switch (action) {
            case END_TURN -> switch (EncounterManager.requestEndTurn(player)) {
                case ENDED -> null;
                case NOT_IN_ENCOUNTER -> notInCombat();
                case NOT_YOUR_TURN -> notYourTurn();
                case PENDING_RESOLUTION -> msg("ewbattlemap.turn.pending", "Wait: a projectile from your turn has not landed yet.");
            };
            case DASH -> switch (EncounterManager.requestDash(player)) {
                case DASHED -> null;
                case NOT_IN_ENCOUNTER -> notInCombat();
                case NOT_YOUR_TURN -> notYourTurn();
                case NO_ACTION_LEFT -> msg("ewbattlemap.turn.no_action", "You have already used your action this turn.");
            };
        };
        if (failure == null) {
            if (action == TurnActionPayload.Action.DASH) {
                player.displayClientMessage(msg("ewbattlemap.turn.dashed", "Dash: your movement this turn is doubled.")
                    .withStyle(ChatFormatting.GREEN), true);
            }
            return true;
        }
        player.displayClientMessage(failure.copy().withStyle(ChatFormatting.RED), true);
        return false;
    }

    private static Component notInCombat() {
        return msg("ewbattlemap.turn.not_in_combat", "You are not in combat.");
    }

    private static Component notYourTurn() {
        return msg("ewbattlemap.turn.not_your_turn", "It is not your turn.");
    }

    private static net.minecraft.network.chat.MutableComponent msg(String key, String fallback) {
        return Component.translatableWithFallback(key, fallback);
    }
}
