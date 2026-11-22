package com.reinhardt.hbm.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/**
 * Client half of {@code BlockGeysierDCM.TileEntityDCM}.  The generic rocket
 * contrail intentionally remains stationary; the old DCM geyser instead
 * created one full-size blue contrail every tick with a literal upward motion
 * of four blocks per tick and a 100–119 tick lifetime.
 */
public final class DcmGeyserContrailParticle extends TextureSheetParticle {
    private DcmGeyserContrailParticle(
            ClientLevel level,
            double x,
            double y,
            double z,
            double xSpeed,
            double ySpeed,
            double zSpeed,
            SpriteSet sprites
    ) {
        super(level, x, y, z, xSpeed, ySpeed, zSpeed);
        setSprite(sprites.get(this.random));
        this.xd = xSpeed;
        this.yd = ySpeed;
        this.zd = zSpeed;
        this.quadSize = 1.5F;
        this.lifetime = 100 + this.random.nextInt(20);
        this.rCol = 0xA4 / 255.0F;
        this.gCol = 0xD7 / 255.0F;
        this.bCol = 0xDD / 255.0F;
        this.alpha = 1.0F;
        this.hasPhysics = false;
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        if (++this.age >= this.lifetime) {
            remove();
            return;
        }
        move(this.xd, this.yd, this.zd);
        this.alpha = Mth.clamp(1.0F - this.age / (float) this.lifetime, 0.0F, 1.0F);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static final class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Nullable
        @Override
        public Particle createParticle(
                SimpleParticleType type,
                ClientLevel level,
                double x,
                double y,
                double z,
                double xSpeed,
                double ySpeed,
                double zSpeed
        ) {
            return new DcmGeyserContrailParticle(level, x, y, z, xSpeed, ySpeed, zSpeed, sprites);
        }
    }
}
