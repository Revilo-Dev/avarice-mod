package com.revilodev.avarice.currency;

import com.revilodev.avarice.network.CoinBurstPayload;
import com.revilodev.avarice.network.Network;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

public final class CoinEffects {
    private CoinEffects() { }

    public static void burst(ServerPlayer player, BlockPos pos, int value) {
        Network.sendCoinBurst(player, new CoinBurstPayload(pos.getX() + 0.5D, pos.getY() + 0.7D,
                pos.getZ() + 0.5D, CoinRewards.visualCount(value)));
    }
}
