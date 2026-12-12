package com.latexoutbreak.client.security;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.ColorParticleOption;

/** A soft, slowly swelling puff of goo gas that fades in and out. */
public class GasParticle extends TextureSheetParticle {
    private final float maxAlpha;
    private final float startSize;

    protected GasParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, ColorParticleOption color, SpriteSet sprites) {
        super(level, x, y, z, vx, vy, vz);
        xd = vx;
        yd = vy;
        zd = vz;
        // lift very dark goo a little so it reads as a cloud, not a hole
        rCol = 0.25f + color.getRed() * 0.75f;
        gCol = 0.25f + color.getGreen() * 0.75f;
        bCol = 0.28f + color.getBlue() * 0.72f;
        maxAlpha = color.getAlpha();
        alpha = 0;
        lifetime = 50 + random.nextInt(30);
        startSize = 0.45f + random.nextFloat() * 0.4f;
        quadSize = startSize;
        hasPhysics = false;
        gravity = 0;
        friction = 0.96f;
        roll = oRoll = random.nextFloat() * 6.28f;
        pickSprite(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        float t = (float) age / lifetime;
        alpha = maxAlpha * Math.min(1, Math.min(t * 5, (1 - t) * 3));
        quadSize = startSize * (1 + t * 0.8f);
        oRoll = roll;
        roll += 0.01f;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<ColorParticleOption> {
        @Override
        public Particle createParticle(ColorParticleOption type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
            return new GasParticle(level, x, y, z, vx, vy, vz, type, sprites);
        }
    }
}
