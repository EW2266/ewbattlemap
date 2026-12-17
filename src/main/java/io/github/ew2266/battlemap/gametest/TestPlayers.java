package io.github.ew2266.battlemap.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;

/**
 * Mock server players for GameTests. Vanilla's {@code GameTestHelper#makeMockServerPlayerInLevel} (L291-310) returns a
 * player whose {@code isCreative()} is always true, whatever its game mode; mob AI then drops it as a target
 * (MeleeAttackGoal stop/canContinueToUse use EntitySelector.NO_CREATIVE_OR_SPECTATOR). Since combat ends when no mob
 * has aggro (user decision 2026-12-16), tests that need a real fight use {@link #survival} instead.
 */
public final class TestPlayers {
    private TestPlayers() { }

    /** Same setup as the vanilla mock, but a real survival player (isCreative follows the game mode). */
    public static ServerPlayer survival(GameTestHelper helper) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-survival-player"), false);
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), cookie.gameProfile(),
            cookie.clientInformation()) {
            @Override
            public boolean isSpectator() {
                return false;
            }
        };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }
}
