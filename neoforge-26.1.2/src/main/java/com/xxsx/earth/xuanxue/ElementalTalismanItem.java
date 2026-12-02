package com.xxsx.earth.xuanxue;

import com.xxsx.earth.xuanxue.entity.ContractableSpiritBeastEntity;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class ElementalTalismanItem extends GuidedXuanhuanItem {
   private final ElementalTalismanItem.Kind kind;

   public ElementalTalismanItem(Properties properties, String hintKey, ElementalTalismanItem.Kind kind) {
      super(properties, hintKey);
      this.kind = kind;
   }

   public ElementalTalismanItem.Kind kind() {
      return this.kind;
   }

   @Override
   public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
      super.appendHoverText(stack, context, display, lines, flag);
      TalismanComponent charge = TalismanComponent.read(stack);
      lines.accept(
         Component.translatable("tooltip.earth_xuanxue.basic_talisman.charge", ArcanaPower.format(charge.chargeAeu()), ArcanaPower.format(24.0))
            .withStyle(ChatFormatting.AQUA)
      );
   }

   @Override
   public InteractionResult use(Level level, Player player, InteractionHand hand) {
      if (level.isClientSide()) {
         return InteractionResult.SUCCESS;
      } else if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
         ItemStack stack = player.getItemInHand(hand);
         if ((this.kind == ElementalTalismanItem.Kind.FIRE || this.kind == ElementalTalismanItem.Kind.SEAL)
            && XuanhuanLoreIntegration.isHardLocked(serverPlayer, this)) {
            player.sendSystemMessage(Component.translatable("lore.earth_lore.fail.lore_locked").withStyle(ChatFormatting.RED));
            return InteractionResult.SUCCESS_SERVER;
         } else {
            if (!TalismanComponent.isSealed(stack)) {
               TalismanComponent.drawn(stack);
            }

            TalismanComponent charge = TalismanComponent.read(stack);
            if (!TalismanCharge.isCharged(charge.chargeAeu())) {
               player.sendSystemMessage(
                  Component.translatable(
                        "message.earth_xuanxue.talisman.plan_rejected",
                        "talisman_empty",
                        "talisman carries no sealed field charge",
                        ArcanaPower.format(this.kind.manaCost()),
                        ArcanaPower.format(ArcanaPower.getCurrentMana(player)),
                        ArcanaPower.format(ArcanaPower.getMaxMana(player))
                     )
                     .withStyle(ChatFormatting.YELLOW)
               );
               return InteractionResult.SUCCESS_SERVER;
            } else if (!ArcanaPower.canSpendMana(player, this.kind.manaCost())) {
               player.sendSystemMessage(
                  Component.translatable(
                        "message.earth_xuanxue.talisman.mana_low",
                        ArcanaPower.format(this.kind.manaCost()),
                        ArcanaPower.format(ArcanaPower.getCurrentMana(player)),
                        ArcanaPower.format(ArcanaPower.getMaxMana(player))
                     )
                     .withStyle(ChatFormatting.YELLOW)
               );
               return InteractionResult.SUCCESS_SERVER;
            } else {
               double power = TechniqueBonusPolicy.talismanPowerMultiplier(serverPlayer);

               boolean applied = switch (this.kind) {
                  case FIRE -> triggerFire(serverLevel, serverPlayer, power);
                  case WIND -> triggerWind(serverLevel, serverPlayer, power);
                  case SEAL -> triggerSeal(serverLevel, serverPlayer, power);
               };
               if (!applied) {
                  return InteractionResult.SUCCESS_SERVER;
               } else {
                  ArcanaPower.trySpendMana(player, this.kind.manaCost());
                  if (!player.getAbilities().instabuild) {
                     stack.shrink(1);
                  }

                  int cooldown = Math.max(1, (int)Math.round(100.0 * TechniqueBonusPolicy.talismanCooldownMultiplier(serverPlayer)));
                  serverPlayer.getCooldowns().addCooldown(this.getDefaultInstance(), cooldown);
                  XuanhuanAdvancements.grant(serverPlayer, "inscribe_talisman");
                  player.swing(hand, true);
                  XuanhuanJourney.complete(serverPlayer, XuanhuanJourney.Milestone.ARTIFACT_USE);
                  CultivationNetwork.broadcastVisual(serverPlayer, CultivationVisualAction.TALISMAN);
                  XuanhuanEffects.talismanActivation(serverLevel, player.position());
                  player.sendSystemMessage(
                     Component.translatable(
                           "message.earth_xuanxue.talisman.used",
                           ArcanaPower.format(this.kind.manaCost()),
                           ArcanaPower.format(ArcanaPower.getCurrentMana(player)),
                           ArcanaPower.format(ArcanaPower.getMaxMana(player))
                        )
                        .withStyle(ChatFormatting.GOLD)
                  );
                  return InteractionResult.SUCCESS_SERVER;
               }
            }
         }
      } else {
         return InteractionResult.SUCCESS_SERVER;
      }
   }

   private static boolean triggerFire(ServerLevel level, ServerPlayer player, double power) {
      Vec3 look = player.getLookAngle().normalize();
      SmallFireball fireball = new SmallFireball(level, player, look);
      fireball.setPos(player.getX() + look.x * 0.8, player.getEyeY() - 0.1 + look.y * 0.8, player.getZ() + look.z * 0.8);
      level.addFreshEntity(fireball);
      Vec3 strikePos = player.getEyePosition().add(look.scale(6.0));
      AABB box = new AABB(BlockPos.containing(strikePos)).inflate(4.5);
      List<LivingEntity> targets = level.getEntitiesOfClass(
         LivingEntity.class, box, e -> e != player && e.isAlive() && !e.isSpectator() && !(e instanceof ContractableSpiritBeastEntity)
      );
      if (!targets.isEmpty()) {
         LivingEntity mainTarget = targets.getFirst();
         LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
         if (bolt != null) {
            bolt.setPos(mainTarget.getX(), mainTarget.getY(), mainTarget.getZ());
            bolt.setCause(player);
            bolt.setVisualOnly(true);
            level.addFreshEntity(bolt);
         }

         for (LivingEntity target : targets) {
            target.igniteForSeconds((float)(6.0 * power));
            target.hurtServer(level, level.damageSources().playerAttack(player), (float)(8.5 * power));
            Vec3 away = target.position().subtract(player.position());
            if (away.lengthSqr() > 0.001) {
               Vec3 push = away.normalize().scale(0.25 * power);
               target.push(push.x, 0.12 * power, push.z);
            }
         }
      }

      level.playSound(null, player.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.8F, 1.1F);
      return true;
   }

   private static boolean triggerWind(ServerLevel level, ServerPlayer player, double power) {
      Vec3 look = player.getLookAngle();
      Vec3 horizontal = new Vec3(look.x, 0.0, look.z);
      if (horizontal.lengthSqr() < 1.0E-4) {
         horizontal = Vec3.directionFromRotation(0.0F, player.getYRot());
      }

      Vec3 dir = horizontal.normalize();
      Vec3 best = null;

      for (int step = (int)Math.round(8.0 * power); step >= 1; step--) {
         Vec3 candidate = player.position().add(dir.scale(step));
         BlockPos feet = BlockPos.containing(candidate);
         if (level.noCollision(player, player.getBoundingBox().move(dir.scale(step))) && level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()) {
            best = candidate;
            break;
         }
      }

      if (best == null) {
         Vec3 boost = look.normalize().scale(1.65 * power);
         player.setDeltaMovement(boost.x, Math.max(0.55, boost.y * 0.9 + 0.35), boost.z);
         player.hurtMarked = true;
         player.resetFallDistance();
         player.addEffect(new MobEffectInstance(MobEffects.SPEED, scaledTicks(160, power), 1, true, false, true));
         player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, scaledTicks(100, power), 0, true, false, true));
         EarthHumanCompat.treatFractureAndCleanseAir(player, 0.0, 0.0, 60.0, 0.0, 8.0);
         level.playSound(null, player.blockPosition(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 0.8F, 1.2F);
         return true;
      } else {
         player.teleportTo(best.x, best.y, best.z);
         player.fallDistance = 0.0;
         player.addEffect(new MobEffectInstance(MobEffects.SPEED, scaledTicks(160, power), 1, true, false, true));
         player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, scaledTicks(80, power), 0, true, false, true));
         EarthHumanCompat.treatFractureAndCleanseAir(player, 0.0, 0.0, 60.0, 0.0, 8.0);
         level.playSound(null, BlockPos.containing(best), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 0.8F, 1.2F);
         return true;
      }
   }

   private static boolean triggerSeal(ServerLevel level, ServerPlayer player, double power) {
      Vec3 eye = player.getEyePosition();
      Vec3 look = player.getLookAngle().normalize();
      AABB searchBox = player.getBoundingBox().expandTowards(look.scale(12.0)).inflate(2.0);
      List<LivingEntity> candidates = level.getEntitiesOfClass(
         LivingEntity.class, searchBox, ex -> ex != player && ex.isAlive() && !ex.isSpectator() && !(ex instanceof ContractableSpiritBeastEntity)
      );
      LivingEntity target = candidates.stream().filter(ex -> {
         Vec3 toEntity = ex.getBoundingBox().getCenter().subtract(eye);
         double dist = toEntity.length();
         return dist <= 12.5 && dist > 0.001 && toEntity.normalize().dot(look) >= 0.75;
      }).min(Comparator.comparingDouble(ex -> ex.distanceToSqr(player))).orElse(null);
      AABB areaBox = player.getBoundingBox().inflate(6.0);
      List<LivingEntity> areaTargets = level.getEntitiesOfClass(
         LivingEntity.class, areaBox, ex -> ex != player && ex.isAlive() && !ex.isSpectator() && !(ex instanceof ContractableSpiritBeastEntity)
      );
      if (target != null && !areaTargets.contains(target)) {
         areaTargets.add(target);
      }

      for (LivingEntity e : areaTargets) {
         e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, scaledTicks(200, power), 4, false, true, true));
         e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, scaledTicks(200, power), 1, false, true, true));
         e.hurtServer(level, level.damageSources().playerAttack(player), (float)(6.0 * power));
         Vec3 away = e.position().subtract(player.position());
         if (away.lengthSqr() > 0.001) {
            Vec3 push = away.normalize().scale(0.35 * power);
            e.push(push.x, 0.15 * power, push.z);
         }
      }

      player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, scaledTicks(240, power), 1, true, false, true));
      player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, scaledTicks(240, power), Math.max(2, (int)Math.round(2.0 * power)), true, false, true));
      level.playSound(null, player.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.8F, 0.8F);
      return true;
   }

   private static int scaledTicks(int ticks, double multiplier) {
      return Math.max(1, (int)Math.round(ticks * multiplier));
   }

   public static enum Kind {
      FIRE("fire_talisman", 2.0),
      WIND("wind_talisman", 1.0),
      SEAL("seal_talisman", 3.0);

      private final String id;
      private final double manaCost;

      private Kind(String id, double manaCost) {
         this.id = id;
         this.manaCost = manaCost;
      }

      public String id() {
         return this.id;
      }

      public double manaCost() {
         return this.manaCost;
      }
   }
}
