package com.revilodev.avarice.client;

import com.revilodev.avarice.network.CoinBurstPayload;
import com.revilodev.avarice.registry.AvariceParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.util.RandomSource;
public final class CoinBurstClient {
    private static long nextPickupSound;
    private CoinBurstClient() { }

    public static void pickedUp() {
        long now = System.nanoTime();
        var player = Minecraft.getInstance().player;
        if (player == null || now < nextPickupSound) return;
        nextPickupSound = now + 100_000_000L;
        player.playSound(net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP, 0.18F,
                0.9F + player.getRandom().nextFloat() * 0.5F);
    }

    public static void apply(CoinBurstPayload payload) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return;
        RandomSource random = RandomSource.create();
        for (int index = 0; index < payload.count(); index++) {
            double spread = 0.3D;
            minecraft.level.addParticle(AvariceParticles.COIN.get(), payload.x() + (random.nextDouble() - 0.5D) * spread,
                    payload.y() + random.nextDouble() * spread,
                    payload.z() + (random.nextDouble() - 0.5D) * spread,
                    (random.nextDouble() - 0.5D) * 0.18D,
                    random.nextDouble() * 0.22D + 0.05D,
                    (random.nextDouble() - 0.5D) * 0.18D);
        }
    }
}
