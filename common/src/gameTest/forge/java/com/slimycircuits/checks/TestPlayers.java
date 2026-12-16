package com.slimycircuits.checks;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;

/** A survival test player in the level, on a fake connection with a live channel so mod packets can be sent to it. */
final class TestPlayers {
    private TestPlayers() {}

    static void feedCrawler(ServerPlayer player, com.slimycircuits.core.CrawlerBase crawler) {
        crawler.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND);
    }

    static ServerPlayer inLevel(GameTestHelper h) {
        var level = h.getLevel();
        ServerPlayer player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "test-mock-player"));
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player);
        return player;
    }
}
