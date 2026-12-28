package io.github.ew2266.battlemap.server.encounter;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import io.github.ew2266.battlemap.BattleMapMod;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /ewbattlemap endturn} (any player) and {@code /ewbattlemap encounter status|end [id]} (permission 2).
 * The root literal carries no requirement so Brigadier can merge it with other subsystems' subcommands.
 */
@EventBusSubscriber(modid = BattleMapMod.MODID)
public final class EncounterCommands {
    private EncounterCommands() { }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("ewbattlemap")
            .then(Commands.literal("endturn").executes(EncounterCommands::endTurn))
            .then(Commands.literal("dash").executes(EncounterCommands::dash))
            .then(Commands.literal("encounter")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("status").executes(EncounterCommands::status))
                .then(Commands.literal("end")
                    .executes(EncounterCommands::endOwn)
                    .then(Commands.argument("id", IntegerArgumentType.integer(1)).executes(EncounterCommands::endById)))));
    }

    private static int endTurn(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        CombatEncounter.EndTurnResult result = EncounterManager.requestEndTurn(player);
        switch (result) {
            case ENDED -> ctx.getSource().sendSuccess(() -> Component.translatableWithFallback("ewbattlemap.turn.ended", "Turn ended."), false);
            case NOT_IN_ENCOUNTER -> ctx.getSource().sendFailure(Component.translatableWithFallback("ewbattlemap.turn.not_in_combat", "You are not in combat."));
            case NOT_YOUR_TURN -> ctx.getSource().sendFailure(Component.translatableWithFallback("ewbattlemap.turn.not_your_turn", "It is not your turn."));
            case PENDING_RESOLUTION -> ctx.getSource().sendFailure(
                Component.translatableWithFallback("ewbattlemap.turn.pending", "Wait: a projectile from your turn has not landed yet."));
        }
        return result == CombatEncounter.EndTurnResult.ENDED ? 1 : 0;
    }

    private static int dash(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        CombatEncounter.DashResult result = EncounterManager.requestDash(player);
        switch (result) {
            case DASHED -> ctx.getSource().sendSuccess(() -> Component.translatableWithFallback("ewbattlemap.turn.dashed", "Dash: your movement this turn is doubled."), false);
            case NOT_IN_ENCOUNTER -> ctx.getSource().sendFailure(Component.translatableWithFallback("ewbattlemap.turn.not_in_combat", "You are not in combat."));
            case NOT_YOUR_TURN -> ctx.getSource().sendFailure(Component.translatableWithFallback("ewbattlemap.turn.not_your_turn", "It is not your turn."));
            case NO_ACTION_LEFT -> ctx.getSource().sendFailure(Component.translatableWithFallback("ewbattlemap.turn.no_action", "You have already used your action this turn."));
        }
        return result == CombatEncounter.DashResult.DASHED ? 1 : 0;
    }

    private static int status(CommandContext<CommandSourceStack> ctx) {
        List<CombatEncounter> all = EncounterManager.encounters();
        if (all.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.literal("No encounters running."), false);
            return 0;
        }
        for (CombatEncounter enc : all) {
            for (Component line : enc.describe()) ctx.getSource().sendSuccess(() -> line, false);
        }
        return all.size();
    }

    private static int endOwn(CommandContext<CommandSourceStack> ctx) {
        Entity e = ctx.getSource().getEntity();
        CombatEncounter enc = e == null ? null : EncounterManager.find(e).orElse(null);
        if (enc == null) {
            ctx.getSource().sendFailure(Component.literal("You are not in an encounter; use /ewbattlemap encounter end <id>."));
            return 0;
        }
        enc.end("ended by command");
        ctx.getSource().sendSuccess(() -> Component.literal("Encounter #" + enc.id() + " ended."), true);
        return 1;
    }

    private static int endById(CommandContext<CommandSourceStack> ctx) {
        int id = IntegerArgumentType.getInteger(ctx, "id");
        CombatEncounter enc = EncounterManager.byId(id).orElse(null);
        if (enc == null) {
            ctx.getSource().sendFailure(Component.literal("No encounter #" + id + "."));
            return 0;
        }
        enc.end("ended by command");
        ctx.getSource().sendSuccess(() -> Component.literal("Encounter #" + id + " ended."), true);
        return 1;
    }
}
