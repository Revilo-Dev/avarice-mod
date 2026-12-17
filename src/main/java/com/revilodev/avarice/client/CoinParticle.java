package com.revilodev.avarice.client;

import com.revilodev.avarice.registry.AvariceParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
public final class CoinParticle extends SingleQuadParticle {
    private CoinParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
                         SpriteSet sprites, RandomSource random) {
        super(level, x, y, z, xd, yd, zd, sprites.get(random));
        this.setLifetime(100 + random.nextInt(20));
        this.gravity = 1.5F;
        this.friction = 0.92F;
        this.quadSize = 0.12F;
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        var player = Minecraft.getInstance().player;
        if (player == null) {
            remove();
            return;
        }
        Vec3 target = player.position().add(0.0D, player.getBbHeight() * 0.65D, 0.0D);
        Vec3 delta = target.subtract(this.x, this.y, this.z);
        double distance = delta.length();
        if (distance < 0.35D) {
            CoinBurstClient.pickedUp();
            remove();
            return;
        }
        double attraction = this.age < 5 ? 0 : Math.max(0, 1 - distance / 12);
        Vec3 pull = delta.normalize().scale(attraction * attraction * 0.18D);
        this.xd = this.xd * this.friction + pull.x;
        this.yd = this.yd * this.friction - 0.04D * this.gravity + pull.y;
        this.zd = this.zd * this.friction + pull.z;
        this.move(this.xd, this.yd, this.zd);
        if (this.onGround) this.yd = 0.18D;
        if ((this.age++ & 1) == 0) {
            this.level.addParticle(AvariceParticles.GLITTER.get(), this.x, this.y, this.z,
                    (this.random.nextDouble() - 0.5D) * 0.02D, 0.01D, (this.random.nextDouble() - 0.5D) * 0.02D);
        }
        if (this.age >= this.lifetime) remove();
    }

    @Override
    protected SingleQuadParticle.Layer getLayer() { return SingleQuadParticle.Layer.OPAQUE;
    }

    public static final class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) { this.sprites = sprites; }

        @Override
        public CoinParticle createParticle(SimpleParticleType options, ClientLevel level, double x, double y, double z,
                                           double xd, double yd, double zd, RandomSource random) {
            return new CoinParticle(level, x, y, z, xd, yd, zd, sprites, random);
        }
    }
}
