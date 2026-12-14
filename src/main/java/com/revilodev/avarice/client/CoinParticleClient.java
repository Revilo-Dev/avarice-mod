package com.revilodev.avarice.client;

import com.revilodev.avarice.registry.AvariceParticles;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

@EventBusSubscriber(modid = "avarice", value = Dist.CLIENT)
public final class CoinParticleClient {
    private CoinParticleClient() { }

    @SubscribeEvent
    public static void registerProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(AvariceParticles.COIN.get(), CoinParticle.Provider::new);
        event.registerSpriteSet(AvariceParticles.GLITTER.get(), GlitterParticle.Provider::new);
    }
}
