package com.revilodev.avarice.dungeon;

import net.minecraft.server.level.ServerPlayer;

@net.neoforged.fml.common.EventBusSubscriber(modid = "avarice")
public final class PlayerFloors {
    private static final String KEY = "avarice_floor";
    private PlayerFloors() { }

    public static int floor(ServerPlayer player, DungeonRun run) {
        var tag = player.getPersistentData().getCompoundOrEmpty(KEY);
        return tag.getStringOr("run", "").equals(run.runId().toString()) ? tag.getIntOr("floor", run.currentFloor()) : run.currentFloor();
    }

    public static void set(ServerPlayer player, DungeonRun run, int floor) {
        var tag = new net.minecraft.nbt.CompoundTag();
        tag.putString("run", run.runId().toString());
        tag.putInt("floor", floor);
        player.getPersistentData().put(KEY, tag);
    }

    public static boolean returning(ServerPlayer player, DungeonRun run) {
        var tag = player.getPersistentData().getCompoundOrEmpty(KEY);
        return tag.getStringOr("run", "").equals(run.runId().toString()) && tag.getIntOr("floor", -1) == 0;
    }

    @net.neoforged.bus.api.SubscribeEvent
    public static void clone(net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone event) {
        var tag = event.getOriginal().getPersistentData().getCompoundOrEmpty(KEY);
        if (!tag.isEmpty()) event.getEntity().getPersistentData().put(KEY, tag.copy());
    }
}
