package com.revilodev.avarice.room;

import com.mojang.serialization.Codec;
import java.util.*;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.*;

public final class Doorways extends SavedData {
    private final Map<String, BlockState> blocks;
    private static final SavedDataType<Doorways> TYPE = new SavedDataType<>(Identifier.parse("avarice:doorways"),
            () -> new Doorways(Map.of()), Codec.unboundedMap(Codec.STRING, BlockState.CODEC).xmap(Doorways::new, data -> data.blocks));
    private Doorways(Map<String, BlockState> blocks) { this.blocks = new HashMap<>(blocks); }
    public static Doorways get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }
    public void set(String floor, BlockState block) { blocks.put(floor, block); setDirty(); }
    public BlockState block(String floor, BlockState fallback) { return blocks.getOrDefault(floor, fallback); }
}
