package com.xxsx.earth.xuanxue.client;

import com.xxsx.earth.xuanxue.CultivationVisualAction;
import com.xxsx.earth.xuanxue.CultivationVisualPayload;
import com.xxsx.earth.xuanxue.particle.XuanhuanParticles;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

public final class CultivationPlayerAnimations {
   private static final Map<Integer, CultivationPlayerAnimations.ActiveAction> ACTIVE = new HashMap<>();
   private static ClientLevel activeLevel;
   private static int auraTicker;

   private CultivationPlayerAnimations() {
   }

   public static void start(CultivationVisualPayload payload) {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.level != null) {
         ensureLevel(minecraft.level);
         CultivationVisualAction action = CultivationVisualAction.byId(payload.actionId());
         ACTIVE.put(payload.entityId(), new CultivationPlayerAnimations.ActiveAction(action, minecraft.level.getGameTime()));
      }
   }

   public static void tick() {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.level == null) {
         ACTIVE.clear();
         activeLevel = null;
      } else {
         ensureLevel(minecraft.level);
         long now = minecraft.level.getGameTime();
         ACTIVE.entrySet().removeIf(entry -> entry.getValue().isExpired(now));
         if (++auraTicker % 3 == 0) {
            emitAura(minecraft, now);
         }
      }
   }

   private static void emitAura(Minecraft minecraft, long now) {
      if (minecraft.level != null) {
         for (Entry<Integer, CultivationPlayerAnimations.ActiveAction> entry : ACTIVE.entrySet()) {
            Entity entity = minecraft.level.getEntity(entry.getKey());
            if (entity != null) {
               float progress = entry.getValue().progress(now, 0.0F);
               if (!(progress < 0.05F) && !(progress > 0.95F)) {
                  double x = entity.getX() + (minecraft.level.getRandom().nextDouble() - 0.5) * 0.9;
                  double y = entity.getY() + 0.15 + minecraft.level.getRandom().nextDouble() * 1.5;
                  double z = entity.getZ() + (minecraft.level.getRandom().nextDouble() - 0.5) * 0.9;
                  minecraft.level
                     .addParticle(
                        entry.getValue().action() == CultivationVisualAction.BODY_TEMPERING
                           ? XuanhuanParticles.EMBER_SPARK.get()
                           : XuanhuanParticles.QI_MOTE.get(),
                        x,
                        y,
                        z,
                        0.0,
                        0.012,
                        0.0
                     );
               }
            }
         }
      }
   }

   public static void afterSetupAnim(PlayerModel model, AvatarRenderState state) {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.level != null) {
         CultivationPlayerAnimations.ActiveAction active = ACTIVE.get(state.id);
         if (active != null) {
            float progress = active.progress(minecraft.level.getGameTime(), state.partialTick);
            if (!(progress < 0.0F) && !(progress >= 1.0F)) {
               apply(model, active.action(), progress);
            }
         }
      }
   }

   private static float windUp(float progress) {
      return Mth.clamp(progress / 0.25F, 0.0F, 1.0F);
   }

   private static float release(float progress) {
      return Mth.clamp((progress - 0.25F) / 0.45F, 0.0F, 1.0F);
   }

   private static float settle(float progress) {
      return Mth.clamp((progress - 0.7F) / 0.3F, 0.0F, 1.0F);
   }

   private static void apply(PlayerModel model, CultivationVisualAction action, float progress) {
      float pulse = Mth.sin(progress * (float) Math.PI);
      float rise = windUp(progress);
      float cast = release(progress);
      float fade = settle(progress);
      switch (action) {
         case MEDITATION:
            model.rightArm.xRot = Mth.lerp(rise, 0.0F, -0.95F) - pulse * 0.18F + fade * 0.2F;
            model.leftArm.xRot = Mth.lerp(rise, 0.0F, -0.95F) - pulse * 0.18F + fade * 0.2F;
            model.rightArm.yRot = Mth.lerp(rise, 0.0F, -0.34F);
            model.leftArm.yRot = Mth.lerp(rise, 0.0F, 0.34F);
            model.rightArm.zRot = Mth.lerp(rise, 0.0F, 0.18F);
            model.leftArm.zRot = Mth.lerp(rise, 0.0F, -0.18F);
            model.body.xRot += 0.06F * pulse;
            model.head.xRot += 0.1F * pulse;
            model.rightLeg.xRot = -1.3F * rise * (1.0F - fade);
            model.leftLeg.xRot = -1.3F * rise * (1.0F - fade);
            break;
         case RECOVERY:
            model.rightArm.xRot = Mth.lerp(rise, 0.0F, -1.28F) + pulse * 0.16F;
            model.leftArm.xRot = Mth.lerp(rise, 0.0F, -1.28F) + pulse * 0.16F;
            model.rightArm.yRot = -0.42F * rise;
            model.leftArm.yRot = 0.42F * rise;
            model.head.xRot += 0.1F * pulse;
            model.body.xRot -= 0.04F * pulse;
            break;
         case CIRCULATION: {
            float sweep = Mth.lerp(cast, -0.58F, 0.62F);
            model.rightArm.xRot = -1.05F - pulse * 0.42F;
            model.leftArm.xRot = -1.05F - pulse * 0.42F;
            model.rightArm.yRot = sweep;
            model.leftArm.yRot = -sweep;
            model.rightArm.zRot = 0.28F * rise * (1.0F - cast);
            model.leftArm.zRot = -0.28F * rise * (1.0F - cast);
            model.head.yRot = model.head.yRot + Mth.sin(progress * (float) (Math.PI * 2)) * 0.08F;
            break;
         }
         case BODY_TEMPERING:
            float flare = Mth.lerp(cast, 0.72F, 0.36F);
            model.rightArm.xRot = Mth.lerp(rise, 0.0F, -1.18F);
            model.leftArm.xRot = Mth.lerp(rise, 0.0F, -1.18F);
            model.rightArm.zRot = flare - pulse * 0.18F;
            model.leftArm.zRot = -flare + pulse * 0.18F;
            model.body.xRot -= 0.08F * pulse;
            model.rightLeg.xRot = -0.18F * rise;
            model.leftLeg.xRot = 0.18F * rise;
            break;
         case FETAL_BREATH:
            model.rightArm.xRot = Mth.lerp(rise, 0.0F, -0.78F) - pulse * 0.22F;
            model.leftArm.xRot = Mth.lerp(rise, 0.0F, -0.78F) - pulse * 0.22F;
            model.rightArm.yRot = -0.28F * rise;
            model.leftArm.yRot = 0.28F * rise;
            model.head.xRot += 0.16F * pulse;
            model.body.xRot -= 0.05F * pulse;
            break;
         case BIGU:
            model.rightArm.xRot = Mth.lerp(rise, 0.0F, -0.72F);
            model.leftArm.xRot = Mth.lerp(rise, 0.0F, -0.72F);
            model.rightArm.yRot = -0.5F + pulse * 0.08F;
            model.leftArm.yRot = 0.5F - pulse * 0.08F;
            model.body.xRot += 0.04F * pulse;
            model.head.xRot += 0.06F * rise;
            break;
         case TALISMAN:
            float raise = Mth.lerp(cast, -1.65F, -0.55F);
            model.rightArm.xRot = raise - fade * 0.35F;
            model.rightArm.yRot = -0.36F + cast * 0.72F;
            model.rightArm.zRot = 0.18F + pulse * 0.34F;
            model.leftArm.xRot = -0.55F * rise;
            model.leftArm.yRot = 0.34F * rise;
            model.head.xRot -= 0.12F * pulse;
            model.body.yRot += 0.1F * (cast - fade);
            break;
         case IMPLEMENT_CAST: {
            float sweep = Mth.lerp(cast, -0.45F, 0.78F);
            model.rightArm.xRot = Mth.lerp(rise, 0.0F, -1.42F) + cast * 0.48F;
            model.rightArm.yRot = sweep * (1.0F - fade * 0.5F);
            model.rightArm.zRot = 0.28F * pulse;
            model.leftArm.xRot = Mth.lerp(rise, 0.0F, -1.15F) - pulse * 0.15F;
            model.leftArm.yRot = 0.42F * rise * (1.0F - fade * 0.4F);
            model.leftArm.zRot = -0.22F * rise;
            model.body.yRot += 0.14F * (cast - fade);
            model.head.xRot -= 0.08F * pulse;
         }
      }
   }

   private static void ensureLevel(ClientLevel level) {
      if (activeLevel != level) {
         ACTIVE.clear();
         activeLevel = level;
      }
   }

   private record ActiveAction(CultivationVisualAction action, long startTick) {
      boolean isExpired(long now) {
         return now - this.startTick >= this.action.durationTicks();
      }

      float progress(long now, float partialTick) {
         return ((float)now + partialTick - (float)this.startTick) / this.action.durationTicks();
      }
   }
}
