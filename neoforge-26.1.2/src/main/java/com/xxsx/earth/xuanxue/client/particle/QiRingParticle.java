package com.xxsx.earth.xuanxue.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.SingleQuadParticle.FacingCameraMode;
import net.minecraft.client.particle.SingleQuadParticle.Layer;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

public final class QiRingParticle extends SingleQuadParticle {
   private static final FacingCameraMode HORIZONTAL = (rotation, camera, partialTick) -> rotation.rotationX((float) (-Math.PI / 2));
   private final boolean flat;
   private final SpriteSet sprites;
   private final float startSize;
   private final float endSize;
   private final float spinSpeed;
   private final int totalLife;

   private QiRingParticle(
      ClientLevel level,
      double x,
      double y,
      double z,
      SpriteSet sprites,
      float red,
      float green,
      float blue,
      float startSize,
      float endSize,
      int lifetime,
      boolean flat
   ) {
      super(level, x, y, z, sprites.first());
      this.flat = flat;
      this.sprites = sprites;
      this.hasPhysics = false;
      this.gravity = 0.0F;
      this.friction = 1.0F;
      this.totalLife = lifetime;
      this.lifetime = lifetime;
      this.startSize = startSize;
      this.endSize = endSize;
      this.quadSize = startSize;
      this.spinSpeed = (this.random.nextFloat() < 0.5F ? -1.0F : 1.0F) * (0.04F + this.random.nextFloat() * 0.03F);
      this.roll = this.random.nextFloat() * (float) (Math.PI * 2);
      this.setColor(red, green, blue);
      if (flat) {
         this.setSpriteFromAge(sprites);
      }
   }

   @Override
   public FacingCameraMode getFacingCameraMode() {
      return this.flat ? HORIZONTAL : FacingCameraMode.LOOKAT_XYZ;
   }

   @Override
   public Layer getLayer() {
      return Layer.TRANSLUCENT;
   }

   @Override
   public void tick() {
      this.oRoll = this.roll;
      super.tick();
      if (!this.removed) {
         float progress = 1.0F - (float)this.age / this.totalLife;
         float eased = 1.0F - progress * progress;
         this.quadSize = Mth.lerp(eased, this.startSize, this.endSize);
         this.roll = this.roll + this.spinSpeed;
         this.setAlpha(Mth.clamp(progress * 1.15F, 0.0F, 1.0F));
         this.setSpriteFromAge(this.sprites);
      }
   }

   public static ParticleProvider<SimpleParticleType> sealProvider(SpriteSet sprites) {
      return (type, level, x, y, z, xa, ya, za, random) -> new QiRingParticle(level, x, y, z, sprites, 1.0F, 0.86F, 0.58F, 0.22F, 1.35F, 22, true);
   }

   public static ParticleProvider<SimpleParticleType> qiProvider(SpriteSet sprites) {
      return (type, level, x, y, z, xa, ya, za, random) -> new QiRingParticle(level, x, y, z, sprites, 0.52F, 0.97F, 0.94F, 0.26F, 1.55F, 26, true);
   }

   public static ParticleProvider<SimpleParticleType> windProvider(SpriteSet sprites) {
      return (type, level, x, y, z, xa, ya, za, random) -> new QiRingParticle(level, x, y, z, sprites, 0.62F, 0.84F, 1.0F, 0.3F, 1.9F, 18, true);
   }
}
