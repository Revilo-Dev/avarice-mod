package com.revilodev.avarice.world;

import com.revilodev.avarice.dungeon.DungeonLocation;
import com.revilodev.avarice.dungeon.DungeonRunSavedData;
import com.revilodev.avarice.registry.AvariceBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public final class AbyssManager {
    private static final int LEGACY_PLATFORM_RADIUS = 12;
    private static final int END_FEATURE_CLEANUP_RADIUS = 16;

    private final MinecraftServer server;
    private final DungeonRunSavedData data;

    public AbyssManager(MinecraftServer server, DungeonRunSavedData data) {
        this.server = server;
        this.data = data;
    }

    public ServerLevel level() {
        return server.getLevel(AvariceDimensions.ABYSS);
    }

    public boolean ensureInitialized() {
        ServerLevel level = level();
        if (level == null) return false;
        level.getChunkAt(AvariceDimensions.ABYSS_SPAWN);
        if (!data.abyssPlatformRemoved()) {
            removeLegacyPlatform(level);
            data.markAbyssPlatformRemoved();
        }
        if (!data.abyssInitialized()) {
            data.markAbyssInitialized();
        }
        if (!data.abyssEnvironmentSanitized()) {
            removeLegacyEndFeatures(level);
            data.markAbyssEnvironmentSanitized();
        }
        if (!data.abyssDoorwayCentered()) {
            if (!doorway(level)) return false;
            data.markAbyssDoorwayCentered();
        }
        repairArrival(level);
        BlockPos archive = AvariceDimensions.ABYSS_SPAWN.offset(-3, 0, -2);
        if (level.isEmptyBlock(archive)) {
            level.setBlock(archive, AvariceBlocks.ARCHIVE.get().defaultBlockState(), Block.UPDATE_ALL);
        }
        BlockPos stash = AvariceDimensions.ABYSS_SPAWN.offset(3, 0, -2);
        if (level.isEmptyBlock(stash)) {
            level.setBlock(stash, AvariceBlocks.STASH.get().defaultBlockState(), Block.UPDATE_ALL);
        }
        return true;
    }

    private boolean doorway(ServerLevel level) {
        try {
            var room = com.revilodev.avarice.room.RoomLibrary.get(server, com.revilodev.avarice.room.RoomType.SPECIAL_ROOM, "abyss-doorway-01");
            var def = room.definition();
            var palette = def.palette().stream().map(state -> state.startsWith("rechiseled:gold_block_smooth")
                    && !net.minecraft.core.registries.BuiltInRegistries.BLOCK.containsKey(net.minecraft.resources.Identifier.parse("rechiseled:gold_block_smooth")) ? "minecraft:gold_block" : state).toList();
            var definition = new com.revilodev.avarice.room.RoomDefinition(def.formatVersion(), def.id(), def.type(), def.width(), def.height(), def.depth(),
                    def.originX(), def.originY(), def.originZ(), palette, def.markers(), def.allowedRotations(), def.tags(), def.selectionWeight(), def.theme(), def.name(), def.variant());
            var snapshot = new com.revilodev.avarice.room.RoomSnapshot(definition, room.blocks());
            var placement = entry(snapshot);
            var blocks = com.revilodev.avarice.room.RoomAssembler.blocks(level, placement);
            if (data.abyssDoorwayBuilt()) removeOldEntry(level, snapshot);
            var oldGateway = AvariceDimensions.ABYSS_GATEWAY.offset(0, 0, -4);
            if (level.getBlockState(oldGateway).is(AvariceBlocks.DUNGEON_GATEWAY.get())) level.setBlock(oldGateway, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            while (!blocks.advance()) { }
            return true;
        } catch (java.io.IOException | IllegalArgumentException | com.mojang.brigadier.exceptions.CommandSyntaxException exception) {
            com.revilodev.avarice.Avarice.LOGGER.error("Could not build dungeon entry special/abyss-doorway-01 at {}", AvariceDimensions.ABYSS_GATEWAY, exception);
            return false;
        }
    }

    public static com.revilodev.avarice.room.RoomPlacement entry(com.revilodev.avarice.room.RoomSnapshot room) {
        return new com.revilodev.avarice.room.RoomPlacement(room,
                AvariceDimensions.ABYSS_GATEWAY.offset(-room.definition().depth() / 2 + 1, -1, -2), com.revilodev.avarice.room.RoomRotation.CLOCKWISE_90);
    }

    private static void removeOldEntry(ServerLevel level, com.revilodev.avarice.room.RoomSnapshot room) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var centered = entry(room);
        var previous = new com.revilodev.avarice.room.RoomPlacement(room, centered.origin().offset(0, 0, -4), centered.rotation());
        var palette = new java.util.ArrayList<net.minecraft.world.level.block.state.BlockState>();
        for (var state : room.definition().palette()) palette.add(net.minecraft.commands.arguments.blocks.BlockStateParser.parseForBlock(
                level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BLOCK), state, false).blockState().rotate(net.minecraft.world.level.block.Rotation.CLOCKWISE_90));
        for (var block : room.blocks()) {
            var pos = previous.at(block.x(), block.y(), block.z());
            var expected = palette.get(block.paletteIndex());
            if (!expected.isAir() && level.getBlockState(pos).equals(expected)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    public boolean teleport(ServerPlayer player) {
        if (!ensureInitialized()) return false;
        return AvariceTeleporter.teleport(player, level(), returnLocation());
    }

    public DungeonLocation returnLocation() {
        return DungeonLocation.at(AvariceDimensions.ABYSS, AvariceDimensions.ABYSS_SPAWN, 180.0F);
    }

    private void removeLegacyPlatform(ServerLevel level) {
        for (int x = -LEGACY_PLATFORM_RADIUS; x <= LEGACY_PLATFORM_RADIUS; x++) {
            for (int z = -LEGACY_PLATFORM_RADIUS; z <= LEGACY_PLATFORM_RADIUS; z++) {
                level.setBlock(new BlockPos(x, AvariceDimensions.PLATFORM_Y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(new BlockPos(x, AvariceDimensions.ABYSS_FLOOR_Y, z), Blocks.BARRIER.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    private void repairArrival(ServerLevel level) {
        BlockPos spawn = AvariceDimensions.ABYSS_SPAWN;
        if (!level.getBlockState(spawn.below()).isAir() && level.getBlockState(spawn).isAir() && level.getBlockState(spawn.above()).isAir()) return;
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                level.setBlock(spawn.below().offset(x, 0, z), Blocks.BARRIER.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(spawn.offset(x, 0, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(spawn.above().offset(x, 0, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    private void removeLegacyEndFeatures(ServerLevel level) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = -END_FEATURE_CLEANUP_RADIUS; x <= END_FEATURE_CLEANUP_RADIUS; x++) {
            for (int z = -END_FEATURE_CLEANUP_RADIUS; z <= END_FEATURE_CLEANUP_RADIUS; z++) {
                for (int y = level.getMinY(); y < level.getMaxY(); y++) {
                    cursor.set(x, y, z);
                    if (level.getBlockState(cursor).is(Blocks.BEDROCK)
                            || level.getBlockState(cursor).is(Blocks.END_PORTAL)
                            || level.getBlockState(cursor).is(Blocks.END_GATEWAY)) {
                        level.setBlock(cursor, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
            }
        }
    }
}
