package com.xxsx.earth.xuanxue;

import com.xxsx.earth.xuanxue.entity.ContractableSpiritBeastEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.golem.AbstractGolem;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import com.xxsx.earth.xuanxue.particle.XuanhuanParticles;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class CultivationSkill {
   private CultivationSkill() {
   }

   public static boolean activate(ServerLevel level, ServerPlayer player) {
      CultivationFocus focus = ArcanaPower.getCultivationFocus(player);
      if (!focus.isUnlocked(player)) {
         player.sendSystemMessage(Component.translatable("message.earth_xuanxue.skill.requires_technique").withStyle(ChatFormatting.RED));
         return false;
      } else {
         long remaining = ArcanaPower.getSkillCooldownTicks(player, level);
         if (remaining > 0L) {
            player.sendSystemMessage(Component.translatable("message.earth_xuanxue.skill.cooldown", (remaining + 19L) / 20L).withStyle(ChatFormatting.YELLOW));
            return false;
         } else {
            double cost = switch (focus) {
               case CIRCULATION, BIGU -> 8.0;
               case FETAL_BREATH -> 10.0;
               case BODY_TEMPERING -> 12.0;
               case SWORD_HALBERD_ART -> 14.0;
               case ALCHEMY_ART -> 12.0;
               case TALISMAN_ART -> 14.0;
               case ARRAY_ART -> 16.0;
            };
            if (!ArcanaPower.trySpendMana(player, cost)) {
               player.sendSystemMessage(Component.translatable("message.earth_xuanxue.skill.no_mana", ArcanaPower.format(cost)).withStyle(ChatFormatting.RED));
               return false;
            } else {
               int levelValue = ArcanaPower.getFocusLevel(player, focus);
               switch (focus) {
                  case CIRCULATION:
                     player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 80 + levelValue * 8, levelValue >= 7 ? 1 : 0, true, false, true));
                     player.heal(2.0F + levelValue * 0.3F);
                     EarthHumanCompat.treatFractureAndCleanseAir(
                        player, 0.45 + levelValue * 0.06, 2.5 + levelValue * 0.45, 18.0 + levelValue * 2.0, 0.0, 6.0 + levelValue * 1.2
                     );
                     applyCirculationSpringPulse(level, player, levelValue);
                     break;
                  case BIGU:
                     player.getFoodData().setFoodLevel(Math.min(20, player.getFoodData().getFoodLevel() + 4 + levelValue / 3));
                     player.getFoodData()
                        .setSaturation(
                           Math.max(
                              player.getFoodData().getSaturationLevel(), Math.min(8.0F, player.getFoodData().getSaturationLevel() + 2.0F + levelValue * 0.25F)
                           )
                        );
                     EarthHumanCompat.treatFractureAndCleanseAir(player, 0.0, 1.2, 20.0, 25.0 + levelValue * 2.0, 14.0 + levelValue * 1.5);
                     applyPureYangPulse(level, player, levelValue);
                     break;
                  case FETAL_BREATH:
                     player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 180 + levelValue * 20, 0, true, false, true));
                     player.setAirSupply(player.getMaxAirSupply() + (int)Math.round(ArcanaPower.getBreathCapacityBonus(player)));
                     EarthHumanCompat.treatFractureAndCleanseAir(player, 0.0, 1.0, 100.0, 0.0, 8.0);
                     applyWindStepDash(level, player, levelValue);
                     break;
                  case BODY_TEMPERING:
                     player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 120 + levelValue * 10, levelValue >= 8 ? 1 : 0, true, false, true));
                     player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 140 + levelValue * 10, levelValue >= 6 ? 1 : 0, true, false, true));
                     applySwordQiAndRockShatter(level, player, levelValue);
                     break;
                  case SWORD_HALBERD_ART:
                     applyStarlightSlash(level, player, levelValue);
                     break;
                  case ALCHEMY_ART:
                     applyAlchemyPurification(level, player, levelValue);
                     break;
                  case TALISMAN_ART:
                     applySpiritShield(level, player, levelValue);
                     break;
                  case ARRAY_ART:
                     applyGatheringWave(level, player, levelValue);
               }

               player.swing(InteractionHand.MAIN_HAND, true);
               ArcanaPower.startSkillCooldown(player, level);
               CultivationNetwork.broadcastVisual(player, visualForFocus(focus));
               XuanhuanEffects.skillBurst(level, player.position(), focus);
               level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.8F, 0.9F + focus.id() * 0.08F);
               player.sendSystemMessage(
                  Component.translatable("message.earth_xuanxue.skill.activated." + focus.path(), ArcanaPower.format(cost)).withStyle(ChatFormatting.AQUA)
               );
               XuanhuanJourney.complete(player, XuanhuanJourney.Milestone.ACTIVE_SKILL);
               return true;
            }
         }
      }
   }

   private static CultivationVisualAction visualForFocus(CultivationFocus focus) {
      return switch (focus) {
         case CIRCULATION -> CultivationVisualAction.CIRCULATION;
         case BIGU -> CultivationVisualAction.BIGU;
         case FETAL_BREATH -> CultivationVisualAction.FETAL_BREATH;
         case BODY_TEMPERING -> CultivationVisualAction.BODY_TEMPERING;
         case SWORD_HALBERD_ART -> CultivationVisualAction.IMPLEMENT_CAST;
         case ALCHEMY_ART, ARRAY_ART -> CultivationVisualAction.RECOVERY;
         case TALISMAN_ART -> CultivationVisualAction.TALISMAN;
      };
   }

   private static void applyStarlightSlash(ServerLevel level, ServerPlayer player, int levelValue) {
      int duration = 120 + levelValue * 10;
      player.addEffect(new MobEffectInstance(MobEffects.STRENGTH, duration, 1, true, false, true));
      player.addEffect(new MobEffectInstance(MobEffects.HASTE, duration, 0, true, false, true));
      Vec3 eye = player.getEyePosition();
      Vec3 look = player.getLookAngle().normalize();
      double reach = 10.0;
      float damage = 9.0F + levelValue * 1.2F;
      AABB sweep = player.getBoundingBox().expandTowards(look.scale(reach)).inflate(1.4);
      Set<UUID> hit = new HashSet<>();

      for (LivingEntity target : level.getEntitiesOfClass(
         LivingEntity.class, sweep, entity -> isValidOffensiveTarget(player, entity)
      )) {
         Vec3 offset = target.getBoundingBox().getCenter().subtract(eye);
         double along = offset.dot(look);
         double perpendicular = offset.subtract(look.scale(along)).lengthSqr();
         if (along >= 0.0 && along <= reach && perpendicular <= 1.8225000000000002 && hit.add(target.getUUID())) {
            target.hurtServer(level, level.damageSources().indirectMagic(player, player), damage);
         }
      }

      for (int step = 1; step <= 12; step++) {
         Vec3 point = eye.add(look.scale(step * reach / 12.0));
         level.sendParticles(ParticleTypes.END_ROD, point.x, point.y, point.z, 2, 0.12, 0.12, 0.12, 0.015);
         level.sendParticles(XuanhuanParticles.QI_SPARK.get(), point.x, point.y, point.z, 1, 0.0, 0.03, 0.0, 0.025);
      }
   }

   private static void applyAlchemyPurification(ServerLevel level, ServerPlayer player, int levelValue) {
      player.removeEffect(MobEffects.POISON);
      player.removeEffect(MobEffects.WITHER);
      player.removeEffect(MobEffects.NAUSEA);
      player.removeEffect(MobEffects.WEAKNESS);
      player.heal(3.0F + levelValue * 0.5F);
      double radius = 2.2;

      for (int i = 0; i < 32; i++) {
         double angle = i * (Math.PI / 16);
         double x = player.getX() + Math.cos(angle) * radius;
         double z = player.getZ() + Math.sin(angle) * radius;
         level.sendParticles(XuanhuanParticles.SPIRIT_FLAME.get(), x, player.getY() + 0.12, z, 1, 0.0, 0.04, 0.0, 0.0);
      }
   }

   private static void applySpiritShield(ServerLevel level, ServerPlayer player, int levelValue) {
      double hearts = 4.0 + levelValue / 2.0;
      int absorptionAmplifier = Math.max(0, (int)Math.round(hearts / 2.0) - 1);
      player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 240, absorptionAmplifier, true, false, true));
      player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 240, 0, true, false, true));
      Vec3 center = player.position().add(0.0, 0.08, 0.0);
      XuanhuanEffects.groundRing(level, center, 1.8F);
      XuanhuanEffects.runeCluster(level, center.add(0.0, 0.65, 0.0), 12, 2.2, true);
      AABB box = player.getBoundingBox().inflate(4.5);

      for (LivingEntity target : level.getEntitiesOfClass(
         LivingEntity.class, box, entity -> entity != player && entity instanceof Enemy && !(entity instanceof ContractableSpiritBeastEntity)
      )) {
         Vec3 away = target.position().subtract(player.position());
         if (away.lengthSqr() > 0.001) {
            Vec3 push = away.normalize().scale(0.9);
            target.push(push.x, 0.28, push.z);
         }
      }
   }

   private static void applyGatheringWave(ServerLevel level, ServerPlayer player, int levelValue) {
      ArcanaChunkField.restoreDepletion(level, player.blockPosition(), 10.0 + levelValue * 1.5);
      double radius = 7.0;
      double manaRestore = 3.0 + levelValue * 0.5;

      for (ServerPlayer ally : level.getEntitiesOfClass(ServerPlayer.class, player.getBoundingBox().inflate(radius))) {
         if (!(ally.distanceToSqr(player) > radius * radius)) {
            ArcanaPower.setCurrentMana(ally, ArcanaPower.getCurrentMana(ally) + manaRestore);
            ArcanaPower.data(ally).putLong("earth_arcana.spirit_array_aura_until", level.getGameTime() + 40L);
         }
      }

      Vec3 center = player.position().add(0.0, 0.12, 0.0);
      level.sendParticles(XuanhuanParticles.QI_RING.get(), center.x, center.y, center.z, 1, 0.0, 0.0, 0.0, 0.0);

      for (int i = 0; i < 20; i++) {
         double angle = i * (Math.PI / 10);
         level.sendParticles(
            XuanhuanParticles.QI_RING.get(), center.x + Math.cos(angle) * radius, center.y, center.z + Math.sin(angle) * radius, 1, 0.0, 0.0, 0.0, 0.0
         );
         level.sendParticles(
            XuanhuanParticles.QI_MOTE.get(), center.x + Math.cos(angle) * radius, center.y + 0.25, center.z + Math.sin(angle) * radius, 1, 0.0, 0.06, 0.0, 0.01
         );
      }
   }

   private static void applyCirculationSpringPulse(ServerLevel level, ServerPlayer player, int levelValue) {
      BlockPos center = player.blockPosition();
      int grown = 0;
      int maxGrow = 4 + levelValue / 2;

      for (BlockPos pos : BlockPos.betweenClosed(center.offset(-4, -1, -4), center.offset(4, 2, 4))) {
         if (grown >= maxGrow) {
            break;
         }

         BlockState state = level.getBlockState(pos);
         if (state.getBlock() instanceof BonemealableBlock bonemealable
            && bonemealable.isValidBonemealTarget(level, pos, state)
            && bonemealable.isBonemealSuccess(level, level.getRandom(), pos, state)) {
            bonemealable.performBonemeal(level, level.getRandom(), pos.immutable(), state);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 4, 0.25, 0.25, 0.25, 0.02);
            grown++;
         }
      }

      AABB box = player.getBoundingBox().inflate(4.5);

      for (LivingEntity target : level.getEntitiesOfClass(
         LivingEntity.class, box, e -> e != player && e instanceof Enemy && !(e instanceof ContractableSpiritBeastEntity)
      )) {
         Vec3 push = target.position().subtract(player.position());
         if (push.lengthSqr() > 0.001) {
            Vec3 dir = push.normalize().scale(0.65);
            target.push(dir.x, 0.25, dir.z);
         }
      }
   }

   public static void applySwordQiAndRockShatter(ServerLevel level, ServerPlayer player, int levelValue) {
      Vec3 eye = player.getEyePosition();
      Vec3 look = player.getLookAngle().normalize();
      float damage = 7.0F + levelValue * 0.8F;
      AABB sweepBox = player.getBoundingBox().expandTowards(look.scale(8.0)).inflate(1.25);

      for (LivingEntity target : level.getEntitiesOfClass(
         LivingEntity.class, sweepBox, e -> isValidOffensiveTarget(player, e)
      )) {
         Vec3 to = target.getBoundingBox().getCenter().subtract(eye);
         double dist = to.length();
         if (dist <= 8.5 && dist > 0.001 && to.normalize().dot(look) >= 0.72) {
            target.hurtServer(level, level.damageSources().playerAttack(player), damage);
            target.push(look.x * 0.55, 0.22, look.z * 0.55);
         }
      }

      for (int step = 1; step <= 7; step++) {
         Vec3 p = eye.add(look.scale(step));
         level.sendParticles(ParticleTypes.SWEEP_ATTACK, p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
         BlockPos hitPos = BlockPos.containing(p);
         if (tryHarvestRockOrOre(level, player, hitPos)) {
            for (BlockPos adj : BlockPos.betweenClosed(hitPos.offset(-1, -1, -1), hitPos.offset(1, 1, 1))) {
               if (!adj.equals(hitPos) && level.getRandom().nextBoolean()) {
                  tryHarvestRockOrOre(level, player, adj.immutable());
               }
            }
            break;
         }
      }

      level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.9F, 1.15F);
   }

   private static void applyWindStepDash(ServerLevel level, ServerPlayer player, int levelValue) {
      Vec3 look = player.getLookAngle().normalize();
      double boost = 1.35 + levelValue * 0.06;
      player.setDeltaMovement(look.x * boost, Math.max(0.42, look.y * 0.85 + 0.32), look.z * boost);
      player.hurtMarked = true;
      player.resetFallDistance();
      player.addEffect(new MobEffectInstance(MobEffects.SPEED, 140 + levelValue * 12, 1, true, false, true));
      level.playSound(null, player.blockPosition(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 0.8F, 1.25F);
   }

   private static void applyPureYangPulse(ServerLevel level, ServerPlayer player, int levelValue) {
      float damage = 5.0F + levelValue * 0.6F;
      AABB box = player.getBoundingBox().inflate(5.0);

      for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != player && (e instanceof Enemy || e instanceof Monster))) {
         target.igniteForSeconds(4 + levelValue / 2);
         target.hurtServer(level, level.damageSources().playerAttack(player), damage);
      }
   }

   public static boolean tryHarvestRockOrOre(ServerLevel level, ServerPlayer player, BlockPos pos) {
      if (!player.isSpectator()
         && player.getAbilities().mayBuild
         && level.mayInteract(player, pos)
         && player.mayUseItemAt(pos, Direction.UP, player.getMainHandItem())) {
         BlockState state = level.getBlockState(pos);
         if (!state.isAir() && !(state.getDestroySpeed(level, pos) < 0.0F) && !(state.getDestroySpeed(level, pos) > 30.0F)) {
            if (!state.is(BlockTags.MINEABLE_WITH_PICKAXE) && !state.is(BlockTags.BASE_STONE_OVERWORLD)) {
               return false;
            } else if (level.getBlockEntity(pos) != null) {
               return false;
            } else {
               List<ItemStack> drops = Block.getDrops(state, level, pos, null, player, player.getMainHandItem());
               if (!level.destroyBlock(pos, false, player)) {
                  return false;
               } else {
                  for (ItemStack drop : drops) {
                     ItemStack copy = drop.copy();
                     if (!player.getInventory().add(copy) && !copy.isEmpty()) {
                        Block.popResource(level, pos, copy);
                     }
                  }

                  return true;
               }
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public static boolean isValidOffensiveTarget(Player caster, LivingEntity target) {
      if (target == null || !target.isAlive() || target.isSpectator() || target == caster) {
         return false;
      }
      if (target instanceof Player || target.isAlliedTo(caster)) {
         return false;
      }
      if (target instanceof AbstractVillager || target instanceof AbstractGolem) {
         return false;
      }
      if (target instanceof ContractableSpiritBeastEntity) {
         return false;
      }
      if (target instanceof TamableAnimal tame && tame.isTame()) {
         return false;
      }
      return true;
   }
}
