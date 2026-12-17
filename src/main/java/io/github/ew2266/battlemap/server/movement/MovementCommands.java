package io.github.ew2266.battlemap.server.movement;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.server.service.BattleMapServices;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Debug command {@code /ewbattlemap move budget <blocks> | lock | release | status} (acts on the caller). */
@EventBusSubscriber(modid = BattleMapMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class MovementCommands {
    private MovementCommands() { }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        // Permission check on "move" (not the shared root) so Brigadier merging with other workers' nodes is safe.
        event.getDispatcher().register(Commands.literal(BattleMapMod.MODID)
                .then(Commands.literal("move")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.literal("budget")
                                .then(Commands.argument("blocks", DoubleArgumentType.doubleArg(0, 1000))
                                        .executes(ctx -> {
                                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                                            BattleMapServices.movement().startTurn(p, DoubleArgumentType.getDouble(ctx, "blocks"));
                                            return status(ctx.getSource());
                                        })))
                        .then(Commands.literal("lock").executes(ctx -> {
                            BattleMapServices.movement().lock(ctx.getSource().getPlayerOrException());
                            return status(ctx.getSource());
                        }))
                        .then(Commands.literal("release").executes(ctx -> {
                            BattleMapServices.movement().release(ctx.getSource().getPlayerOrException());
                            return status(ctx.getSource());
                        }))
                        .then(Commands.literal("status").executes(ctx -> status(ctx.getSource())))));
    }

    private static int status(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        String text = "Movement: " + ServerMovementGate.INSTANCE.describe(p);
        source.sendSuccess(() -> Component.literal(text), false);
        return 1;
    }
}
