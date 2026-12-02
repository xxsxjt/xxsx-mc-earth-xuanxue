package com.xxsx.earth.xuanxue.entity;

import com.xxsx.earth.xuanxue.TalismanComponent;
import com.xxsx.earth.xuanxue.XuanhuanEarth;
import com.xxsx.earth.xuanxue.XuanhuanEffects;
import com.xxsx.earth.xuanxue.XuanhuanLoreIntegration;
import com.xxsx.earth.xuanxue.particle.XuanhuanParticles;
import java.util.Objects;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.LookAtTradingPlayerGoal;
import net.minecraft.world.entity.ai.goal.TradeWithPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class CultivationSettlerEntity extends AbstractVillager {
   private static final EntityDataAccessor<Integer> DATA_ROLE = SynchedEntityData.defineId(CultivationSettlerEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> DATA_COMBAT_POSE = SynchedEntityData.defineId(CultivationSettlerEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> DATA_ELEMENT = SynchedEntityData.defineId(CultivationSettlerEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> DATA_WEAPON = SynchedEntityData.defineId(CultivationSettlerEntity.class, EntityDataSerializers.INT);
   public static final int POSE_IDLE = 0;
   public static final int POSE_MELEE = 1;
   public static final int POSE_CAST = 2;
   public static final int POSE_BURST = 3;
   public static final int POSE_MEDITATE = 4;
   public static final int POSE_DRINK_PILL = 5;
   public static final int PILL_RECOVERY_COOLDOWN = 220;
   public static final int SPELL_RECOVERY_COOLDOWN = 170;
   private @Nullable LivingEntity combatTarget;
   private int aggroTicks;
   private int attackCooldown;
   private int specialCooldown;
   private int evadeCooldown;
   private int poseTicks;
   private int pillCooldown;
   private int recoverySpellCooldown;
   private int meditateTicks;
   private int idleRoutineCooldown = 90;
   private boolean initializedTraits;
   private boolean roleExplicitlyAssigned;
   private boolean elderSecondWindUsed;

   public static boolean isValidCombatTarget(@Nullable LivingEntity entity) {
      return entity != null && entity.isAlive() && !(entity instanceof CultivationSettlerEntity)
         ? !(entity instanceof Player player && (player.isCreative() || player.isSpectator()))
         : false;
   }

   public CultivationSettlerEntity(EntityType<? extends CultivationSettlerEntity> type, Level level) {
      super(type, level);
   }

   public static Builder createAttributes() {
      return Mob.createMobAttributes()
         .add(Attributes.MAX_HEALTH, 36.0)
         .add(Attributes.MOVEMENT_SPEED, 0.31)
         .add(Attributes.FOLLOW_RANGE, 28.0)
         .add(Attributes.ATTACK_DAMAGE, 6.0)
         .add(Attributes.ARMOR, 4.0)
         .add(Attributes.STEP_HEIGHT, 1.1);
   }

   private void ensureRandomizedTraits() {
      if (!this.initializedTraits && !this.level().isClientSide()) {
         this.initializedTraits = true;
         if (!this.roleExplicitlyAssigned && this.getRole() == CultivationSettlerEntity.Role.WANDERING_MERCHANT && this.tickCount <= 2) {
            int roll = this.random.nextInt(100);
            if (roll < 28) {
               this.setRole(CultivationSettlerEntity.Role.OUTER_DISCIPLE);
            } else if (roll < 42) {
               this.setRole(CultivationSettlerEntity.Role.SECT_ELDER);
            } else if (roll < 62) {
               this.setRole(CultivationSettlerEntity.Role.SECT_STEWARD);
            } else if (roll < 80) {
               this.setRole(CultivationSettlerEntity.Role.SPIRIT_SPRING_KEEPER);
            }
         }

         this.setElementAffinity(CultivationSettlerEntity.ElementAffinity.randomForRole(this.getRole(), this.random));
         this.setWeaponStyle(CultivationSettlerEntity.WeaponStyle.randomForRole(this.getRole(), this.random));
         this.applyRoleAttributes(false);
      }
   }

   public void applyRoleAttributes(boolean refillHealth) {
      CultivationSettlerEntity.Role role = this.getRole();
      this.setAttr(Attributes.MAX_HEALTH, role.maxHealth());
      this.setAttr(Attributes.ARMOR, role.armor());
      this.setAttr(Attributes.ATTACK_DAMAGE, role.attackDamage());
      this.setAttr(Attributes.MOVEMENT_SPEED, role.moveSpeed());
      this.setAttr(Attributes.KNOCKBACK_RESISTANCE, role.knockbackResistance());
      if (refillHealth) {
         this.setHealth((float)role.maxHealth());
      } else if (this.getHealth() > this.getMaxHealth()) {
         this.setHealth(this.getMaxHealth());
      }
   }

   private void setAttr(Holder<Attribute> attr, double val) {
      AttributeInstance inst = this.getAttribute(attr);
      if (inst != null) {
         inst.setBaseValue(val);
      }
   }

   @Override
   public void aiStep() {
      super.aiStep();
      if (!this.level().isClientSide() && !this.initializedTraits) {
         this.ensureRandomizedTraits();
      }

      if (this.attackCooldown > 0) {
         this.attackCooldown--;
      }

      if (this.specialCooldown > 0) {
         this.specialCooldown--;
      }

      if (this.evadeCooldown > 0) {
         this.evadeCooldown--;
      }

      if (this.pillCooldown > 0) {
         this.pillCooldown--;
      }

      if (this.recoverySpellCooldown > 0) {
         this.recoverySpellCooldown--;
      }

      if (this.aggroTicks > 0) {
         this.aggroTicks--;
      }

      if (this.poseTicks > 0) {
         this.poseTicks--;
         if (this.poseTicks == 0 && this.meditateTicks <= 0 && !this.level().isClientSide()) {
            this.setCombatPose(0);
         }
      }

      if (this.level() instanceof ServerLevel serverLevel) {
         if (this.combatTarget != null && !isValidCombatTarget(this.combatTarget)) {
            this.combatTarget = null;
            this.aggroTicks = 0;
         }

         if (this.combatTarget == null) {
            double scanRange = this.getRole() == CultivationSettlerEntity.Role.SECT_ELDER ? 16.0 : 11.0;
            Monster nearbyMonster = serverLevel.getEntitiesOfClass(
                  Monster.class,
                  this.getBoundingBox().inflate(scanRange),
                  m -> isValidCombatTarget(m) && (m.getTarget() == this || this.getRole().proactivelyGuards())
               )
               .stream()
               .findFirst()
               .orElse(null);
            if (nearbyMonster != null) {
               this.combatTarget = nearbyMonster;
               this.aggroTicks = 280;
               this.meditateTicks = 0;
            }
         }

         if (this.combatTarget != null && isValidCombatTarget(this.combatTarget) && this.aggroTicks > 0 && this.distanceToSqr(this.combatTarget) < 784.0) {
            this.meditateTicks = 0;
            this.tickCultivatorCombat(serverLevel, this.combatTarget);
         } else {
            if (this.combatTarget != null || this.aggroTicks > 0) {
               this.combatTarget = null;
               this.aggroTicks = 0;
               if (this.getCombatPose() != 4 && this.getCombatPose() != 5) {
                  this.setCombatPose(0);
                  this.poseTicks = 0;
               }

               this.idleRoutineCooldown = Math.min(this.idleRoutineCooldown, 24);
            }

            this.tickOutOfCombatRecoveryAndLife(serverLevel);
         }
      }
   }

   private void tickCultivatorCombat(ServerLevel serverLevel, LivingEntity target) {
      this.getLookControl().setLookAt(target, 32.0F, 32.0F);
      CultivationSettlerEntity.Role role = this.getRole();
      CultivationSettlerEntity.WeaponStyle weapon = this.getWeaponStyle();
      CultivationSettlerEntity.ElementAffinity elem = this.getElementAffinity();
      double distSqr = this.distanceToSqr(target);
      double meleeRange = weapon.meleeReach();
      double idealDist = weapon == CultivationSettlerEntity.WeaponStyle.DAOIST_STAFF
         ? 7.5
         : (role == CultivationSettlerEntity.Role.SECT_ELDER ? 5.0 : meleeRange - 0.6);
      if (distSqr > (idealDist + 1.5) * (idealDist + 1.5)) {
         this.getNavigation().moveTo(target, role == CultivationSettlerEntity.Role.SECT_ELDER ? 1.15 : 0.96);
         if (this.horizontalCollision && this.onGround()) {
            this.getJumpControl().jump();
         }
      } else if (weapon == CultivationSettlerEntity.WeaponStyle.DAOIST_STAFF && distSqr < 14.0 && this.evadeCooldown <= 0) {
         this.performSpiritStep(serverLevel, target, false);
      } else {
         this.getNavigation().stop();
      }

      if (role == CultivationSettlerEntity.Role.SECT_ELDER && !this.elderSecondWindUsed && this.getHealth() <= this.getMaxHealth() * 0.5F) {
         this.elderSecondWindUsed = true;
         this.heal(this.getMaxHealth() * 0.25F);
         this.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 140, 1, true, false, true));
         this.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 160, 1, true, false, true));
         this.setCombatPose(3);
         this.poseTicks = 22;
         XuanhuanEffects.groundRing(serverLevel, this.position(), 1.6F);
         serverLevel.sendParticles(elem.particle(), this.getX(), this.getY() + 1.1, this.getZ(), 24, 0.8, 0.6, 0.8, 0.08);
         this.playSound(SoundEvents.BEACON_ACTIVATE, 1.1F, 1.25F);
      }

      if (this.specialCooldown > 0 || !(distSqr <= 324.0) || !this.performRoleSignatureArt(serverLevel, target, role, elem)) {
         if (this.attackCooldown <= 0) {
            if (distSqr <= meleeRange * meleeRange) {
               this.performWeaponStrike(serverLevel, target, role, weapon, elem);
            } else if (distSqr <= 324.0) {
               this.performElementalSpell(serverLevel, target, role, weapon, elem);
            }
         }
      }
   }

   private void performWeaponStrike(
      ServerLevel level,
      LivingEntity target,
      CultivationSettlerEntity.Role role,
      CultivationSettlerEntity.WeaponStyle weapon,
      CultivationSettlerEntity.ElementAffinity elem
   ) {
      this.swing(InteractionHand.MAIN_HAND);
      this.setCombatPose(1);
      this.poseTicks = 13;
      float dmg = (float)role.attackDamage() * weapon.meleeDamageMul();
      target.hurtServer(level, level.damageSources().mobAttack(this), dmg);
      elem.applyOnHitEffect(level, this, target, role == CultivationSettlerEntity.Role.SECT_ELDER ? 1 : 0);
      if (weapon == CultivationSettlerEntity.WeaponStyle.IRON_FAN) {
         Vec3 push = target.position().subtract(this.position());
         double len = Math.max(0.05, push.horizontalDistance());
         target.push(push.x / len * 0.55, 0.22, push.z / len * 0.55);
         target.hurtMarked = true;
         level.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY(0.5), target.getZ(), 2, 0.25, 0.1, 0.25, 0.0);
      } else if (weapon == CultivationSettlerEntity.WeaponStyle.JADE_SPEAR) {
         level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.55), target.getZ(), 10, 0.25, 0.25, 0.25, 0.1);
      } else {
         level.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY(0.5), target.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
      }

      level.sendParticles(elem.particle(), target.getX(), target.getY(0.5), target.getZ(), 6, 0.25, 0.25, 0.25, 0.05);
      this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.9F, weapon == CultivationSettlerEntity.WeaponStyle.JADE_SPEAR ? 1.35F : 1.05F);
      this.attackCooldown = Math.max(14, role.baseAttackCooldown() - weapon.meleeHasteBonus());
   }

   private void performElementalSpell(
      ServerLevel level,
      LivingEntity target,
      CultivationSettlerEntity.Role role,
      CultivationSettlerEntity.WeaponStyle weapon,
      CultivationSettlerEntity.ElementAffinity elem
   ) {
      this.swing(InteractionHand.MAIN_HAND);
      this.setCombatPose(2);
      this.poseTicks = 18;
      Vec3 start = this.position().add(0.0, this.getBbHeight() * 0.68, 0.0);
      Vec3 end = target.position().add(0.0, target.getBbHeight() * 0.52, 0.0);
      spawnSpellBeam(level, start, end, elem.particle(), elem.secondaryParticle());
      float spellDmg = role.spellDamage() * weapon.spellDamageMul();
      if (!target.isBlocking() || role == CultivationSettlerEntity.Role.SECT_ELDER) {
         target.hurtServer(level, level.damageSources().indirectMagic(this, this), spellDmg);
         elem.applyOnHitEffect(level, this, target, role == CultivationSettlerEntity.Role.SECT_ELDER ? 1 : 0);
      }

      this.playSound(elem.castSound(), 0.95F, 1.15F);
      this.attackCooldown = Math.max(20, role.baseCastCooldown() - weapon.castHasteBonus());
   }

   private boolean performRoleSignatureArt(
      ServerLevel level, LivingEntity target, CultivationSettlerEntity.Role role, CultivationSettlerEntity.ElementAffinity elem
   ) {
      switch (role) {
         case WANDERING_MERCHANT:
            if (this.distanceToSqr(target) < 20.0) {
               this.performSpiritStep(level, target, false);
               target.hurtServer(level, level.damageSources().indirectMagic(this, this), 4.5F);
               elem.applyOnHitEffect(level, this, target, 0);
               this.specialCooldown = 85;
               this.attackCooldown = 22;
               return true;
            }

            return false;
         case SPIRIT_SPRING_KEEPER:
            if (!(this.getHealth() < this.getMaxHealth() * 0.85F) && !(this.random.nextFloat() < 0.45F)) {
               return false;
            }

            this.setCombatPose(3);
            this.poseTicks = 20;

            for (CultivationSettlerEntity ally : level.getEntitiesOfClass(CultivationSettlerEntity.class, this.getBoundingBox().inflate(10.0))) {
               if (ally.isAlive()) {
                  ally.heal(5.0F);
                  ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 80, 0, true, false, true));
                  level.sendParticles(ParticleTypes.HAPPY_VILLAGER, ally.getX(), ally.getY() + 1.2, ally.getZ(), 6, 0.35, 0.35, 0.35, 0.03);
               }
            }

            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 70, 1));
            XuanhuanEffects.groundRing(level, this.position(), 1.1F);
            this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.4F);
            this.specialCooldown = 120;
            this.attackCooldown = 24;
            return true;
         case SECT_STEWARD:
            this.setCombatPose(2);
            this.poseTicks = 20;
            Vec3 start = this.position().add(0.0, 1.25, 0.0);
            Vec3 baseDir = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0).subtract(start);
            double len = Math.max(0.1, baseDir.length());
            Vec3 norm = baseDir.scale(1.0 / len);

            for (int i = -1; i <= 1; i++) {
               Vec3 rotated = norm.yRot(i * 0.16F);
               spawnSpellBeam(level, start, start.add(rotated.scale(Math.min(12.0, len + 2.0))), elem.particle(), elem.secondaryParticle());
            }

            target.hurtServer(level, level.damageSources().indirectMagic(this, this), 6.5F);
            elem.applyOnHitEffect(level, this, target, 0);
            this.playSound(SoundEvents.TRIDENT_THROW.value(), 0.95F, 1.25F);
            this.specialCooldown = 95;
            this.attackCooldown = 26;
            return true;
         case OUTER_DISCIPLE:
            double d2 = this.distanceToSqr(target);
            if (d2 >= 16.0 && d2 <= 81.0) {
               this.performSpiritStep(level, target, true);
               this.specialCooldown = 80;
               this.attackCooldown = 14;
               return true;
            }

            return false;
         case SECT_ELDER:
            this.setCombatPose(3);
            this.poseTicks = 24;
            if (this.random.nextBoolean()) {
               int count = 2 + this.random.nextInt(2);

               for (int i = 0; i < count; i++) {
                  double angle = (Math.PI * 2) * i / count + this.random.nextDouble() * 0.4;
                  Vec3 spawn = this.position().add(Math.cos(angle) * 1.4, 1.9 + i % 2 * 0.35, Math.sin(angle) * 1.4);
                  Vec3 dir = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0).subtract(spawn);
                  Vec3 initVel = dir.lengthSqr() > 0.01 ? dir.normalize().scale(0.65) : new Vec3(0.0, 0.2, 0.65);
                  AstralFlyingSwordEntity.summon(level, this, target, spawn, initVel, 4.5F, false, 6 + i * 3);
               }

               XuanhuanEffects.groundRing(level, this.position(), 1.25F);
               this.playSound(SoundEvents.ENCHANTMENT_TABLE_USE, 1.1F, 1.35F);
               this.specialCooldown = 115;
            } else {
               Vec3 center = target.position();
               XuanhuanEffects.groundRing(level, center, 1.4F);
               level.sendParticles(elem.particle(), center.x, center.y + 0.5, center.z, 26, 1.4, 0.7, 1.4, 0.08);
               level.sendParticles(elem.secondaryParticle(), center.x, center.y + 1.0, center.z, 16, 1.1, 0.9, 1.1, 0.05);
               AABB box = new AABB(center.x - 3.6, center.y - 1.5, center.z - 3.6, center.x + 3.6, center.y + 3.0, center.z + 3.6);

               for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != this && isValidCombatTarget(e))) {
                  victim.hurtServer(level, level.damageSources().indirectMagic(this, this), 8.5F);
                  elem.applyOnHitEffect(level, this, victim, 1);
               }

               this.playSound(elem.castSound(), 1.25F, 0.85F);
               this.specialCooldown = 105;
            }

            this.attackCooldown = 24;
            return true;
         default:
            return false;
      }
   }

   private void performSpiritStep(ServerLevel level, LivingEntity target, boolean towardTarget) {
      Vec3 diff = target.position().subtract(this.position());
      double horiz = Math.max(0.05, diff.horizontalDistance());
      double sign = towardTarget ? 1.0 : -1.0;
      double speed = towardTarget ? 0.78 : 0.65;
      level.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 0.6, this.getZ(), 10, 0.35, 0.35, 0.35, 0.04);
      this.setDeltaMovement(diff.x / horiz * sign * speed, 0.32, diff.z / horiz * sign * speed);
      this.needsSync = true;
      this.evadeCooldown = 55;
      this.playSound(SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 0.75F, 1.35F);
   }

   private static void spawnSpellBeam(ServerLevel level, Vec3 start, Vec3 end, ParticleOptions p1, ParticleOptions p2) {
      Vec3 dir = end.subtract(start);
      double len = dir.length();
      if (!(len <= 0.1)) {
         Vec3 step = dir.scale(0.55 / len);
         int steps = Math.min(34, (int)(len / 0.55));

         for (int i = 1; i <= steps; i++) {
            Vec3 p = start.add(step.scale(i));
            level.sendParticles(p1, p.x, p.y, p.z, 1, 0.03, 0.03, 0.03, 0.01);
            if (i % 2 == 0) {
               level.sendParticles(p2, p.x, p.y, p.z, 1, 0.03, 0.03, 0.03, 0.01);
            }
         }
      }
   }

   private void tickOutOfCombatRecoveryAndLife(ServerLevel serverLevel) {
      if (!this.isTrading()) {
         float healthRatio = this.getMaxHealth() > 0.0F ? this.getHealth() / this.getMaxHealth() : 1.0F;
         if (healthRatio >= 0.96F) {
            this.elderSecondWindUsed = false;
         }

         CultivationSettlerEntity.ElementAffinity elem = this.getElementAffinity();
         if (this.meditateTicks > 0) {
            this.meditateTicks--;
            this.getNavigation().stop();
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.25, 1.0, 0.25));
            if (this.getCombatPose() != 4) {
               this.setCombatPose(4);
            }

            this.poseTicks = Math.max(this.poseTicks, 4);
            if (this.tickCount % 8 == 0) {
               double angle = this.tickCount * 0.28;
               double radius = 0.85;
               serverLevel.sendParticles(
                  XuanhuanParticles.QI_SPARK.get(),
                  this.getX() + Math.cos(angle) * radius,
                  this.getY() + 0.55 + Math.sin(angle * 0.5) * 0.25,
                  this.getZ() + Math.sin(angle) * radius,
                  2,
                  0.08,
                  0.12,
                  0.08,
                  0.02
               );
               serverLevel.sendParticles(
                  elem.particle(), this.getX() - Math.cos(angle) * radius, this.getY() + 0.7, this.getZ() - Math.sin(angle) * radius, 1, 0.06, 0.1, 0.06, 0.01
               );
            }

            if (this.getHealth() < this.getMaxHealth() && this.tickCount % 14 == 0) {
               this.heal(2.0F);
               serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.15, this.getZ(), 2, 0.3, 0.25, 0.3, 0.02);
            }

            if (this.meditateTicks == 0) {
               XuanhuanEffects.groundRing(serverLevel, this.position(), 0.95F);
               this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.55F, 1.35F);
               this.setCombatPose(0);
               this.poseTicks = 0;
            }
         } else if (this.poseTicks > 0) {
            this.getNavigation().stop();
            if (this.getCombatPose() == 5 && this.poseTicks % 8 == 0) {
               serverLevel.sendParticles(XuanhuanParticles.QI_SPARK.get(), this.getX(), this.getY() + 1.35, this.getZ(), 3, 0.22, 0.15, 0.22, 0.02);
            }
         } else if (healthRatio < 0.92F) {
            if (healthRatio < 0.68F && this.pillCooldown <= 0) {
               this.performPillRecovery(serverLevel);
            } else if (this.recoverySpellCooldown <= 0) {
               this.performRecoverySpell(serverLevel, elem);
            } else {
               this.startMeditation(serverLevel, 90 + this.random.nextInt(45));
            }
         } else {
            if (--this.idleRoutineCooldown <= 0) {
               this.idleRoutineCooldown = 125 + this.random.nextInt(125);
               if (this.recoverySpellCooldown <= 0) {
                  CultivationSettlerEntity injuredAlly = serverLevel.getEntitiesOfClass(
                        CultivationSettlerEntity.class,
                        this.getBoundingBox().inflate(10.0),
                        a -> a != this && a.isAlive() && a.getHealth() < a.getMaxHealth() * 0.88F
                     )
                     .stream()
                     .findFirst()
                     .orElse(null);
                  if (injuredAlly != null) {
                     this.performAllyHealSpell(serverLevel, injuredAlly, elem);
                     return;
                  }
               }

               int roll = this.random.nextInt(100);
               if (roll < 42) {
                  this.startMeditation(serverLevel, 75 + this.random.nextInt(45));
               } else if (roll < 78) {
                  this.performIdleCultivationDrill(serverLevel, elem);
               } else {
                  this.performIdleTonicOrGreeting(serverLevel, elem);
               }
            }
         }
      } else {
         if (this.meditateTicks > 0 || this.getCombatPose() != 0) {
            this.meditateTicks = 0;
            this.poseTicks = 0;
            this.setCombatPose(0);
         }
      }
   }

   private void performPillRecovery(ServerLevel serverLevel) {
      this.getNavigation().stop();
      this.setCombatPose(5);
      this.poseTicks = 28;
      this.pillCooldown = 220;
      float healAmt = Math.max(8.0F, this.getMaxHealth() * 0.28F);
      this.heal(healAmt);
      this.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1, true, false, true));
      this.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 140, 0, true, false, true));
      this.playSound(SoundEvents.WITCH_DRINK, 0.85F, 1.15F);
      this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.65F, 1.45F);
      serverLevel.sendParticles(XuanhuanParticles.QI_SPARK.get(), this.getX(), this.getY() + 1.35, this.getZ(), 10, 0.3, 0.25, 0.3, 0.04);
      serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.15, this.getZ(), 6, 0.35, 0.35, 0.35, 0.03);
   }

   private void performRecoverySpell(ServerLevel serverLevel, CultivationSettlerEntity.ElementAffinity elem) {
      this.getNavigation().stop();
      this.swing(InteractionHand.MAIN_HAND);
      this.setCombatPose(2);
      this.poseTicks = 28;
      this.recoverySpellCooldown = 170;
      float healAmt = Math.max(6.0F, this.getMaxHealth() * 0.22F);
      this.heal(healAmt);
      this.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 80, 0, true, false, true));
      this.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 100, 0, true, false, true));
      XuanhuanEffects.groundRing(serverLevel, this.position(), 1.15F);
      serverLevel.sendParticles(XuanhuanParticles.QI_SPARK.get(), this.getX(), this.getY() + 1.05, this.getZ(), 14, 0.45, 0.45, 0.45, 0.05);
      serverLevel.sendParticles(elem.particle(), this.getX(), this.getY() + 0.9, this.getZ(), 8, 0.4, 0.35, 0.4, 0.03);
      this.playSound(SoundEvents.ENCHANTMENT_TABLE_USE, 0.85F, 1.3F);
      if (this.getRole() == CultivationSettlerEntity.Role.SECT_ELDER || this.getRole() == CultivationSettlerEntity.Role.SPIRIT_SPRING_KEEPER) {
         int healed = 0;

         for (CultivationSettlerEntity ally : serverLevel.getEntitiesOfClass(CultivationSettlerEntity.class, this.getBoundingBox().inflate(10.0))) {
            if (ally != this && ally.isAlive() && ally.getHealth() < ally.getMaxHealth() * 0.95F && healed < 4) {
               ally.heal(8.0F);
               ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 80, 0, true, false, true));
               spawnSpellBeam(
                  serverLevel,
                  this.position().add(0.0, 1.25, 0.0),
                  ally.position().add(0.0, 1.15, 0.0),
                  XuanhuanParticles.QI_SPARK.get(),
                  ParticleTypes.HAPPY_VILLAGER
               );
               healed++;
            }
         }
      }
   }

   private void performAllyHealSpell(ServerLevel serverLevel, CultivationSettlerEntity ally, CultivationSettlerEntity.ElementAffinity elem) {
      this.getNavigation().stop();
      this.getLookControl().setLookAt(ally, 30.0F, 30.0F);
      this.swing(InteractionHand.MAIN_HAND);
      this.setCombatPose(2);
      this.poseTicks = 26;
      this.recoverySpellCooldown = 170;
      ally.heal(8.0F);
      ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 80, 0, true, false, true));
      spawnSpellBeam(serverLevel, this.position().add(0.0, 1.25, 0.0), ally.position().add(0.0, 1.15, 0.0), XuanhuanParticles.QI_SPARK.get(), elem.particle());
      serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, ally.getX(), ally.getY() + 1.2, ally.getZ(), 6, 0.35, 0.35, 0.35, 0.03);
      this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.8F, 1.35F);
   }

   private void startMeditation(ServerLevel serverLevel, int durationTicks) {
      this.getNavigation().stop();
      this.meditateTicks = Math.max(40, durationTicks);
      this.setCombatPose(4);
      this.poseTicks = this.meditateTicks;
      XuanhuanEffects.groundRing(serverLevel, this.position(), 1.05F);
      this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.6F, 1.15F);
   }

   private void performIdleCultivationDrill(ServerLevel serverLevel, CultivationSettlerEntity.ElementAffinity elem) {
      this.getNavigation().stop();
      this.swing(InteractionHand.MAIN_HAND);
      CultivationSettlerEntity.WeaponStyle weapon = this.getWeaponStyle();
      boolean castDrill = weapon == CultivationSettlerEntity.WeaponStyle.DAOIST_STAFF
         || this.getRole() == CultivationSettlerEntity.Role.SECT_ELDER
         || this.getRole() == CultivationSettlerEntity.Role.SPIRIT_SPRING_KEEPER
         || this.random.nextBoolean();
      if (castDrill) {
         this.setCombatPose(2);
         this.poseTicks = 28;
         Vec3 forward = this.getLookAngle().normalize();
         Vec3 start = this.position().add(0.0, 1.25, 0.0);
         spawnSpellBeam(serverLevel, start, start.add(forward.scale(3.5)), elem.particle(), XuanhuanParticles.QI_SPARK.get());
         XuanhuanEffects.groundRing(serverLevel, this.position(), 0.85F);
         this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.55F, 1.28F);
      } else {
         this.setCombatPose(1);
         this.poseTicks = 22;
         Vec3 forward = this.getLookAngle().normalize();
         Vec3 arcPos = this.position().add(forward.scale(1.35)).add(0.0, 1.15, 0.0);
         serverLevel.sendParticles(ParticleTypes.SWEEP_ATTACK, arcPos.x, arcPos.y, arcPos.z, 1, 0.1, 0.05, 0.1, 0.0);
         serverLevel.sendParticles(elem.particle(), arcPos.x, arcPos.y, arcPos.z, 8, 0.35, 0.25, 0.35, 0.04);
         this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.55F, 1.25F);
      }
   }

   private void performIdleTonicOrGreeting(ServerLevel serverLevel, CultivationSettlerEntity.ElementAffinity elem) {
      this.getNavigation().stop();
      CultivationSettlerEntity peer = serverLevel.getEntitiesOfClass(
            CultivationSettlerEntity.class, this.getBoundingBox().inflate(8.0), a -> a != this && a.isAlive()
         )
         .stream()
         .findFirst()
         .orElse(null);
      if (peer != null && this.random.nextBoolean()) {
         this.getLookControl().setLookAt(peer, 28.0F, 28.0F);
         this.setCombatPose(2);
         this.poseTicks = 22;
         serverLevel.sendParticles(XuanhuanParticles.QI_SPARK.get(), this.getX(), this.getY() + 1.35, this.getZ(), 6, 0.28, 0.2, 0.28, 0.02);
         this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.45F, 1.4F);
      } else {
         this.setCombatPose(5);
         this.poseTicks = 24;
         this.playSound(SoundEvents.WITCH_DRINK, 0.55F, 1.22F);
         serverLevel.sendParticles(elem.particle(), this.getX(), this.getY() + 1.35, this.getZ(), 6, 0.22, 0.18, 0.22, 0.02);
      }
   }

   @Override
   public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
      boolean hurt = super.hurtServer(level, source, amount);
      if (hurt && this.isAlive()) {
         if (this.meditateTicks > 0) {
            this.meditateTicks = 0;
            this.setCombatPose(0);
            this.poseTicks = 0;
         }

         if (source.getEntity() instanceof LivingEntity attacker && attacker != this && isValidCombatTarget(attacker)) {
            this.combatTarget = attacker;
            this.aggroTicks = this.getRole() == CultivationSettlerEntity.Role.SECT_ELDER ? 600 : 420;
            if (this.attackCooldown <= 0) {
               this.attackCooldown = 8;
            }

            int resAmp = this.getRole() == CultivationSettlerEntity.Role.SECT_ELDER ? 1 : 0;
            this.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 80, resAmp, true, false, true));
            if (this.getRole() == CultivationSettlerEntity.Role.SECT_ELDER || this.getRole() == CultivationSettlerEntity.Role.SECT_STEWARD) {
               this.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, resAmp, true, false, true));
            }

            XuanhuanEffects.talismanActivation(level, this.position());
            this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.9F, 1.15F);
            double callRange = this.getRole() == CultivationSettlerEntity.Role.SECT_ELDER ? 24.0 : 16.0;

            for (CultivationSettlerEntity ally : level.getEntitiesOfClass(CultivationSettlerEntity.class, this.getBoundingBox().inflate(callRange))) {
               if (ally != this && ally.isAlive() && ally.combatTarget == null) {
                  ally.combatTarget = attacker;
                  ally.aggroTicks = 320;
                  ally.attackCooldown = 12;
                  ally.meditateTicks = 0;
               }
            }
         }
      }

      return hurt;
   }

   @Override
   protected void dropCustomDeathLoot(ServerLevel level, DamageSource damageSource, boolean recentlyHit) {
      super.dropCustomDeathLoot(level, damageSource, recentlyHit);
      this.spawnAtLocation(level, new ItemStack(XuanhuanEarth.SPIRIT_STONE_RAW.get(), 1 + this.random.nextInt(2)));
      this.spawnAtLocation(level, new ItemStack(XuanhuanEarth.SPIRIT_CRYSTAL_SHARD.get(), 1 + this.random.nextInt(2)));
      this.spawnAtLocation(level, new ItemStack(XuanhuanEarth.SPIRIT_GRASS.get(), 1 + this.random.nextInt(3)));
      if (this.random.nextBoolean()) {
         this.spawnAtLocation(level, TalismanComponent.drawn(new ItemStack(XuanhuanEarth.BASIC_TALISMAN.get())));
      } else {
         this.spawnAtLocation(level, new ItemStack(XuanhuanEarth.TALISMAN_PAPER.get(), 1 + this.random.nextInt(2)));
      }

      if (this.random.nextFloat() < (this.getRole() == CultivationSettlerEntity.Role.SECT_ELDER ? 0.85F : 0.35F)) {
         ItemStack manualDrop = switch (this.random.nextInt(4)) {
            case 0 -> new ItemStack(XuanhuanEarth.QI_GUIDING_MANUAL.get());
            case 1 -> new ItemStack(XuanhuanEarth.BIGU_MANUAL.get());
            case 2 -> new ItemStack(XuanhuanEarth.BODY_TEMPERING_MANUAL.get());
            default -> new ItemStack(XuanhuanEarth.FETAL_BREATH_MANUAL.get());
         };
         this.spawnAtLocation(level, manualDrop);
      }

      if (this.getRole() == CultivationSettlerEntity.Role.SECT_ELDER) {
         this.spawnAtLocation(level, new ItemStack(XuanhuanEarth.SPIRIT_IRON_BLANK.get(), 2));
         this.spawnAtLocation(level, new ItemStack(XuanhuanEarth.QI_RECOVERY_PILL.get(), 2));
      } else if (this.getRole() == CultivationSettlerEntity.Role.SECT_STEWARD) {
         this.spawnAtLocation(level, new ItemStack(XuanhuanEarth.SPIRIT_IRON_BLANK.get(), 1));
         if (this.random.nextBoolean()) {
            this.spawnAtLocation(level, new ItemStack(XuanhuanEarth.QI_RECOVERY_PILL.get(), 1));
         }
      } else if (this.getRole() == CultivationSettlerEntity.Role.SPIRIT_SPRING_KEEPER && this.random.nextBoolean()) {
         this.spawnAtLocation(level, new ItemStack(XuanhuanEarth.QI_RECOVERY_PILL.get(), 1));
      }
   }

   @Override
   protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
      super.defineSynchedData(builder);
      builder.define(DATA_ROLE, CultivationSettlerEntity.Role.WANDERING_MERCHANT.id());
      builder.define(DATA_COMBAT_POSE, 0);
      builder.define(DATA_ELEMENT, CultivationSettlerEntity.ElementAffinity.METAL.id());
      builder.define(DATA_WEAPON, CultivationSettlerEntity.WeaponStyle.SPIRIT_SWORD.id());
   }

   @Override
   protected void addAdditionalSaveData(ValueOutput output) {
      super.addAdditionalSaveData(output);
      output.putInt("CultivationRole", this.getRole().id());
      output.putInt("ElementAffinity", this.getElementAffinity().id());
      output.putInt("WeaponStyle", this.getWeaponStyle().id());
      output.putBoolean("TraitsInitialized", this.initializedTraits);
      output.putBoolean("RoleLocked", this.roleExplicitlyAssigned);
   }

   @Override
   protected void readAdditionalSaveData(ValueInput input) {
      super.readAdditionalSaveData(input);
      this.entityData.set(DATA_ROLE, CultivationSettlerEntity.Role.byId(input.getIntOr("CultivationRole", 0)).id());
      this.roleExplicitlyAssigned = input.getBooleanOr("RoleLocked", false);
      this.setElementAffinity(CultivationSettlerEntity.ElementAffinity.byId(input.getIntOr("ElementAffinity", 0)));
      this.setWeaponStyle(CultivationSettlerEntity.WeaponStyle.byId(input.getIntOr("WeaponStyle", 0)));
      this.initializedTraits = input.getBooleanOr("TraitsInitialized", false);
      this.applyRoleAttributes(false);
   }

   @Override
   protected void registerGoals() {
      this.goalSelector.addGoal(0, new FloatGoal(this));
      this.goalSelector.addGoal(1, new TradeWithPlayerGoal(this));
      this.goalSelector.addGoal(1, new LookAtTradingPlayerGoal(this));
      this.goalSelector.addGoal(2, new AvoidEntityGoal<Monster>(this, Monster.class, 9.0F, 0.7, 0.8) {
         {
            Objects.requireNonNull(CultivationSettlerEntity.this);
         }

         @Override
         public boolean canUse() {
            return !CultivationSettlerEntity.this.isInCombat() && !CultivationSettlerEntity.this.getRole().proactivelyGuards() && super.canUse();
         }

         @Override
         public boolean canContinueToUse() {
            return !CultivationSettlerEntity.this.isInCombat() && !CultivationSettlerEntity.this.getRole().proactivelyGuards() && super.canContinueToUse();
         }
      });
      this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.62) {
         {
            Objects.requireNonNull(CultivationSettlerEntity.this);
         }

         @Override
         public boolean canUse() {
            return !CultivationSettlerEntity.this.isBusyCultivating() && super.canUse();
         }

         @Override
         public boolean canContinueToUse() {
            return !CultivationSettlerEntity.this.isBusyCultivating() && super.canContinueToUse();
         }
      });
      this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
   }

   public boolean isInCombat() {
      return this.aggroTicks > 0 && isValidCombatTarget(this.combatTarget);
   }

   public @Nullable LivingEntity getCombatTarget() {
      return this.isInCombat() ? this.combatTarget : null;
   }

   public boolean isMeditating() {
      return this.meditateTicks > 0 || this.getCombatPose() == 4;
   }

   public boolean isBusyCultivating() {
      return this.isInCombat() || this.isMeditating() || this.getCombatPose() != 0;
   }

   public int getCombatPose() {
      return this.entityData.get(DATA_COMBAT_POSE);
   }

   public void setCombatPose(int pose) {
      this.entityData.set(DATA_COMBAT_POSE, pose);
   }

   public CultivationSettlerEntity.ElementAffinity getElementAffinity() {
      return CultivationSettlerEntity.ElementAffinity.byId(this.entityData.get(DATA_ELEMENT));
   }

   public void setElementAffinity(CultivationSettlerEntity.ElementAffinity element) {
      this.entityData.set(DATA_ELEMENT, element.id());
   }

   public CultivationSettlerEntity.WeaponStyle getWeaponStyle() {
      return CultivationSettlerEntity.WeaponStyle.byId(this.entityData.get(DATA_WEAPON));
   }

   public void setWeaponStyle(CultivationSettlerEntity.WeaponStyle weapon) {
      this.entityData.set(DATA_WEAPON, weapon.id());
   }

   @Override
   public InteractionResult mobInteract(Player player, InteractionHand hand) {
      if (this.isAlive() && !this.isTrading() && !this.isBaby()) {
         if (hand == InteractionHand.MAIN_HAND) {
            player.awardStat(Stats.TALKED_TO_VILLAGER);
         }

         if (!this.level().isClientSide()) {
            if (this.getOffers().isEmpty()) {
               return InteractionResult.CONSUME;
            }

            this.meditateTicks = 0;
            this.poseTicks = 0;
            this.setCombatPose(0);
            this.setTradingPlayer(player);
            this.openTradingScreen(player, this.getTypeName(), 1);
         }

         return InteractionResult.SUCCESS;
      } else {
         return super.mobInteract(player, hand);
      }
   }

   @Override
   protected void updateTrades(ServerLevel level) {
      MerchantOffers offers = this.getOffers();
      switch (this.getRole()) {
         case WANDERING_MERCHANT:
            add(offers, Items.EMERALD, 2, new ItemStack(XuanhuanEarth.SPIRIT_GRASS.get(), 3), 12, 2);
            add(offers, Items.EMERALD, 3, new ItemStack(XuanhuanEarth.TALISMAN_PAPER.get(), 2), 10, 3);
            add(offers, Items.AMETHYST_SHARD, 4, new ItemStack(XuanhuanEarth.SPIRIT_CRYSTAL_SHARD.get()), 8, 4);
            break;
         case SPIRIT_SPRING_KEEPER:
            add(offers, Items.EMERALD, 2, new ItemStack(XuanhuanEarth.SPIRIT_SPRING_BOTTLE.get(), 2), 12, 2);
            add(offers, Items.EMERALD, 4, new ItemStack(XuanhuanEarth.QI_RECOVERY_PILL.get()), 8, 5);
            add(offers, Items.GOLD_INGOT, 3, new ItemStack(XuanhuanEarth.SPIRIT_BEAST_SEAL.get()), 6, 6);
            break;
         case SECT_STEWARD:
            add(offers, Items.EMERALD, 5, new ItemStack(XuanhuanEarth.BASIC_TALISMAN.get()), 8, 5);
            add(offers, Items.EMERALD, 8, new ItemStack(XuanhuanEarth.QI_GUIDING_MANUAL.get()), 4, 8);
            add(offers, Items.IRON_INGOT, 6, new ItemStack(XuanhuanEarth.SPIRIT_IRON_BLANK.get()), 8, 5);
            break;
         case OUTER_DISCIPLE:
            add(offers, Items.EMERALD, 2, new ItemStack(XuanhuanEarth.SPIRIT_GRASS.get(), 2), 10, 2);
            add(offers, Items.EMERALD, 4, new ItemStack(XuanhuanEarth.BASIC_TALISMAN.get()), 6, 4);
            break;
         case SECT_ELDER:
            add(offers, Items.EMERALD, 8, new ItemStack(XuanhuanEarth.QI_RECOVERY_PILL.get(), 2), 8, 6);
            add(offers, Items.EMERALD, 12, new ItemStack(XuanhuanEarth.BODY_TEMPERING_MANUAL.get()), 4, 10);
            add(offers, Items.DIAMOND, 2, new ItemStack(XuanhuanEarth.SPIRIT_IRON_BLANK.get(), 2), 6, 8);
      }

      offers.addAll(XuanhuanLoreIntegration.teachingOffers(level, this.getType()));
   }

   private static void add(MerchantOffers offers, ItemLike cost, int count, ItemStack result, int maxUses, int xp) {
      offers.add(new MerchantOffer(new ItemCost(cost, count), result, maxUses, xp, 0.05F));
   }

   @Override
   protected void rewardTradeXp(MerchantOffer offer) {
      if (offer.shouldRewardExp()) {
         this.level().addFreshEntity(new ExperienceOrb(this.level(), this.getX(), this.getY() + 0.5, this.getZ(), 3 + this.random.nextInt(4)));
      }
   }

   @Override
   public boolean showProgressBar() {
      return false;
   }

   @Override
   public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
      CultivationSettlerEntity child = XuanhuanEarth.CULTIVATION_SETTLER.get().create(level, EntitySpawnReason.BREEDING);
      if (child != null) {
         child.setRole(CultivationSettlerEntity.Role.OUTER_DISCIPLE);
      }

      return child;
   }

   @Override
   protected Component getTypeName() {
      return Component.translatable(this.getRole().translationKey());
   }

   @Override
   protected SoundEvent getAmbientSound() {
      return this.isTrading() ? SoundEvents.VILLAGER_TRADE : SoundEvents.VILLAGER_AMBIENT;
   }

   @Override
   protected SoundEvent getHurtSound(DamageSource source) {
      return SoundEvents.VILLAGER_HURT;
   }

   @Override
   protected SoundEvent getDeathSound() {
      return SoundEvents.VILLAGER_DEATH;
   }

   public CultivationSettlerEntity.Role getRole() {
      return CultivationSettlerEntity.Role.byId(this.entityData.get(DATA_ROLE));
   }

   public void setRole(CultivationSettlerEntity.Role role) {
      this.roleExplicitlyAssigned = true;
      this.entityData.set(DATA_ROLE, role.id());
      this.offers = null;
      if (!this.level().isClientSide()) {
         this.applyRoleAttributes(true);
      }
   }

   public static enum ElementAffinity {
      METAL(0, 245, 212, 112),
      WOOD(1, 118, 232, 152),
      WATER(2, 112, 224, 255),
      FIRE(3, 255, 132, 72),
      THUNDER(4, 198, 138, 255);

      private final int id;
      private final int r;
      private final int g;
      private final int b;

      private ElementAffinity(int id, int r, int g, int b) {
         this.id = id;
         this.r = r;
         this.g = g;
         this.b = b;
      }

      public int id() {
         return this.id;
      }

      public int r() {
         return this.r;
      }

      public int g() {
         return this.g;
      }

      public int b() {
         return this.b;
      }

      public ParticleOptions particle() {
         return switch (this) {
            case METAL -> ParticleTypes.END_ROD;
            case WOOD -> ParticleTypes.HAPPY_VILLAGER;
            case WATER -> ParticleTypes.SNOWFLAKE;
            case FIRE -> ParticleTypes.FLAME;
            case THUNDER -> ParticleTypes.ELECTRIC_SPARK;
         };
      }

      public ParticleOptions secondaryParticle() {
         return switch (this) {
            case METAL -> (SimpleParticleType)XuanhuanParticles.QI_SPARK.get();
            case WOOD -> (SimpleParticleType)XuanhuanParticles.SPIRIT_LEAF.get();
            case WATER -> ParticleTypes.SOUL_FIRE_FLAME;
            case FIRE -> (SimpleParticleType)XuanhuanParticles.EMBER_SPARK.get();
            case THUNDER -> ParticleTypes.WITCH;
         };
      }

      public SoundEvent castSound() {
         return switch (this) {
            case METAL -> SoundEvents.AMETHYST_BLOCK_CHIME;
            case WOOD -> SoundEvents.AMETHYST_BLOCK_RESONATE;
            case WATER -> SoundEvents.GLASS_BREAK;
            case FIRE -> SoundEvents.FIRECHARGE_USE;
            case THUNDER -> (SoundEvent)SoundEvents.TRIDENT_THUNDER.value();
         };
      }

      public void applyOnHitEffect(ServerLevel level, CultivationSettlerEntity caster, LivingEntity target, int amp) {
         switch (this) {
            case METAL:
               target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60 + amp * 40, amp));
               break;
            case WOOD:
               target.addEffect(new MobEffectInstance(MobEffects.POISON, 65 + amp * 35, amp));
               target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50 + amp * 30, 0));
               caster.heal(1.2F + amp * 1.0F);
               break;
            case WATER:
               target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80 + amp * 40, 1 + amp));
               break;
            case FIRE:
               target.igniteForSeconds(2.5F + amp * 2.0F);
               break;
            case THUNDER:
               target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 80, 0));
               target.hurtServer(level, level.damageSources().magic(), 1.8F + amp * 1.5F);
         }
      }

      public static CultivationSettlerEntity.ElementAffinity randomForRole(CultivationSettlerEntity.Role role, RandomSource random) {
         if (role == CultivationSettlerEntity.Role.SPIRIT_SPRING_KEEPER) {
            return random.nextBoolean() ? WATER : WOOD;
         } else {
            CultivationSettlerEntity.ElementAffinity[] all = values();
            return all[random.nextInt(all.length)];
         }
      }

      public static CultivationSettlerEntity.ElementAffinity byId(int id) {
         for (CultivationSettlerEntity.ElementAffinity e : values()) {
            if (e.id == id) {
               return e;
            }
         }

         return METAL;
      }
   }

   public static enum Role {
      WANDERING_MERCHANT(0, "entity.earth_xuanxue.cultivation_settler.wandering_merchant", 28.0, 3.0, 5.0, 4.5F, 0.3, 0.05, 26, 36, false),
      SPIRIT_SPRING_KEEPER(1, "entity.earth_xuanxue.cultivation_settler.spirit_spring_keeper", 38.0, 5.0, 5.5, 5.5F, 0.29, 0.15, 24, 32, true),
      SECT_STEWARD(2, "entity.earth_xuanxue.cultivation_settler.sect_steward", 52.0, 7.0, 7.5, 6.5F, 0.31, 0.25, 22, 30, true),
      OUTER_DISCIPLE(3, "entity.earth_xuanxue.cultivation_settler.outer_disciple", 32.0, 4.0, 6.0, 4.5F, 0.33, 0.1, 20, 34, true),
      SECT_ELDER(4, "entity.earth_xuanxue.cultivation_settler.sect_elder", 96.0, 12.0, 11.0, 9.0F, 0.33, 0.55, 18, 24, true);

      private final int id;
      private final String translationKey;
      private final double maxHealth;
      private final double armor;
      private final double attackDamage;
      private final float spellDamage;
      private final double moveSpeed;
      private final double knockbackResistance;
      private final int baseAttackCooldown;
      private final int baseCastCooldown;
      private final boolean proactivelyGuards;

      private Role(
         int id,
         String translationKey,
         double maxHealth,
         double armor,
         double attackDamage,
         float spellDamage,
         double moveSpeed,
         double knockbackResistance,
         int baseAttackCooldown,
         int baseCastCooldown,
         boolean proactivelyGuards
      ) {
         this.id = id;
         this.translationKey = translationKey;
         this.maxHealth = maxHealth;
         this.armor = armor;
         this.attackDamage = attackDamage;
         this.spellDamage = spellDamage;
         this.moveSpeed = moveSpeed;
         this.knockbackResistance = knockbackResistance;
         this.baseAttackCooldown = baseAttackCooldown;
         this.baseCastCooldown = baseCastCooldown;
         this.proactivelyGuards = proactivelyGuards;
      }

      public int id() {
         return this.id;
      }

      public String translationKey() {
         return this.translationKey;
      }

      public double maxHealth() {
         return this.maxHealth;
      }

      public double armor() {
         return this.armor;
      }

      public double attackDamage() {
         return this.attackDamage;
      }

      public float spellDamage() {
         return this.spellDamage;
      }

      public double moveSpeed() {
         return this.moveSpeed;
      }

      public double knockbackResistance() {
         return this.knockbackResistance;
      }

      public int baseAttackCooldown() {
         return this.baseAttackCooldown;
      }

      public int baseCastCooldown() {
         return this.baseCastCooldown;
      }

      public boolean proactivelyGuards() {
         return this.proactivelyGuards;
      }

      public static CultivationSettlerEntity.Role byId(int id) {
         for (CultivationSettlerEntity.Role role : values()) {
            if (role.id == id) {
               return role;
            }
         }

         return WANDERING_MERCHANT;
      }
   }

   public static enum WeaponStyle {
      SPIRIT_SWORD(0, 3.4, 1.05F, 1.0F, 2, 0),
      JADE_SPEAR(1, 4.3, 1.15F, 0.9F, 0, 0),
      DAOIST_STAFF(2, 3.0, 0.85F, 1.25F, 0, 6),
      IRON_FAN(3, 3.5, 0.95F, 1.12F, 1, 3);

      private final int id;
      private final double meleeReach;
      private final float meleeDamageMul;
      private final float spellDamageMul;
      private final int meleeHasteBonus;
      private final int castHasteBonus;

      private WeaponStyle(int id, double meleeReach, float meleeDamageMul, float spellDamageMul, int meleeHasteBonus, int castHasteBonus) {
         this.id = id;
         this.meleeReach = meleeReach;
         this.meleeDamageMul = meleeDamageMul;
         this.spellDamageMul = spellDamageMul;
         this.meleeHasteBonus = meleeHasteBonus;
         this.castHasteBonus = castHasteBonus;
      }

      public int id() {
         return this.id;
      }

      public double meleeReach() {
         return this.meleeReach;
      }

      public float meleeDamageMul() {
         return this.meleeDamageMul;
      }

      public float spellDamageMul() {
         return this.spellDamageMul;
      }

      public int meleeHasteBonus() {
         return this.meleeHasteBonus;
      }

      public int castHasteBonus() {
         return this.castHasteBonus;
      }

      public static CultivationSettlerEntity.WeaponStyle randomForRole(CultivationSettlerEntity.Role role, RandomSource random) {
         return switch (role) {
            case WANDERING_MERCHANT -> random.nextBoolean() ? DAOIST_STAFF : IRON_FAN;
            case SPIRIT_SPRING_KEEPER -> random.nextBoolean() ? DAOIST_STAFF : SPIRIT_SWORD;
            case SECT_STEWARD, SECT_ELDER -> values()[random.nextInt(values().length)];
            case OUTER_DISCIPLE -> random.nextBoolean() ? SPIRIT_SWORD : JADE_SPEAR;
         };
      }

      public static CultivationSettlerEntity.WeaponStyle byId(int id) {
         for (CultivationSettlerEntity.WeaponStyle w : values()) {
            if (w.id == id) {
               return w;
            }
         }

         return SPIRIT_SWORD;
      }
   }
}
