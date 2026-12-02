package com.xxsx.earth.xuanxue.entity;

import com.xxsx.earth.xuanxue.XuanhuanEarth;
import com.xxsx.earth.xuanxue.particle.XuanhuanParticles;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.SynchedEntityData.Builder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public class AstralFlyingSwordEntity extends Entity {
   public static final int BASE_LIFETIME_TICKS = 115;
   public static final int EMPOWERED_LIFETIME_TICKS = 155;
   public static final int DEFLECT_RECOIL_TICKS = 14;
   public static final int PIERCE_CURVE_TICKS = 11;
   public static final int PER_TARGET_COOLDOWN_TICKS = 14;
   public static final float BASE_DAMAGE = 5.0F;
   public static final float EMPOWERED_DAMAGE_P1 = 8.5F;
   public static final float EMPOWERED_DAMAGE_P2 = 9.5F;
   private static final EntityDataAccessor<Boolean> DATA_EMPOWERED = SynchedEntityData.defineId(AstralFlyingSwordEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> DATA_DEFLECTED = SynchedEntityData.defineId(AstralFlyingSwordEntity.class, EntityDataSerializers.BOOLEAN);
   private boolean friendly;
   private UUID ownerUuid;
   private UUID targetUuid;
   private int lifeTicks = 0;
   private int maxLifetime = 115;
   private int launchDelay = 8;
   private int deflectRecoilTicks = 0;
   private int pierceCurveTicks = 0;
   private int pierceCount = 0;
   private int maxPierces = 3;
   private float curveSign = 1.0F;
   private float damage = 5.0F;
   private final Map<UUID, Integer> recentHitCooldowns = new HashMap<>();

   public AstralFlyingSwordEntity(EntityType<? extends AstralFlyingSwordEntity> type, Level level) {
      super(type, level);
      this.noPhysics = false;
   }

   public static AstralFlyingSwordEntity summon(
      ServerLevel level, LivingEntity owner, LivingEntity target, Vec3 pos, Vec3 initialVel, float damage, boolean empowered, int launchDelay
   ) {
      AstralFlyingSwordEntity sword = new AstralFlyingSwordEntity(XuanhuanEarth.ASTRAL_FLYING_SWORD.get(), level);
      sword.setPos(pos.x, pos.y, pos.z);
      sword.configure(owner, target, damage, empowered, launchDelay);
      if (initialVel != null && initialVel.lengthSqr() > 1.0E-5) {
         sword.setDeltaMovement(initialVel);
         sword.updateRotationFromVelocity(initialVel);
      }

      level.addFreshEntity(sword);
      return sword;
   }

   public static AstralFlyingSwordEntity launchFriendly(ServerLevel level, Player owner, Vec3 spawnPos, Vec3 initialVelocity, float damage) {
      AstralFlyingSwordEntity sword = new AstralFlyingSwordEntity(XuanhuanEarth.ASTRAL_FLYING_SWORD.get(), level);
      sword.configure(owner, null, damage, false, 2);
      sword.friendly = true;
      sword.launchDelay = 0;
      sword.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
      Vec3 velocity = initialVelocity.lengthSqr() > 1.0E-5 ? initialVelocity : owner.getLookAngle().scale(0.92);
      sword.setDeltaMovement(velocity);
      sword.updateRotationFromVelocity(velocity);
      Vec3 direction = velocity.normalize();
      LivingEntity best = null;
      double bestAlignment = 0.0;

      for (LivingEntity candidate : level.getEntitiesOfClass(
         LivingEntity.class, owner.getBoundingBox().inflate(18.0), target -> isHostileTo(owner, target) && target.distanceToSqr(owner) <= 324.0
      )) {
         Vec3 offset = candidate.getBoundingBox().getCenter().subtract(spawnPos);
         double alignment = offset.normalize().dot(direction);
         if (alignment > bestAlignment) {
            best = candidate;
            bestAlignment = alignment;
         }
      }

      if (best != null) {
         sword.targetUuid = best.getUUID();
      }

      level.addFreshEntity(sword);
      return sword;
   }

   public boolean isFriendly() {
      return this.friendly;
   }

   public boolean canBeParriedBy(Player player) {
      if (!this.friendly && this.level() instanceof ServerLevel level) {
         LivingEntity owner = this.getOwnerEntity(level);
         return owner == null || isHostileTo(player, owner);
      } else {
         return false;
      }
   }

   public static boolean isHostileTo(Player owner, LivingEntity target) {
      if (target != owner
         && target.isAlive()
         && !target.isSpectator()
         && !(target instanceof ContractableSpiritBeastEntity)
         && !(target instanceof CultivationSettlerEntity)
         && !owner.isAlliedTo(target)
         && !target.isAlliedTo(owner)) {
         if (target instanceof Player player && player.isCreative()) {
            return false;
         } else {
            if (target instanceof TamableAnimal tame && tame.isTame()) {
               LivingEntity tameOwner = tame.getOwner();
               if (tameOwner == owner || tameOwner != null && owner.isAlliedTo(tameOwner)) {
                  return false;
               }
            }

            return target instanceof Enemy || target instanceof Mob mob && mob.getTarget() == owner;
         }
      } else {
         return false;
      }
   }

   public void configure(LivingEntity owner, LivingEntity target, float damage, boolean empowered, int launchDelay) {
      this.ownerUuid = owner != null ? owner.getUUID() : null;
      this.targetUuid = target != null ? target.getUUID() : null;
      this.damage = damage;
      this.launchDelay = Math.max(2, launchDelay);
      this.maxLifetime = empowered ? 155 : 115;
      this.maxPierces = empowered ? 4 : 3;
      this.curveSign = this.level().getRandom().nextBoolean() ? 1.0F : -1.0F;
      this.entityData.set(DATA_EMPOWERED, empowered);
      this.entityData.set(DATA_DEFLECTED, false);
   }

   public boolean isEmpowered() {
      return this.entityData.get(DATA_EMPOWERED);
   }

   public boolean isDeflected() {
      return this.entityData.get(DATA_DEFLECTED);
   }

   @Override
   protected void defineSynchedData(Builder builder) {
      builder.define(DATA_EMPOWERED, false);
      builder.define(DATA_DEFLECTED, false);
   }

   @Override
   public boolean isPickable() {
      return true;
   }

   @Override
   public float getPickRadius() {
      return 0.55F;
   }

   @Override
   public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
      if (!(source.getEntity() instanceof LivingEntity living && (this.ownerUuid == null || !this.ownerUuid.equals(living.getUUID())))) {
         return false;
      } else {
         this.deflectBy(level, living, living.getLookAngle());
         return true;
      }
   }

   public void deflectByEntity(ServerLevel level, LivingEntity deflector, Vec3 pushDir) {
      this.deflectBy(level, deflector, pushDir);
   }

   public void deflectBy(ServerLevel level, LivingEntity deflector, Vec3 pushDir) {
      Vec3 dir = pushDir.lengthSqr() > 1.0E-4 ? pushDir.normalize() : new Vec3(0.0, 0.2, 1.0);
      Entity owner = this.getOwnerEntity(level);
      if (owner != null && owner.isAlive()) {
         Vec3 toOwner = owner.getBoundingBox().getCenter().subtract(this.position());
         if (toOwner.lengthSqr() > 1.0E-4) {
            dir = dir.scale(0.35).add(toOwner.normalize().scale(0.65)).normalize();
         }
      }

      this.setDeltaMovement(dir.scale(1.12));
      this.deflectRecoilTicks = 14;
      this.pierceCurveTicks = 0;
      this.entityData.set(DATA_DEFLECTED, true);
      this.playSound(SoundEvents.ANVIL_LAND, 0.65F, 1.65F);
      level.sendParticles(XuanhuanParticles.QI_RING.get(), this.getX(), this.getY(), this.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
      level.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY(), this.getZ(), 8, 0.2, 0.2, 0.2, 0.12);
   }

   @Override
   public void tick() {
      super.tick();
      this.lifeTicks++;
      if (this.level().isClientSide()) {
         Vec3 v = this.getDeltaMovement();
         if (v.lengthSqr() > 1.0E-5) {
            this.updateRotationFromVelocity(v);
         }

         if (this.tickCount % 2 == 0) {
            this.level()
               .addParticle(
                  (ParticleOptions)(this.isEmpowered() ? XuanhuanParticles.EMBER_SPARK.get() : ParticleTypes.END_ROD),
                  this.getX(),
                  this.getY(),
                  this.getZ(),
                  -v.x * 0.1,
                  -v.y * 0.1,
                  -v.z * 0.1
               );
         }
      } else {
         ServerLevel serverLevel = (ServerLevel)this.level();
         if (this.friendly) {
            Vec3 trail = this.getDeltaMovement();
            serverLevel.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY(), this.getZ(), 1, 0.025, 0.025, 0.025, 0.0);
            serverLevel.sendParticles(
               XuanhuanParticles.QI_SPARK.get(),
               this.getX() - trail.x * 0.4,
               this.getY() - trail.y * 0.4,
               this.getZ() - trail.z * 0.4,
               1,
               0.035,
               0.035,
               0.035,
               0.015
            );
         }

         if (this.lifeTicks <= this.maxLifetime && this.pierceCount < this.maxPierces) {
            this.recentHitCooldowns.entrySet().removeIf(e -> e.getValue() <= this.lifeTicks);
            if (this.launchDelay > 0) {
               this.launchDelay--;
               LivingEntity target = this.resolveTarget(serverLevel);
               if (target != null) {
                  Vec3 aim = target.getBoundingBox().getCenter().subtract(this.position());
                  if (aim.lengthSqr() > 1.0E-4) {
                     this.updateRotationFromVelocity(aim.normalize());
                  }
               }

               this.setDeltaMovement(0.0, Mth.sin(this.lifeTicks * 0.35F) * 0.03, 0.0);
               if (this.launchDelay == 0 && target != null) {
                  Vec3 aim = target.getBoundingBox().getCenter().subtract(this.position()).normalize();
                  this.setDeltaMovement(aim.scale(this.isEmpowered() ? 1.06 : 0.9));
                  this.playSound(SoundEvents.TRIDENT_THROW.value(), 0.55F, 1.55F);
               }
            } else {
               Vec3 vel = this.getDeltaMovement();
               float speed = this.isEmpowered() ? 1.08F : 0.92F;
               if (this.deflectRecoilTicks > 0) {
                  this.deflectRecoilTicks--;
                  Entity owner = this.getOwnerEntity(serverLevel);
                  if (owner != null && owner.isAlive()) {
                     Vec3 toOwner = owner.getBoundingBox().getCenter().subtract(this.position());
                     if (toOwner.lengthSqr() > 1.0E-4) {
                        vel = vel.scale(0.84).add(toOwner.normalize().scale(0.24)).normalize().scale(1.12);
                     }
                  }

                  if (this.deflectRecoilTicks == 0) {
                     this.entityData.set(DATA_DEFLECTED, false);
                  }
               } else if (this.pierceCurveTicks > 0) {
                  this.pierceCurveTicks--;
                  Vec3 curDir = vel.lengthSqr() > 1.0E-4 ? vel.normalize() : new Vec3(0.0, 0.0, 1.0);
                  Vec3 side = new Vec3(-curDir.z * this.curveSign, 0.24, curDir.x * this.curveSign).normalize();
                  vel = curDir.scale(0.84).add(side.scale(0.24)).normalize().scale(speed * 0.96);
               } else {
                  LivingEntity targetx = this.resolveTarget(serverLevel);
                  if (targetx != null) {
                     Vec3 toTarget = targetx.getBoundingBox().getCenter().subtract(this.position());
                     if (toTarget.lengthSqr() > 1.0E-4) {
                        Vec3 desired = toTarget.normalize().scale(speed);
                        double steer = this.isEmpowered() ? 0.24 : 0.19;
                        vel = vel.scale(1.0 - steer).add(desired.scale(steer));
                        if (vel.lengthSqr() > 1.0E-4) {
                           vel = vel.normalize().scale(speed);
                        }
                     }
                  } else if (vel.lengthSqr() < 0.04) {
                     vel = new Vec3(0.0, 0.05, speed);
                  }
               }

               Vec3 pos = this.position();
               Vec3 nextPos = pos.add(vel);
               this.setDeltaMovement(vel);
               HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
               if (hit.getType() == Type.ENTITY && hit instanceof EntityHitResult ehr) {
                  if (ehr.getEntity() instanceof LivingEntity living && !this.recentHitCooldowns.containsKey(living.getUUID())) {
                     this.handleLivingHit(serverLevel, living, vel);
                     if (this.isRemoved()) {
                        return;
                     }
                  }
               } else if (hit.getType() == Type.BLOCK && hit instanceof BlockHitResult bhr) {
                  Vec3 normal = Vec3.atLowerCornerOf(bhr.getDirection().getUnitVec3i());
                  vel = vel.subtract(normal.scale(2.0 * vel.dot(normal))).scale(0.85);
                  if (vel.y < 0.15) {
                     vel = new Vec3(vel.x, 0.28, vel.z);
                  }

                  nextPos = pos.add(vel.scale(0.45));
                  this.pierceCurveTicks = Math.max(this.pierceCurveTicks, 5);
               }

               this.setDeltaMovement(vel);
               this.setPos(nextPos.x, nextPos.y, nextPos.z);
               this.updateRotationFromVelocity(vel);
            }
         } else {
            this.shatterWithSparks(serverLevel);
            this.discard();
         }
      }
   }

   private void handleLivingHit(ServerLevel serverLevel, LivingEntity living, Vec3 vel) {
      if (living instanceof Player player && player.isBlocking()) {
         Vec3 look = player.getLookAngle();
         Vec3 incoming = vel.lengthSqr() > 1.0E-4 ? vel.normalize() : Vec3.ZERO;
         if (look.dot(incoming) < -0.15) {
            this.playSound(SoundEvents.SHIELD_BLOCK.value(), 1.0F, 1.15F);
            player.getUseItem().hurtAndBreak(2, player, EquipmentSlot.OFFHAND);
            this.shatterWithSparks(serverLevel);
            this.discard();
            return;
         }
      }

      LivingEntity owner = this.getOwnerEntity(serverLevel);
      boolean deflectedIntoOwner = this.isDeflected() && owner != null && living.getUUID().equals(owner.getUUID());
      float hitDmg = deflectedIntoOwner ? this.damage * 1.45F : this.damage;
      Vec3 preHitVel = living.getDeltaMovement();
      DamageSource ds = owner != null ? this.damageSources().indirectMagic(this, owner) : this.damageSources().magic();
      if (this.friendly) {
         living.invulnerableTime = 0;
      }

      boolean hurt = living.hurtServer(serverLevel, ds, hitDmg);
      if (this.friendly && hurt) {
         living.invulnerableTime = 0;
         living.hurtServer(serverLevel, ds, this.damage * 0.35F);
      }

      if (hurt) {
         Vec3 kbDelta = living.getDeltaMovement().subtract(preHitVel);
         living.setDeltaMovement(preHitVel.add(kbDelta.scale(0.2)));
         living.hurtMarked = true;
      }

      serverLevel.sendParticles(
         this.isEmpowered() ? XuanhuanParticles.EMBER_SPARK.get() : ParticleTypes.ELECTRIC_SPARK,
         living.getX(),
         living.getY() + living.getBbHeight() * 0.5,
         living.getZ(),
         8,
         0.3,
         0.3,
         0.3,
         0.14
      );
      this.playSound(SoundEvents.PLAYER_ATTACK_CRIT, 0.65F, 1.45F);
      if (deflectedIntoOwner) {
         this.shatterWithSparks(serverLevel);
         this.discard();
      } else {
         this.pierceCount++;
         this.recentHitCooldowns.put(living.getUUID(), this.lifeTicks + 14);
         this.pierceCurveTicks = 11;
         this.curveSign = -this.curveSign;
         if (this.pierceCount >= this.maxPierces) {
            this.shatterWithSparks(serverLevel);
            this.discard();
         }
      }
   }

   private boolean canHitEntity(Entity e) {
      return this.level() instanceof ServerLevel level
         && this.isEligibleTarget(e, this.getOwnerEntity(level))
         && !this.recentHitCooldowns.containsKey(e.getUUID());
   }

   private boolean isEligibleTarget(Entity entity, LivingEntity owner) {
      if (!(entity instanceof LivingEntity living && living.isAlive() && !living.isSpectator())) {
         return false;
      } else if (this.friendly) {
         return owner instanceof Player player && isHostileTo(player, living);
      } else if (living instanceof Player player && player.isCreative()) {
         return false;
      } else if (this.ownerUuid != null && this.ownerUuid.equals(living.getUUID())) {
         return this.isDeflected() && !(owner instanceof CultivationSettlerEntity) && !(owner instanceof Player);
      } else if (owner instanceof CultivationSettlerEntity settler) {
         return !(living instanceof CultivationSettlerEntity) && !owner.isAlliedTo(living)
            ? living == settler.getCombatTarget()
               || living instanceof Monster monster && (settler.getRole().proactivelyGuards() || monster.getTarget() == settler)
            : false;
      } else {
         if (owner instanceof Player) {
            if (owner.isAlliedTo(living)) {
               return false;
            }

            if (living instanceof TamableAnimal tame && tame.isTame()) {
               LivingEntity tameOwner = tame.getOwner();
               if (tameOwner == owner || tameOwner != null && owner.isAlliedTo(tameOwner)) {
                  return false;
               }
            }
         }

         return true;
      }
   }

   private LivingEntity resolveTarget(ServerLevel level) {
      LivingEntity owner = this.getOwnerEntity(level);
      if (this.targetUuid != null && level.getEntity(this.targetUuid) instanceof LivingEntity le && this.isEligibleTarget(le, owner)) {
         return le;
      } else {
         this.targetUuid = null;
         LivingEntity combatTarget = owner instanceof CultivationSettlerEntity settler
            ? settler.getCombatTarget()
            : (owner instanceof Mob mob ? mob.getTarget() : null);
         if (combatTarget != null && this.isEligibleTarget(combatTarget, owner)) {
            this.targetUuid = combatTarget.getUUID();
            return combatTarget;
         } else {
            AABB box = this.getBoundingBox().inflate(18.0);
            List<LivingEntity> candidates = level.getEntitiesOfClass(
               LivingEntity.class,
               box,
               e -> this.isEligibleTarget(e, owner)
                  && (this.friendly || !(e instanceof AstralSovereignEntity))
                  && (this.ownerUuid == null || !this.ownerUuid.equals(e.getUUID()))
            );
            LivingEntity best = null;
            double bestDist = Double.MAX_VALUE;

            for (LivingEntity c : candidates) {
               double d = c.distanceToSqr(this);
               if (d < bestDist) {
                  bestDist = d;
                  best = c;
               }
            }

            if (best != null) {
               this.targetUuid = best.getUUID();
            }

            return best;
         }
      }
   }

   private LivingEntity getOwnerEntity(ServerLevel level) {
      if (this.ownerUuid == null) {
         return null;
      } else {
         return level.getEntity(this.ownerUuid) instanceof LivingEntity le ? le : null;
      }
   }

   private void shatterWithSparks(ServerLevel level) {
      level.sendParticles(XuanhuanParticles.QI_RING.get(), this.getX(), this.getY(), this.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
      level.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY(), this.getZ(), 6, 0.25, 0.25, 0.25, 0.08);
   }

   private void updateRotationFromVelocity(Vec3 v) {
      double horiz = Math.sqrt(v.x * v.x + v.z * v.z);
      this.setYRot((float)(Mth.atan2(v.x, v.z) * 180.0F / (float)Math.PI));
      this.setXRot((float)(Mth.atan2(v.y, horiz) * 180.0F / (float)Math.PI));
      this.yRotO = this.getYRot();
      this.xRotO = this.getXRot();
   }

   @Override
   protected void readAdditionalSaveData(ValueInput input) {
      this.lifeTicks = input.getIntOr("LifeTicks", 0);
      this.maxLifetime = input.getIntOr("MaxLifetime", 115);
      this.pierceCount = input.getIntOr("PierceCount", 0);
      this.maxPierces = input.getIntOr("MaxPierces", 3);
      this.damage = input.getFloatOr("Damage", 5.0F);
      this.friendly = input.getBooleanOr("Friendly", false);
      if (this.friendly) {
         this.ownerUuid = input.read("FriendlyOwner", UUIDUtil.CODEC).orElse(null);
         this.launchDelay = 0;
      }

      this.entityData.set(DATA_EMPOWERED, input.getBooleanOr("Empowered", false));
   }

   @Override
   protected void addAdditionalSaveData(ValueOutput output) {
      output.putInt("LifeTicks", this.lifeTicks);
      output.putInt("MaxLifetime", this.maxLifetime);
      output.putInt("PierceCount", this.pierceCount);
      output.putInt("MaxPierces", this.maxPierces);
      output.putFloat("Damage", this.damage);
      output.putBoolean("Friendly", this.friendly);
      if (this.friendly && this.ownerUuid != null) {
         output.store("FriendlyOwner", UUIDUtil.CODEC, this.ownerUuid);
      }

      output.putBoolean("Empowered", this.isEmpowered());
   }
}
