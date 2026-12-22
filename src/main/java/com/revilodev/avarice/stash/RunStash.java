package com.revilodev.avarice.stash;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import com.revilodev.avarice.world.AvariceDimensions;
import com.revilodev.avarice.dungeon.DungeonRunManager;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = "avarice")
public final class RunStash {
    private static final Set<UUID> AVAILABLE = new HashSet<>();
    private RunStash() { }
    public static void offer(ServerPlayer player, boolean survived) {
        if (survived) AVAILABLE.add(player.getUUID()); else discard(player);
    }
    public static void discard(ServerPlayer player) { AVAILABLE.remove(player.getUUID()); }
    public static int collect(ServerPlayer player) {
        if (!player.isAlive() || !player.level().dimension().equals(AvariceDimensions.ABYSS)
                || DungeonRunManager.get(player.level().getServer()).findActiveRun(player.getUUID()).isPresent()
                || !AVAILABLE.remove(player.getUUID())) return -1;
        int amount = Stash.get(player).collect(player);
        player.containerMenu.broadcastChanges();
        return amount;
    }
    @SubscribeEvent public static void logout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) { AVAILABLE.remove(event.getEntity().getUUID()); }
    @SubscribeEvent public static void stop(net.neoforged.neoforge.event.server.ServerStoppedEvent event) { AVAILABLE.clear(); }
}
