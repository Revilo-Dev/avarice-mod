package com.revilodev.avarice.world;

import com.revilodev.avarice.Avarice;
import com.revilodev.avarice.dungeon.DungeonLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

public final class AvariceTeleporter {
    private AvariceTeleporter() { }

    public static boolean teleport(ServerPlayer player, ServerLevel destination, DungeonLocation location) {
        BlockPos feet = findSafe(destination, location.blockPosition());
        if (feet == null) {
            Avarice.LOGGER.warn("No safe teleport position for player={} dimension={} target={}",
                    player.getGameProfile().name(), destination.dimension().identifier(), location.blockPosition());
            return false;
        }
        destination.getChunkAt(feet);
        player.resetFallDistance();
        TeleportTransition transition = new TeleportTransition(
                destination,
                new Vec3(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5),
                Vec3.ZERO,
                location.yaw(),
                location.pitch(),
                TeleportTransition.DO_NOTHING
        );
        boolean moved = player.teleport(transition) != null;
        if (!moved) {
            Avarice.LOGGER.warn("Teleport transition was rejected for player={} dimension={} target={}",
                    player.getGameProfile().name(), destination.dimension().identifier(), feet);
        }
        return moved;
    }

    public static boolean isSafe(ServerLevel level, BlockPos feet) {
        return !level.getBlockState(feet.below()).isAir()
                && level.getBlockState(feet).isAir()
                && level.getBlockState(feet.above()).isAir();
    }

    private static BlockPos findSafe(ServerLevel level, BlockPos target) {
        level.getChunkAt(target);
        if (isSafe(level, target)) return target;
        for (int vertical = -4; vertical <= 8; vertical++) {
            BlockPos levelTarget = target.above(vertical);
            if (isSafe(level, levelTarget)) return levelTarget;
        }
        for (int radius = 1; radius <= 16; radius++) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) != radius) continue;
                    for (int vertical = -4; vertical <= 8; vertical++) {
                        BlockPos candidate = target.offset(x, vertical, z);
                        if (isSafe(level, candidate)) return candidate;
                    }
                }
            }
        }
        return null;
    }
}
