package com.revilodev.avarice.client;

import com.revilodev.avarice.Avarice;
import com.revilodev.avarice.registry.AvariceBlocks;
import com.revilodev.avarice.registry.AvariceItems;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = Avarice.MODID, value = Dist.CLIENT)
public final class DungeonSpaceClient {
    private DungeonSpaceClient() { }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null || minecraft.gameMode == null
                || minecraft.gameMode.getPlayerMode() != GameType.CREATIVE
                || !minecraft.player.getMainHandItem().is(AvariceItems.DUNGEON_SPACE.get())) return;
        var random = RandomSource.createThreadLocalInstance();
        var center = minecraft.player.blockPosition();
        var pos = new BlockPos.MutableBlockPos();
        for (int index = 0; index < 256; index++) {
            pos.set(center.getX() + random.nextInt(32) - random.nextInt(32),
                    center.getY() + random.nextInt(32) - random.nextInt(32),
                    center.getZ() + random.nextInt(32) - random.nextInt(32));
            BlockState state = minecraft.level.getBlockState(pos);
            if (state.is(AvariceBlocks.DUNGEON_SPACE.get())) {
                minecraft.level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK_MARKER, state),
                        pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 0.0D, 0.0D, 0.0D);
            }
        }
    }
}
