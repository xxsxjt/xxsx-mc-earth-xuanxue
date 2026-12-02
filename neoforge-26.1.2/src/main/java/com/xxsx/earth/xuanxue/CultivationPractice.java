package com.xxsx.earth.xuanxue;

import com.xxsx.earth.xuanxue.particle.XuanhuanParticles;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.phys.Vec3;

public final class CultivationPractice {
   private CultivationPractice() {
   }

   public static boolean perform(ServerLevel level, BlockPos pos, ServerPlayer player, CultivationPractice.Support support, boolean quietOutput) {
      if (!XuanhuanLoreIntegration.knowsCirculation(player)) {
         if (!quietOutput) {
            player.sendSystemMessage(Component.translatable("lore.earth_lore.fail.lore_locked").withStyle(ChatFormatting.RED));
         }

         return false;
      } else {
         CultivationFocus rawSelected = CultivationFocus.byId(ArcanaPower.data(player).getIntOr("earth_arcana.cultivation_focus", 0));
         if (!XuanhuanLoreIntegration.knowsFocus(player, rawSelected)) {
            if (!quietOutput) {
               player.sendSystemMessage(Component.translatable("lore.earth_lore.fail.lore_locked").withStyle(ChatFormatting.RED));
            }

            return false;
         } else if (ArcanaPower.getCultivationLevel(player) <= 0) {
            if (!quietOutput) {
               player.sendSystemMessage(Component.translatable("message.earth_xuanxue.practice.requires_qi_guiding").withStyle(ChatFormatting.RED));
            }

            return false;
         } else {
            long cooldown = ArcanaPower.getQiMeditationCooldownTicks(player, level);
            if (cooldown > 0L) {
               if (!quietOutput && cooldown > 20L) {
                  player.sendSystemMessage(
                     Component.translatable("message.earth_xuanxue.qi_manual.cooldown", (cooldown + 19L) / 20L).withStyle(ChatFormatting.YELLOW)
                  );
               }

               return false;
            } else {
               CultivationFocus focus = ArcanaPower.getCultivationFocus(player);
               ArcanaChunkField.Reading reading = Spirituality.reading(level, pos);
               int focusedQi = Math.min(100, reading.value() + support.fieldBonus());

               double focusScale = switch (focus) {
                  case CIRCULATION -> 1.0;
                  case BODY_TEMPERING -> 0.72;
                  case FETAL_BREATH -> 0.82;
                  case BIGU -> 0.64;
                  case SWORD_HALBERD_ART -> 0.72;
                  case ALCHEMY_ART -> 0.64;
                  case TALISMAN_ART -> 0.82;
                  case ARRAY_ART -> 1.0;
               };
               double processedQi = Math.max(1.0, focusedQi * focusScale * support.efficiency());
               SpellExecutor.CirculationCommit circulation = SpellExecutor.commitCirculation(level, player, reading, processedQi);
               if (!circulation.accepted()) {
                  if (!quietOutput) {
                     player.sendSystemMessage(
                        Component.translatable("message.earth_xuanxue.practice.plan_rejected", circulation.errorCode(), circulation.message())
                           .withStyle(ChatFormatting.YELLOW)
                     );
                  }

                  return false;
               } else {
                  double restored = circulation.manaRestored();
                  int gainedXp = Math.max(2, (int)Math.round((3.0 + focusedQi * 0.12) * support.efficiency()));
                  if (support == CultivationPractice.Support.CUSHION && ArcanaChunkField.isAcupoint(level, pos)) {
                     gainedXp++;
                  }

                  ArcanaPower.ProgressResult progress = ArcanaPower.addCultivationExperience(player, focus, gainedXp);
                  ArcanaPower.startQiMeditationCooldown(player, level);
                  CultivationNetwork.broadcastVisual(player, CultivationVisualAction.MEDITATION);
                  double recoveryScale = support.recoveryScale();

                  EarthHumanCompat.RecoveryReport report = switch (focus) {
                     case BODY_TEMPERING -> {
                        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, support.effectDuration(140), 0, true, false, true));
                        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, support.effectDuration(120), 0, true, false, true));
                        yield EarthHumanCompat.recoverCore(player, (5.5 + restored * 0.08) * recoveryScale, (0.55 + restored * 0.018) * recoveryScale);
                     }
                     case FETAL_BREATH -> {
                        player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, support.effectDuration(140), 0, true, false, true));
                        int airCap = player.getMaxAirSupply() + (int)Math.round(ArcanaPower.getBreathCapacityBonus(player));
                        player.setAirSupply(Math.min(airCap, player.getAirSupply() + (int)Math.round(120.0 * recoveryScale)));
                        yield EarthHumanCompat.recoverBreath(player, (4.0 + restored * 0.06) * recoveryScale, (0.32 + restored * 0.012) * recoveryScale);
                     }
                     case BIGU -> {
                        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, support.effectDuration(80), 0, true, false, true));
                        FoodData food = player.getFoodData();
                        food.setFoodLevel(Math.min(20, food.getFoodLevel() + 1));
                        food.setSaturation(Math.max(food.getSaturationLevel(), Math.min(6.0F, food.getSaturationLevel() + (float)(0.5 * recoveryScale))));
                        yield EarthHumanCompat.recoverCore(player, (4.5 + restored * 0.05) * recoveryScale, (0.2 + restored * 0.008) * recoveryScale);
                     }
                     default -> {
                        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, support.effectDuration(100), 0, true, false, true));
                        yield EarthHumanCompat.recoverCore(player, (3.5 + restored * 0.06) * recoveryScale, (0.3 + restored * 0.012) * recoveryScale);
                     }
                  };
                  if (!quietOutput) {
                     player.sendSystemMessage(
                        Component.translatable("message.earth_xuanxue.practice.used." + support.translationSuffix).withStyle(ChatFormatting.GREEN)
                     );
                     player.sendSystemMessage(
                        Component.translatable(
                              "message.earth_xuanxue.practice.result",
                              Spirituality.gradeName(reading.value()),
                              reading.value(),
                              ArcanaPower.format(restored),
                              progress.gainedXp(),
                              progress.level(),
                              progress.atCap() ? "MAX" : progress.xp() + "/" + progress.xpNeeded(),
                              ArcanaPower.format(report.fatigueReduced()),
                              ArcanaPower.format(report.bodyHealed()),
                              Math.round(support.efficiency() * 100.0)
                           )
                           .withStyle(ChatFormatting.AQUA)
                     );
                  }

                  if (progress.leveledUp()) {
                     player.sendSystemMessage(
                        Component.translatable("message.earth_xuanxue.practice.level_up", Component.translatable(focus.titleKey()), progress.level())
                           .withStyle(ChatFormatting.GOLD)
                     );
                  }

                  XuanhuanJourney.complete(player, XuanhuanJourney.Milestone.PRACTICE);
                  emitPractice(level, pos, focus, support);
                  return true;
               }
            }
         }
      }
   }

   public static void emitFocusChange(ServerLevel level, BlockPos pos, CultivationFocus focus, boolean supported) {
      Vec3 center = Vec3.atCenterOf(pos);
      XuanhuanEffects.groundRing(level, center, supported ? 1.1F : 0.8F);
      XuanhuanEffects.runeCluster(level, center, supported ? 3 : 2, 0.75, focus == CultivationFocus.CIRCULATION || focus == CultivationFocus.FETAL_BREATH);

      level.sendParticles(switch (focus) {
         case CIRCULATION -> (SimpleParticleType)XuanhuanParticles.QI_SPARK.get();
         case BODY_TEMPERING -> (SimpleParticleType)XuanhuanParticles.EMBER_SPARK.get();
         case FETAL_BREATH -> (SimpleParticleType)XuanhuanParticles.SPIRIT_SMOKE.get();
         case BIGU -> (SimpleParticleType)XuanhuanParticles.SPIRIT_LEAF.get();
         case SWORD_HALBERD_ART -> (SimpleParticleType)XuanhuanParticles.QI_SPARK.get();
         case ALCHEMY_ART -> (SimpleParticleType)XuanhuanParticles.ALCHEMY_SMOKE.get();
         case TALISMAN_ART -> (SimpleParticleType)XuanhuanParticles.RUNE_GLYPH_A.get();
         case ARRAY_ART -> (SimpleParticleType)XuanhuanParticles.QI_RING.get();
      }, center.x, center.y + (supported ? 0.55 : 1.05), center.z, supported ? 10 : 6, 0.32, supported ? 0.24 : 0.4, 0.32, 0.02);
   }

   private static void emitPractice(ServerLevel level, BlockPos pos, CultivationFocus focus, CultivationPractice.Support support) {
      boolean supported = support == CultivationPractice.Support.CUSHION;
      Vec3 center = Vec3.atCenterOf(pos);
      XuanhuanEffects.meditationCycle(level, pos, focus, supported);
      switch (focus) {
         case BODY_TEMPERING:
            level.sendParticles(XuanhuanParticles.SPIRIT_FLAME.get(), center.x, center.y + 0.8, center.z, supported ? 10 : 6, 0.3, 0.25, 0.3, 0.015);
            break;
         case FETAL_BREATH:
            level.sendParticles(XuanhuanParticles.SPIRIT_SMOKE.get(), center.x, center.y + 1.1, center.z, supported ? 8 : 5, 0.35, 0.2, 0.35, 0.01);
            break;
         case BIGU:
            XuanhuanEffects.leafFall(level, center.add(0.0, 1.2, 0.0), supported ? 8 : 5, false);
      }
   }

   public static enum Support {
      FREE(0, 0.72, 0.72, "free"),
      CUSHION(16, 1.0, 1.0, "cushion");

      private final int fieldBonus;
      private final double efficiency;
      private final double recoveryScale;
      private final String translationSuffix;

      private Support(int fieldBonus, double efficiency, double recoveryScale, String translationSuffix) {
         this.fieldBonus = fieldBonus;
         this.efficiency = efficiency;
         this.recoveryScale = recoveryScale;
         this.translationSuffix = translationSuffix;
      }

      int fieldBonus() {
         return this.fieldBonus;
      }

      double efficiency() {
         return this.efficiency;
      }

      double recoveryScale() {
         return this.recoveryScale;
      }

      int effectDuration(int baseTicks) {
         return Math.max(20, (int)Math.round(baseTicks * this.recoveryScale));
      }
   }
}
