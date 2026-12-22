package com.revilodev.avarice.room;

import com.revilodev.avarice.registry.AvariceBlocks;
import com.revilodev.avarice.world.block.RoomEditData;
import java.util.List;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;

public final class DeletionChecks {
    private DeletionChecks() { }
    private static void require(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }
    public static void check(GameTestHelper helper) {
        var level = helper.getLevel();
        var server = level.getServer();
        var origin = helper.absolutePos(net.minecraft.core.BlockPos.ZERO).above();
        var bounds = new Selection(origin, origin.offset(1, 1, 1));
        String name = "delete_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        var definition = new RoomDefinition(1, name, RoomType.MINI_STRUCTURE, 2, 2, 2, 0, 0, 0,
                List.of("minecraft:stone"), List.of(), List.of(RoomRotation.NONE), List.of(), 1).named("test", name, "01");
        var snapshot = new RoomSnapshot(definition, List.of(new RoomBlock(0, 0, 0, 0, "")));
        try {
            new RoomStore(RoomLibrary.root(server)).save(snapshot);
            RoomLibrary.refresh(server);
            require(RoomLibrary.rooms(server).contains(snapshot), "test structure was not loaded");
        } catch (java.io.IOException error) { throw new IllegalStateException(error); }
        for (long index = 0; index < bounds.volume(); index++) level.setBlock(bounds.at(index), Blocks.STONE.defaultBlockState(), 3);
        var controller = origin.offset(3, 0, 0);
        var outside = origin.west();
        level.setBlock(outside, Blocks.GOLD_BLOCK.defaultBlockState(), 3);
        level.setBlock(controller, AvariceBlocks.MINI_CONTROLLER.get().defaultBlockState(), 3);
        var editor = (RoomEditData) level.getBlockEntity(controller);
        editor.setController(new RoomEditData.Controller(definition.theme(), definition.name(), definition.variant(), definition.type(),
                definition.allowedRotations(), 0, 0, 0, List.of(), 1), bounds);
        var player = new ServerPlayer(server, level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "delete-test"),
                net.minecraft.server.level.ClientInformation.createDefault()) {
            @Override public net.minecraft.server.permissions.PermissionSet permissions() { return net.minecraft.server.permissions.PermissionSet.ALL_PERMISSIONS; }
            @Override public void sendSystemMessage(net.minecraft.network.chat.Component message) { }
        };
        player.setPos(controller.getX() + .5, controller.getY(), controller.getZ() + .5);
        try { RoomAuthoring.delete(player, editor); }
        catch (java.io.IOException error) { throw new IllegalStateException(error); }
        helper.runAfterDelay(5, () -> {
            for (long index = 0; index < bounds.volume(); index++) require(level.getBlockState(bounds.at(index)).isAir(), "selected structure block survived deletion");
            require(level.getBlockState(controller).isAir(), "structure controller survived deletion");
            require(level.getBlockState(outside).is(Blocks.GOLD_BLOCK), "deletion changed blocks outside the selected bounds");
            try {
                RoomLibrary.refresh(server);
                require(RoomLibrary.rooms(server).stream().noneMatch(room -> RoomLibrary.key(room).equals(RoomLibrary.key(snapshot))), "deleted structure returned after library refresh");
                var root = RoomLibrary.root(server).toAbsolutePath().normalize();
                var marker = root.resolve(definition.type().id()).resolve(definition.id() + ".deleted").normalize();
                require(marker.startsWith(root), "test cleanup escapes its structure directory");
                java.nio.file.Files.deleteIfExists(marker);
            } catch (java.io.IOException error) { throw new IllegalStateException(error); }
            level.setBlock(outside, Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }
}
