package com.xxsx.earth.xuanxue.entity;

import com.xxsx.earth.xuanxue.XuanhuanEarth;
import com.xxsx.earth.xuanxue.XuanhuanEffects;
import com.xxsx.earth.xuanxue.XuanhuanJourney;
import com.xxsx.earth.xuanxue.particle.XuanhuanParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.jspecify.annotations.Nullable;

public abstract class ContractableSpiritBeastEntity extends TamableAnimal {
   public static final int MAX_AFFINITY = 100;
   public static final int CONTRACT_AFFINITY = 30;
   public static final int FEED_AFFINITY_STEP = 10;
   private static final EntityDataAccessor<Integer> DATA_AFFINITY = SynchedEntityData.defineId(ContractableSpiritBeastEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Byte> DATA_MODE = SynchedEntityData.defineId(ContractableSpiritBeastEntity.class, EntityDataSerializers.BYTE);
   public static final int MAX_RANK = 5;
   private static final int[] RANK_XP = new int[]{0, 20, 55, 110, 190, 300};
   private static final EntityDataAccessor<Integer> DATA_RANK = SynchedEntityData.defineId(ContractableSpiritBeastEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> DATA_RANK_XP = SynchedEntityData.defineId(ContractableSpiritBeastEntity.class, EntityDataSerializers.INT);
   private final ContractableSpiritBeastEntity.Kind kind;
   private double baseHealth;
   private double baseAttack;
   private double baseArmor;
   private int speciesArtCooldown = 30;
   private int dodgeCooldown = 0;

   protected ContractableSpiritBeastEntity(EntityType<? extends ContractableSpiritBeastEntity> type, Level level, ContractableSpiritBeastEntity.Kind kind) {
      super(type, level);
      this.kind = kind;
      this.setTame(false, false);
      this.captureBaseAttributes();
   }

   private void captureBaseAttributes() {
      AttributeInstance health = this.getAttribute(Attributes.MAX_HEALTH);
      AttributeInstance attack = this.getAttribute(Attributes.ATTACK_DAMAGE);
      AttributeInstance armor = this.getAttribute(Attributes.ARMOR);
      this.baseHealth = health == null ? 20.0 : health.getBaseValue();
      this.baseAttack = attack == null ? 2.0 : attack.getBaseValue();
      this.baseArmor = armor == null ? 0.0 : armor.getBaseValue();
   }

   public static Builder createAttributes(double health, double speed, double attack, double armor, double knockbackResistance) {
      return Animal.createAnimalAttributes()
         .add(Attributes.MAX_HEALTH, health)
         .add(Attributes.MOVEMENT_SPEED, speed)
         .add(Attributes.ATTACK_DAMAGE, attack)
         .add(Attributes.ARMOR, armor)
         .add(Attributes.KNOCKBACK_RESISTANCE, knockbackResistance)
         .add(Attributes.FOLLOW_RANGE, 30.0)
         .add(Attributes.STEP_HEIGHT, 1.1)
         .add(Attributes.SAFE_FALL_DISTANCE, 12.0);
   }

   public static boolean checkSpawnRules(
      EntityType<? extends ContractableSpiritBeastEntity> type, LevelAccessor level, EntitySpawnReason reason, BlockPos pos, RandomSource random
   ) {
      return Animal.checkAnimalSpawnRules(type, level, reason, pos, random);
   }

   @Override
   protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
      super.defineSynchedData(builder);
      builder.define(DATA_AFFINITY, 0);
      builder.define(DATA_MODE, (byte)ContractableSpiritBeastEntity.CompanionMode.FOLLOW.id());
      builder.define(DATA_RANK, 1);
      builder.define(DATA_RANK_XP, 0);
   }

   @Override
   protected void addAdditionalSaveData(ValueOutput output) {
      super.addAdditionalSaveData(output);
      output.putInt("SpiritAffinity", this.getAffinity());
      output.putInt("CompanionMode", this.getCompanionMode().id());
      output.putInt("BeastRank", this.getRank());
      output.putInt("BeastRankXp", this.getRankXp());
   }

   @Override
   protected void readAdditionalSaveData(ValueInput input) {
      super.readAdditionalSaveData(input);
      this.setAffinity(input.getIntOr("SpiritAffinity", 0));
      this.setCompanionMode(ContractableSpiritBeastEntity.CompanionMode.byId(input.getIntOr("CompanionMode", 0)));
      this.setRank(input.getIntOr("BeastRank", 1));
      this.setRankXp(input.getIntOr("BeastRankXp", 0));
      this.applyRankAttributes();
   }

   @Override
   protected void registerGoals() {
      this.goalSelector.addGoal(0, new FloatGoal(this));
      this.goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
      this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.08, true));
      this.goalSelector.addGoal(3, new ContractableSpiritBeastEntity.ModeAwareFollowOwnerGoal(this, 1.15, 9.0F, 2.2F));
      this.goalSelector.addGoal(4, new BreedGoal(this, 1.0));
      this.goalSelector.addGoal(5, new TemptGoal(this, 1.12, this::isTameFood, false));
      this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.92));
      this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 9.0F));
      this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));
      this.targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
      this.targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
      this.targetSelector.addGoal(3, new HurtByTargetGoal(this));
   }

   @Override
   public void setTarget(@Nullable LivingEntity target) {
      if (!(target instanceof Player player && (player.isCreative() || player.isSpectator()))) {
         super.setTarget(target);
      } else {
         super.setTarget(null);
      }
   }

   @Override
   public InteractionResult mobInteract(Player player, InteractionHand hand) {
      ItemStack stack = player.getItemInHand(hand);
      if (!this.isTame()) {
         if (this.isTameFood(stack)) {
            if (!this.level().isClientSide()) {
               stack.consume(1, player);
               this.setAffinity(Math.min(30, this.getAffinity() + 10));
               if (this.level() instanceof ServerLevel serverLevel) {
                  XuanhuanEffects.qiRise(serverLevel, this.position().add(0.0, this.getBbHeight() * 0.5, 0.0), 0.55, 10, 0.025);
                  serverLevel.sendParticles(
                     XuanhuanParticles.QI_SPARK.get(), this.getX(), this.getY() + this.getBbHeight() * 0.75, this.getZ(), 5, 0.3, 0.25, 0.3, 0.02
                  );
               }

               player.sendSystemMessage(Component.translatable("message.earth_xuanxue.beast.affinity", this.getAffinity(), 30));
            }

            return this.level().isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
         }

         if (stack.is(XuanhuanEarth.SPIRIT_BEAST_SEAL.get())) {
            if (!this.level().isClientSide()) {
               if (this.getAffinity() < 30) {
                  player.sendSystemMessage(Component.translatable("message.earth_xuanxue.beast.affinity_required", this.getAffinity(), 30));
                  return InteractionResult.FAIL;
               }

               if (!EventHooks.onAnimalTame(this, player)) {
                  stack.consume(1, player);
                  this.tame(player);
                  this.setCompanionMode(ContractableSpiritBeastEntity.CompanionMode.FOLLOW);
                  this.setHealth(this.getMaxHealth());
                  this.navigation.stop();
                  this.setTarget(null);
                  this.level().broadcastEntityEvent(this, (byte)7);
                  player.sendSystemMessage(Component.translatable("message.earth_xuanxue.beast.contracted", this.getDisplayName()));
                  if (player instanceof ServerPlayer serverPlayer) {
                     XuanhuanJourney.complete(serverPlayer, XuanhuanJourney.Milestone.BEAST_CONTRACT);
                  }
               }
            }

            return this.level().isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
         }
      } else if (this.isOwnedBy(player)) {
         if (stack.is(XuanhuanEarth.SPIRIT_CRYSTAL_SHARD.get()) && this.getRank() < 5) {
            if (!this.level().isClientSide()) {
               stack.consume(1, player);
               boolean promoted = this.addRankExperience(12);
               if (this.level() instanceof ServerLevel serverLevel) {
                  XuanhuanEffects.qiRise(serverLevel, this.position().add(0.0, this.getBbHeight() * 0.5, 0.0), 0.7, 12, 0.03);
               }

               if (promoted) {
                  player.sendSystemMessage(
                     Component.translatable("message.earth_xuanxue.beast.rank_up", this.getDisplayName(), this.rankName(), this.getRank())
                  );
               } else {
                  player.sendSystemMessage(
                     Component.translatable(
                        "message.earth_xuanxue.beast.rank_progress", this.getDisplayName(), this.rankName(), this.getRankXp(), this.getRankXpNeeded()
                     )
                  );
               }
            }

            return this.level().isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
         }

         if (this.isTameFood(stack) && (this.getHealth() < this.getMaxHealth() || this.getAffinity() < 100)) {
            if (!this.level().isClientSide()) {
               stack.consume(1, player);
               this.setAffinity(Math.min(100, this.getAffinity() + 10));
               this.heal(5.0F);
            }

            return this.level().isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
         }

         if (stack.isEmpty()) {
            if (!this.level().isClientSide()) {
               this.setCompanionMode(this.getCompanionMode().next());
               player.sendSystemMessage(
                  Component.translatable("message.earth_xuanxue.beast.mode", Component.translatable(this.getCompanionMode().translationKey()))
               );
            }

            return this.level().isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
         }
      }

      return super.mobInteract(player, hand);
   }

   @Override
   public boolean isFood(ItemStack stack) {
      if (stack.is(XuanhuanEarth.SPIRIT_GRASS.get())) {
         return true;
      } else {
         return switch (this.kind) {
            case SPIRIT_FOX -> stack.is(Items.GLOW_BERRIES);
            case WIND_WOLF -> stack.is(Items.ROTTEN_FLESH);
            case STONEHORN_GOAT -> stack.is(Items.HAY_BLOCK);
            case CRYSTAL_TURTLE -> stack.is(Items.PRISMARINE_SHARD);
            case EMBER_CRANE -> stack.is(Items.BLAZE_POWDER);
         };
      }
   }

   public boolean isTameFood(ItemStack stack) {
      if (!stack.is(XuanhuanEarth.SPIRIT_GRASS.get()) && !stack.is(XuanhuanEarth.SPIRIT_HERB.get())) {
         return switch (this.kind) {
            case SPIRIT_FOX -> stack.is(Items.SWEET_BERRIES);
            case WIND_WOLF -> stack.is(Items.BONE);
            case STONEHORN_GOAT -> stack.is(Items.WHEAT);
            case CRYSTAL_TURTLE -> stack.is(Items.SEAGRASS);
            case EMBER_CRANE -> stack.is(Items.COOKED_CHICKEN);
         };
      } else {
         return true;
      }
   }

   public @Nullable ContractableSpiritBeastEntity getBreedOffspring(ServerLevel level, AgeableMob partner) {
      if (this.getType().create(level, EntitySpawnReason.BREEDING) instanceof ContractableSpiritBeastEntity beast) {
         if (this.isTame()) {
            beast.setOwnerReference(this.getOwnerReference());
            beast.setTame(true, true);
            beast.setCompanionMode(ContractableSpiritBeastEntity.CompanionMode.FOLLOW);
         }

         return beast;
      } else {
         return null;
      }
   }

   @Override
   public void aiStep() {
      super.aiStep();
      if (this.level().isClientSide()) {
         if (this.tickCount % this.kind.particleInterval() == 0 && this.random.nextFloat() < 0.8F) {
            this.level().addParticle(this.kind.particle(), this.getRandomX(0.7), this.getRandomY() + 0.08, this.getRandomZ(0.7), 0.0, 0.018, 0.0);
         }

         if (this.isTame() && this.tickCount % 26 == 0) {
            XuanhuanEffects.beastAura(this.level(), this.position().add(0.0, this.getBbHeight() * 0.6, 0.0), this.kind);
         }

         if (this.hurtTime == this.hurtDuration && this.hurtDuration > 0) {
            for (int i = 0; i < 6; i++) {
               this.level()
                  .addParticle(
                     XuanhuanParticles.BLOOD_MOTE.get(),
                     this.getRandomX(0.5),
                     this.getRandomY(),
                     this.getRandomZ(0.5),
                     (this.random.nextDouble() - 0.5) * 0.05,
                     0.02,
                     (this.random.nextDouble() - 0.5) * 0.05
                  );
            }
         }
      }
   }

   @Override
   public void tick() {
      super.tick();
      if (this.level() instanceof ServerLevel serverLevel) {
         if (this.speciesArtCooldown > 0) {
            this.speciesArtCooldown--;
         }

         if (this.dodgeCooldown > 0) {
            this.dodgeCooldown--;
         }

         if (this.tickCount % 100 == 0
            && this.isTame()
            && this.getCompanionMode() != ContractableSpiritBeastEntity.CompanionMode.ROAM
            && this.getOwner() instanceof ServerPlayer owner
            && this.distanceToSqr(owner) <= 196.0) {
            this.applyOwnerSupport(owner);
         }

         LivingEntity target = this.getTarget();
         if (target != null && target.isAlive() && !this.isInSittingPose()) {
            if (this.horizontalCollision && this.onGround()) {
               this.getJumpControl().jump();
            }

            if (this.speciesArtCooldown <= 0) {
               this.performActiveSpeciesCombatSkill(serverLevel, target);
            }
         }
      }
   }

   private void performActiveSpeciesCombatSkill(ServerLevel level, LivingEntity target) {
      double distSqr = this.distanceToSqr(target);
      double rankBonus = 1.0 + (this.getRank() - 1) * 0.22;
      Vec3 toTarget = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0).subtract(this.position().add(0.0, this.getBbHeight() * 0.55, 0.0));
      double horizDist = Math.max(0.05, toTarget.horizontalDistance());
      switch (this.kind) {
         case SPIRIT_FOX:
            if (distSqr >= 12.0 && distSqr <= 196.0) {
               emitBeastRay(
                  level,
                  this.position().add(0.0, 0.55, 0.0),
                  target.position().add(0.0, target.getBbHeight() * 0.5, 0.0),
                  ParticleTypes.SOUL_FIRE_FLAME,
                  XuanhuanParticles.QI_SPARK.get()
               );
               target.hurtServer(level, level.damageSources().indirectMagic(this, this), (float)(4.2 * rankBonus));
               target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 0));
               target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 80, 0));
               this.playSound(SoundEvents.FIRECHARGE_USE, 0.75F, 1.45F);
               this.speciesArtCooldown = 62;
            } else if (distSqr < 9.0 && this.dodgeCooldown <= 0 && this.hurtTime > 0) {
               Vec3 side = new Vec3(-toTarget.z / horizDist, 0.0, toTarget.x / horizDist).scale(this.random.nextBoolean() ? 0.65 : -0.65);
               this.setDeltaMovement(side.x, 0.34, side.z);
               this.needsSync = true;
               level.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 0.4, this.getZ(), 8, 0.3, 0.25, 0.3, 0.04);
               this.dodgeCooldown = 70;
               this.speciesArtCooldown = 28;
            }
            break;
         case WIND_WOLF:
            if (distSqr >= 12.0 && distSqr <= 121.0) {
               this.setDeltaMovement(toTarget.x / horizDist * 0.92, 0.42, toTarget.z / horizDist * 0.92);
               this.needsSync = true;
               this.addEffect(new MobEffectInstance(MobEffects.SPEED, 60, 1, true, false, false));
               level.sendParticles(XuanhuanParticles.QI_RING.get(), this.getX(), this.getY() + 0.35, this.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
               level.sendParticles(ParticleTypes.SWEEP_ATTACK, this.getX(), this.getY() + 0.55, this.getZ(), 3, 0.35, 0.15, 0.35, 0.0);
               this.playSound(SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 0.9F, 1.25F);
               this.speciesArtCooldown = 68;
            }
            break;
         case STONEHORN_GOAT:
            if (distSqr >= 10.0 && distSqr <= 100.0 && this.onGround()) {
               this.setDeltaMovement(toTarget.x / horizDist * 1.05, 0.24, toTarget.z / horizDist * 1.05);
               this.needsSync = true;
               level.sendParticles(XuanhuanParticles.SEAL_RING.get(), this.getX(), this.getY() + 0.15, this.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
               this.playSound(SoundEvents.ANVIL_LAND, 0.75F, 0.85F);
               this.speciesArtCooldown = 78;
            } else if (distSqr <= 16.0) {
               level.sendParticles(XuanhuanParticles.SEAL_RING.get(), this.getX(), this.getY() + 0.15, this.getZ(), 1, 0.0, 0.0, 0.0, 0.0);

               for (LivingEntity foe : level.getEntitiesOfClass(
                  LivingEntity.class,
                  this.getBoundingBox().inflate(4.0, 1.5, 4.0),
                  e -> e != this && e.isAlive() && !this.isAlliedTo(e) && e != this.getOwner()
               )) {
                  foe.hurtServer(level, level.damageSources().mobAttack(this), (float)(4.5 * rankBonus));
                  foe.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 1));
               }

               this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.55F, 0.72F);
               this.speciesArtCooldown = 92;
            }
            break;
         case CRYSTAL_TURTLE:
            if (distSqr <= 144.0) {
               emitBeastRay(
                  level,
                  this.position().add(0.0, 0.5, 0.0),
                  target.position().add(0.0, target.getBbHeight() * 0.5, 0.0),
                  ParticleTypes.END_ROD,
                  ParticleTypes.SNOWFLAKE
               );
               target.hurtServer(level, level.damageSources().indirectMagic(this, this), (float)(4.0 * rankBonus));
               target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 70, 1));
               this.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 80, 1, true, false, false));
               this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.15F);
               this.speciesArtCooldown = 74;
            }
            break;
         case EMBER_CRANE:
            if (distSqr >= 10.0 && distSqr <= 225.0) {
               if (this.onGround()) {
                  this.setDeltaMovement(toTarget.x / horizDist * 0.42, 0.56, toTarget.z / horizDist * 0.42);
                  this.needsSync = true;
               }

               Vec3 start = this.position().add(0.0, 0.95, 0.0);
               Vec3 norm = toTarget.lengthSqr() > 0.01 ? toTarget.normalize() : new Vec3(0.0, 0.0, 1.0);

               for (int i = -1; i <= 1; i++) {
                  Vec3 rayDir = norm.yRot(i * 0.14F);
                  emitBeastRay(level, start, start.add(rayDir.scale(Math.min(11.0, horizDist + 1.5))), ParticleTypes.FLAME, XuanhuanParticles.EMBER_SPARK.get());
               }

               target.hurtServer(level, level.damageSources().indirectMagic(this, this), (float)(4.6 * rankBonus));
               target.igniteForSeconds(3.0F);
               this.playSound(SoundEvents.FIRECHARGE_USE, 0.85F, 1.25F);
               this.speciesArtCooldown = 66;
            }
      }
   }

   private static void emitBeastRay(ServerLevel level, Vec3 start, Vec3 end, ParticleOptions p1, ParticleOptions p2) {
      Vec3 dir = end.subtract(start);
      double len = dir.length();
      if (!(len <= 0.1)) {
         Vec3 step = dir.scale(0.55 / len);
         int steps = Math.min(28, (int)(len / 0.55));

         for (int i = 1; i <= steps; i++) {
            Vec3 p = start.add(step.scale(i));
            level.sendParticles(p1, p.x, p.y, p.z, 1, 0.04, 0.04, 0.04, 0.01);
            if (i % 2 == 0) {
               level.sendParticles(p2, p.x, p.y, p.z, 1, 0.04, 0.04, 0.04, 0.01);
            }
         }
      }
   }

   @Override
   public boolean doHurtTarget(ServerLevel level, Entity target) {
      boolean hit = super.doHurtTarget(level, target);
      if (hit) {
         this.triggerSpeciesCombatArt(level, target);
      }

      if (hit && this.isTame() && this.getRank() < 5 && this.random.nextFloat() < 0.35F) {
         boolean promoted = this.addRankExperience(3);
         if (promoted && this.getOwner() instanceof ServerPlayer owner) {
            owner.sendSystemMessage(Component.translatable("message.earth_xuanxue.beast.rank_up", this.getDisplayName(), this.rankName(), this.getRank()));
         }
      }

      return hit;
   }

   private void triggerSpeciesCombatArt(ServerLevel level, Entity target) {
      Vec3 pos = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
      switch (this.kind) {
         case SPIRIT_FOX:
            level.sendParticles(XuanhuanParticles.SEAL_RING.get(), pos.x, pos.y, pos.z, 1, 0.0, 0.0, 0.0, 0.0);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pos.x, pos.y, pos.z, 10, 0.5, 0.4, 0.5, 0.04);
            if (target instanceof LivingEntity le) {
               le.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 0));
               le.addEffect(new MobEffectInstance(MobEffects.GLOWING, 80, 0));
            }
            break;
         case WIND_WOLF:
            level.sendParticles(XuanhuanParticles.QI_RING.get(), pos.x, pos.y, pos.z, 1, 0.0, 0.0, 0.0, 0.0);
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, pos.x, pos.y + 0.2, pos.z, 3, 0.4, 0.2, 0.4, 0.0);
            this.addEffect(new MobEffectInstance(MobEffects.SPEED, 60, 1, true, false, false));
            break;
         case STONEHORN_GOAT:
            level.sendParticles(XuanhuanParticles.SEAL_RING.get(), this.getX(), this.getY() + 0.15, this.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
            level.sendParticles(XuanhuanParticles.EMBER_SPARK.get(), pos.x, pos.y, pos.z, 14, 0.65, 0.35, 0.65, 0.08);
            Vec3 dir = target.position().subtract(this.position());
            double len = Math.max(0.01, dir.horizontalDistance());
            target.push(dir.x / len * 0.85, 0.38, dir.z / len * 0.85);
            target.hurtMarked = true;
            break;
         case CRYSTAL_TURTLE:
            level.sendParticles(XuanhuanParticles.QI_RING.get(), this.getX(), this.getY() + 0.5, this.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
            level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 12, 0.6, 0.4, 0.6, 0.05);
            this.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 80, 0, true, false, false));
            break;
         case EMBER_CRANE:
            level.sendParticles(ParticleTypes.FLAME, pos.x, pos.y, pos.z, 16, 0.55, 0.45, 0.55, 0.06);
            level.sendParticles(XuanhuanParticles.EMBER_SPARK.get(), pos.x, pos.y, pos.z, 10, 0.5, 0.4, 0.5, 0.05);
            target.igniteForSeconds(3.0F);
      }
   }

   private void applyOwnerSupport(ServerPlayer owner) {
      switch (this.kind) {
         case SPIRIT_FOX:
            owner.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 140, 0, true, false, true));
            break;
         case WIND_WOLF:
            owner.addEffect(new MobEffectInstance(MobEffects.SPEED, 140, 0, true, false, true));
            break;
         case STONEHORN_GOAT:
            owner.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 140, 0, true, false, true));
            break;
         case CRYSTAL_TURTLE:
            owner.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 140, 0, true, false, true));
            break;
         case EMBER_CRANE:
            owner.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 140, 0, true, false, true));
      }
   }

   public ContractableSpiritBeastEntity.Kind kind() {
      return this.kind;
   }

   public int getRank() {
      return this.entityData.get(DATA_RANK);
   }

   public void setRank(int rank) {
      this.entityData.set(DATA_RANK, Math.max(1, Math.min(5, rank)));
   }

   public int getRankXp() {
      return this.entityData.get(DATA_RANK_XP);
   }

   public void setRankXp(int xp) {
      this.entityData.set(DATA_RANK_XP, Math.max(0, xp));
   }

   public int getRankXpNeeded() {
      int rank = this.getRank();
      return rank >= 5 ? 0 : RANK_XP[rank];
   }

   public boolean addRankExperience(int amount) {
      if (amount > 0 && this.getRank() < 5) {
         int previous = this.getRank();
         int xp = this.getRankXp() + amount;

         int rank;
         for (rank = previous; rank < 5 && xp >= RANK_XP[rank]; rank++) {
            xp -= RANK_XP[rank];
         }

         this.setRank(rank);
         this.setRankXp(rank >= 5 ? 0 : xp);
         this.applyRankAttributes();
         if (rank > previous) {
            this.setHealth(this.getMaxHealth());
         }

         return rank > previous;
      } else {
         return false;
      }
   }

   public void applyRankAttributes() {
      AttributeInstance health = this.getAttribute(Attributes.MAX_HEALTH);
      AttributeInstance attack = this.getAttribute(Attributes.ATTACK_DAMAGE);
      AttributeInstance armor = this.getAttribute(Attributes.ARMOR);
      if (this.baseHealth <= 0.0) {
         this.captureBaseAttributes();
      }

      double step = this.getRank() - 1;
      if (health != null) {
         health.setBaseValue(this.baseHealth + step * 3.0);
      }

      if (attack != null) {
         attack.setBaseValue(this.baseAttack + step * 0.8);
      }

      if (armor != null) {
         armor.setBaseValue(this.baseArmor + step * 1.2);
      }
   }

   public Component rankName() {
      return Component.translatable("beast_rank.earth_xuanxue." + this.getRank());
   }

   public int getAffinity() {
      return this.entityData.get(DATA_AFFINITY);
   }

   public void setAffinity(int affinity) {
      this.entityData.set(DATA_AFFINITY, Math.max(0, Math.min(100, affinity)));
   }

   public ContractableSpiritBeastEntity.CompanionMode getCompanionMode() {
      return ContractableSpiritBeastEntity.CompanionMode.byId(this.entityData.get(DATA_MODE));
   }

   @Override
   public Component getName() {
      Component base = super.getName();
      return (Component)(!this.isTame() ? base : Component.empty().append(base).append(Component.literal(" ")).append(this.rankName()));
   }

   public void setCompanionMode(ContractableSpiritBeastEntity.CompanionMode mode) {
      this.entityData.set(DATA_MODE, (byte)mode.id());
      this.setOrderedToSit(mode == ContractableSpiritBeastEntity.CompanionMode.GUARD);
      this.setInSittingPose(mode == ContractableSpiritBeastEntity.CompanionMode.GUARD);
      if (mode != ContractableSpiritBeastEntity.CompanionMode.FOLLOW) {
         this.navigation.stop();
      }
   }

   @Override
   protected SoundEvent getAmbientSound() {
      return switch (this.kind) {
         case SPIRIT_FOX -> SoundEvents.FOX_AMBIENT;
         case WIND_WOLF -> SoundEvents.BREEZE_IDLE_GROUND;
         case STONEHORN_GOAT -> SoundEvents.GOAT_AMBIENT;
         case CRYSTAL_TURTLE -> SoundEvents.TURTLE_AMBIENT_LAND;
         case EMBER_CRANE -> SoundEvents.PARROT_AMBIENT;
      };
   }

   @Override
   protected SoundEvent getHurtSound(DamageSource source) {
      return switch (this.kind) {
         case SPIRIT_FOX -> SoundEvents.FOX_HURT;
         case WIND_WOLF -> SoundEvents.BREEZE_HURT;
         case STONEHORN_GOAT -> SoundEvents.GOAT_HURT;
         case CRYSTAL_TURTLE -> SoundEvents.TURTLE_HURT;
         case EMBER_CRANE -> SoundEvents.PARROT_HURT;
      };
   }

   @Override
   protected SoundEvent getDeathSound() {
      return switch (this.kind) {
         case SPIRIT_FOX -> SoundEvents.FOX_DEATH;
         case WIND_WOLF -> SoundEvents.BREEZE_DEATH;
         case STONEHORN_GOAT -> SoundEvents.GOAT_DEATH;
         case CRYSTAL_TURTLE -> SoundEvents.TURTLE_DEATH;
         case EMBER_CRANE -> SoundEvents.PARROT_DEATH;
      };
   }

   public static enum CompanionMode {
      FOLLOW(0, "message.earth_xuanxue.beast.mode.follow"),
      GUARD(1, "message.earth_xuanxue.beast.mode.guard"),
      ROAM(2, "message.earth_xuanxue.beast.mode.roam");

      private final int id;
      private final String translationKey;

      private CompanionMode(int id, String translationKey) {
         this.id = id;
         this.translationKey = translationKey;
      }

      public int id() {
         return this.id;
      }

      public String translationKey() {
         return this.translationKey;
      }

      public ContractableSpiritBeastEntity.CompanionMode next() {
         return values()[(this.ordinal() + 1) % values().length];
      }

      public static ContractableSpiritBeastEntity.CompanionMode byId(int id) {
         for (ContractableSpiritBeastEntity.CompanionMode mode : values()) {
            if (mode.id == id) {
               return mode;
            }
         }

         return FOLLOW;
      }
   }

   public static enum Kind {
      SPIRIT_FOX(XuanhuanParticles.QI_MOTE.get(), 16),
      WIND_WOLF(XuanhuanParticles.QI_SPARK.get(), 13),
      STONEHORN_GOAT(XuanhuanParticles.EMBER_SPARK.get(), 18),
      CRYSTAL_TURTLE(XuanhuanParticles.RUNE_GLYPH_B.get(), 15),
      EMBER_CRANE(XuanhuanParticles.EMBER_LEAF.get(), 12);

      private final ParticleOptions particle;
      private final int particleInterval;

      private Kind(ParticleOptions particle, int particleInterval) {
         this.particle = particle;
         this.particleInterval = particleInterval;
      }

      public ParticleOptions particle() {
         return this.particle;
      }

      public int particleInterval() {
         return this.particleInterval;
      }
   }

   private static final class ModeAwareFollowOwnerGoal extends FollowOwnerGoal {
      private final ContractableSpiritBeastEntity beast;

      private ModeAwareFollowOwnerGoal(ContractableSpiritBeastEntity beast, double speed, float startDistance, float stopDistance) {
         super(beast, speed, startDistance, stopDistance);
         this.beast = beast;
      }

      @Override
      public boolean canUse() {
         return this.beast.getCompanionMode() == ContractableSpiritBeastEntity.CompanionMode.FOLLOW && super.canUse();
      }

      @Override
      public boolean canContinueToUse() {
         return this.beast.getCompanionMode() == ContractableSpiritBeastEntity.CompanionMode.FOLLOW && super.canContinueToUse();
      }
   }
}
