package com.revilodev.avarice.registry;

import com.revilodev.avarice.Avarice;
import net.minecraft.core.particles.SimpleParticleType;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class AvariceParticles {
    public static final DeferredRegister<net.minecraft.core.particles.ParticleType<?>> PARTICLES =
            DeferredRegister.create(net.minecraft.core.registries.Registries.PARTICLE_TYPE, Avarice.MODID);
    public static final net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.core.particles.ParticleType<?>, SimpleParticleType> COIN =
            PARTICLES.register("coin", () -> new SimpleParticleType(false));
    public static final net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.core.particles.ParticleType<?>, SimpleParticleType> GLITTER =
            PARTICLES.register("glitter", () -> new SimpleParticleType(false));

    private AvariceParticles() { }
}
