package com.revilodev.avarice.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

public final class GlitterParticle extends SingleQuadParticle {
    private GlitterParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
                            SpriteSet sprites, RandomSource random) {
        super(level, x, y, z, xd, yd, zd, sprites.get(random));
        this.setLifetime(6 + random.nextInt(7));
        this.gravity = 0.0F;
        this.friction = 0.82F;
        this.quadSize = 0.07F;
        this.setColor(1F, 0.88F, 0.12F);
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        this.move(this.xd, this.yd, this.zd);
        this.xd *= 0.82D;
        this.yd *= 0.82D;
        this.zd *= 0.82D;
        this.alpha = 1.0F - (float) this.age / this.lifetime;
        if (++this.age >= this.lifetime) remove();
    }

    @Override
    protected SingleQuadParticle.Layer getLayer() { return SingleQuadParticle.Layer.TRANSLUCENT; }

    public static final class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) { this.sprites = sprites; }

        @Override
        public GlitterParticle createParticle(SimpleParticleType options, ClientLevel level, double x, double y, double z,
                                              double xd, double yd, double zd, RandomSource random) {
            return new GlitterParticle(level, x, y, z, xd, yd, zd, sprites, random);
        }
    }
}
