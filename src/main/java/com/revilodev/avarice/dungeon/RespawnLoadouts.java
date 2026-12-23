package com.revilodev.avarice.dungeon;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import com.revilodev.avarice.persistence.PlayerDataStore;

public final class RespawnLoadouts {
    private static final Map<net.minecraft.server.MinecraftServer, Map<UUID, DungeonDeck.RunState>> STATES = new WeakHashMap<>();
    private RespawnLoadouts() { }
    public static void open(ServerPlayer player) {
        if (!player.getPersistentData().getBooleanOr("avarice_choose_loadout", false) || !player.isAlive()
                || !player.level().dimension().equals(com.revilodev.avarice.world.AvariceDimensions.ABYSS)) return;
        var states = STATES.computeIfAbsent(player.level().getServer(), ignored -> new HashMap<>());
        var state = states.computeIfAbsent(player.getUUID(), ignored -> {
            var selection = new DungeonDeck.RunState(player.getUUID(), Set.of(player.getUUID()));
            DungeonDeck.rollLoadoutOptions(selection, player.getRandom());
            return selection;
        });
        player.openMenu(DungeonWaveMenu.provider(state, 1));
    }
    public static boolean valid(ServerPlayer player, DungeonDeck.RunState state) {
        return player.getPersistentData().getBooleanOr("avarice_choose_loadout", false) && player.level().dimension().equals(com.revilodev.avarice.world.AvariceDimensions.ABYSS)
                && STATES.getOrDefault(player.level().getServer(), Map.of()).get(player.getUUID()) == state;
    }
    public static void forget(ServerPlayer player) {
        var states = STATES.get(player.level().getServer());
        if (states != null) states.remove(player.getUUID());
        player.getPersistentData().remove("avarice_choose_loadout");
    }
    public static boolean select(ServerPlayer player, int option) {
        var states = STATES.get(player.level().getServer());
        var state = states == null ? null : states.get(player.getUUID());
        if (state == null || !valid(player, state) || !DungeonDeck.selectLoadout(state, player, option, state.loadoutOptions(), player.getRandom())) return false;
        PlayerDataStore.get(player.level().getServer()).setRetainedLoadout(player.getUUID(), state.activeLoadouts().get(player.getUUID()));
        player.getPersistentData().remove("avarice_choose_loadout");
        player.getPersistentData().putBoolean("avarice_prepared_loadout", true);
        states.remove(player.getUUID());
        DungeonRunManager.get(player.level().getServer()).readyLoadout(player, state.activeLoadouts().get(player.getUUID()));
        return true;
    }
}
