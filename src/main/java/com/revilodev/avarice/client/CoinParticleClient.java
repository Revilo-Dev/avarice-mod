package com.revilodev.avarice.client;

import com.revilodev.avarice.Avarice;
import com.revilodev.avarice.registry.AvariceParticles;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

public final class CoinParticleClient {
    private CoinParticleClient() { }

    public static void register(IEventBus bus) {
        bus.addListener((RegisterParticleProvidersEvent event) -> registerProviders(event));
    }

    public static void registerProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(AvariceParticles.COIN.get(), CoinParticle.Provider::new);
    }
}
