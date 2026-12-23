package com.revilodev.avarice.dungeon;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;

public final class RunStats {
    private static final String KEY = "avarice_run_stats";
    private RunStats() { }
    private static long stat(ServerPlayer player, Identifier id) { return player.getStats().getValue(Stats.CUSTOM.get(id)); }
    public static void begin(ServerPlayer player, UUID run) {
        com.revilodev.avarice.currency.Coins.begin(player, run);
        Bailout.begin(player, run);
        var old = player.getPersistentData().getCompoundOrEmpty(KEY);
        if (old.getStringOr("run", "").equals(run.toString())) return;
        com.revilodev.avarice.stash.RunStash.discard(player);
        var data = new CompoundTag(); data.putString("run", run.toString());
        data.putLong("kills", stat(player, Stats.MOB_KILLS));
        data.putLong("dealt", stat(player, Stats.DAMAGE_DEALT));
        data.putLong("taken", stat(player, Stats.DAMAGE_TAKEN));
        data.putLong("distance", distance(player));
        data.putLong("jumps", stat(player, Stats.JUMP));
        data.putLong("level", com.revilo.levelup.api.LevelUpApi.getLevel(player));
        data.putLong("coins", 0);
        player.getPersistentData().put(KEY, data);
    }
    public static void coins(ServerPlayer player, long amount) {
        var data = player.getPersistentData().getCompoundOrEmpty(KEY);
        if (!data.contains("run") || !player.level().dimension().equals(com.revilodev.avarice.world.AvariceDimensions.DUNGEON)) return;
        long old = data.getLongOr("coins", 0);
        data.putLong("coins", old + Math.min(amount, Long.MAX_VALUE - old));
        player.getPersistentData().put(KEY, data);
    }
    private static long distance(ServerPlayer player) { return stat(player, Stats.WALK_ONE_CM) + stat(player, Stats.SPRINT_ONE_CM) + stat(player, Stats.CROUCH_ONE_CM); }
    public static java.util.List<Long> read(ServerPlayer player, UUID run) {
        var data = player.getPersistentData().getCompoundOrEmpty(KEY);
        if (!data.getStringOr("run", "").equals(run.toString())) return java.util.Collections.nCopies(7, 0L);
        return java.util.List.of(Math.max(0, stat(player, Stats.MOB_KILLS) - data.getLongOr("kills", 0)), data.getLongOr("coins", 0),
                Math.max(0, stat(player, Stats.DAMAGE_DEALT) - data.getLongOr("dealt", 0)),
                Math.max(0, stat(player, Stats.DAMAGE_TAKEN) - data.getLongOr("taken", 0)),
                Math.max(0, distance(player) - data.getLongOr("distance", 0)),
                Math.max(0, stat(player, Stats.JUMP) - data.getLongOr("jumps", 0)),
                Math.max(0, com.revilo.levelup.api.LevelUpApi.getLevel(player) - data.getLongOr("level", 0)));
    }
}
