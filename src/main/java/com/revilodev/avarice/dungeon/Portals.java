package com.revilodev.avarice.dungeon;

import com.revilodev.avarice.network.BailPayload;
import com.revilodev.avarice.world.AvariceDimensions;
import com.revilodev.avarice.world.block.PortalBlock;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = "avarice")
public final class Portals {
    private record Offer(long token, UUID run, BlockPos pos, long expires) { }
    private static final Map<UUID, Long> CONTACTS = new HashMap<>();
    private static final Map<UUID, Offer> OFFERS = new HashMap<>();
    private Portals() { }
    public static void touch(ServerPlayer player, BlockPos pos, PortalBlock.Kind kind) {
        long now = player.level().getServer().overworld().getGameTime();
        Long previous = CONTACTS.put(player.getUUID(), now);
        if (previous != null && now - previous <= 10) return;
        var runs = DungeonRunManager.get(player.level().getServer());
        if (kind == PortalBlock.Kind.BAIL) {
            var run = runs.findActiveRun(player.getUUID()).orElse(null);
            if (!player.level().dimension().equals(AvariceDimensions.DUNGEON) || run == null || run.status() != DungeonRunStatus.ACTIVE) return;
            long token = player.getRandom().nextLong();
            OFFERS.put(player.getUUID(), new Offer(token, run.runId(), pos.immutable(), now + 1200));
            PacketDistributor.sendToPlayer(player, new BailPayload(token, false));
            return;
        }
        if (kind == PortalBlock.Kind.EXIT && DungeonPreview.owns(player) && runs.findActiveRun(player.getUUID()).isEmpty()) {
            try { DungeonPreview.exit(player); }
            catch (IllegalStateException error) { player.sendSystemMessage(Component.literal(error.getMessage())); }
            return;
        }
        var result = kind == PortalBlock.Kind.EXIT ? runs.exitDungeon(player) : runs.handleGateway(player);
        player.sendSystemMessage(Component.translatable(result.messageKey(), result.run() == null ? 0 : result.run().currentFloor()));
    }
    public static void answer(ServerPlayer player, BailPayload payload) {
        var offer = OFFERS.get(player.getUUID());
        if (offer == null || offer.token() != payload.token()) return;
        OFFERS.remove(player.getUUID());
        if (!payload.accepted() || !player.isAlive() || player.isSpectator() || !player.level().dimension().equals(AvariceDimensions.DUNGEON)
                || player.level().getServer().overworld().getGameTime() > offer.expires()
                || player.distanceToSqr(offer.pos().getX() + .5, offer.pos().getY() + .5, offer.pos().getZ() + .5) > 16
                || !(player.level().getBlockState(offer.pos()).getBlock() instanceof PortalBlock portal) || portal.kind() != PortalBlock.Kind.BAIL) return;
        var runs = DungeonRunManager.get(player.level().getServer());
        var run = runs.findActiveRun(player.getUUID()).orElse(null);
        if (run == null || !run.runId().equals(offer.run()) || run.status() != DungeonRunStatus.ACTIVE) return;
        var result = runs.bail(player);
        player.sendSystemMessage(Component.translatable(result.messageKey()));
    }
    @SubscribeEvent public static void logout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        OFFERS.remove(event.getEntity().getUUID()); CONTACTS.remove(event.getEntity().getUUID());
    }
    @SubscribeEvent public static void stop(net.neoforged.neoforge.event.server.ServerStoppedEvent event) { OFFERS.clear(); CONTACTS.clear(); }
}
