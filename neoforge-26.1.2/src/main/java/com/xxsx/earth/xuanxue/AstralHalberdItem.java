package com.xxsx.earth.xuanxue;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.xuanxue.entity.AstralFlyingSwordEntity;
import com.xxsx.earth.xuanxue.particle.XuanhuanParticles;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public class AstralHalberdItem extends Item {
   public static final int COOLDOWN_TICKS = 18;
   public static final int COMBO_WINDOW_TICKS = 90;
   public static final double SWEEP_MAX_RANGE = 12.0;
   public static final float SWEEP_DAMAGE = 18.0F;
   public static final float CLEAVE_DAMAGE = 22.0F;
   public static final float THRUST_DAMAGE = 24.0F;
   public static final int ULTIMATE_COOLDOWN_TICKS = 200;
   private static final String ULTIMATE_READY_AT = "earth_xuanxue.halberd_ultimate_ready_at";
   private static final String MELEE_HITS = "earth_xuanxue.halberd_melee_hits";
   private static final Map<UUID, AstralHalberdItem.ComboMemory> PLAYER_COMBOS = new HashMap<>();

   public AstralHalberdItem(Properties properties) {
      super(properties.attributes(createHalberdAttributes()));
   }

   public static ItemAttributeModifiers createHalberdAttributes() {
      return ItemAttributeModifiers.builder()
         .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 15.0, Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
         .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -2.2, Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
         .add(
            Attributes.ENTITY_INTERACTION_RANGE,
            new AttributeModifier(XuanhuanEarth.id("halberd_reach"), 1.5, Operation.ADD_VALUE),
            EquipmentSlotGroup.MAINHAND
         )
         .build();
   }

   public static double powerMultiplier(Player player) {
      double realmMult = 1.0 + ArcanaPower.getRealm(player) * 0.15;
      double artMult = TechniqueBonusPolicy.weaponDamageMultiplier(player);
      return realmMult * artMult;
   }

   @Override
   public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
      super.hurtEnemy(stack, target, attacker);
      if (attacker instanceof Player player && attacker.level() instanceof ServerLevel serverLevel) {
         float mult = (float)powerMultiplier(player);
         target.invulnerableTime = 0;
         target.hurtServer(serverLevel, serverLevel.damageSources().indirectMagic(attacker, attacker), 3.5F * mult);
         target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60));
         ArcanaPower.setCurrentMana(player, ArcanaPower.getCurrentMana(player) + 4.0 + TechniqueBonusPolicy.weaponCritManaGain(player));
         int hits = player.getPersistentData().getIntOr("earth_xuanxue.halberd_melee_hits", 0) + 1;
         player.getPersistentData().putInt("earth_xuanxue.halberd_melee_hits", hits % 3);
         if (hits >= 3) {
            Vec3 center = player.position().add(0.0, 0.9, 0.0);
            serverLevel.sendParticles(XuanhuanParticles.QI_RING.get(), center.x, center.y, center.z, 1, 0.0, 0.0, 0.0, 0.0);

            for (int i = 0; i < 28; i++) {
               double angle = i * Math.PI / 14.0;
               serverLevel.sendParticles(
                  XuanhuanParticles.QI_SPARK.get(), center.x + Math.cos(angle) * 3.5, center.y, center.z + Math.sin(angle) * 3.5, 1, 0.03, 0.08, 0.03, 0.02
               );
            }

            for (LivingEntity nearby : serverLevel.getEntitiesOfClass(
               LivingEntity.class,
               player.getBoundingBox().inflate(3.5),
               enemy -> AstralFlyingSwordEntity.isHostileTo(player, enemy) && enemy.distanceToSqr(player) <= 12.25
            )) {
               if (unobstructed(serverLevel, player, nearby.getBoundingBox().getCenter())) {
                  nearby.invulnerableTime = 0;
                  nearby.hurtServer(serverLevel, serverLevel.damageSources().indirectMagic(player, player), 6.0F * mult);
               }
            }
         }

         serverLevel.sendParticles(
            XuanhuanParticles.QI_SPARK.get(), target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ(), 8, 0.35, 0.35, 0.35, 0.08
         );
         serverLevel.sendParticles(ParticleTypes.END_ROD, target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ(), 4, 0.25, 0.25, 0.25, 0.05);
      }
   }

   @Override
   public InteractionResult use(Level level, Player player, InteractionHand hand) {
      if (player.isShiftKeyDown()) {
         return this.useUltimate(level, player, hand);
      } else if (player.getCooldowns().isOnCooldown(player.getItemInHand(hand))) {
         return InteractionResult.FAIL;
      } else {
         player.swing(hand, true);
         if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.CONSUME;
         } else {
            long now = serverLevel.getGameTime();
            AstralHalberdItem.ComboMemory prev = PLAYER_COMBOS.get(player.getUUID());
            int style = prev != null && now <= prev.expiresAtTick() ? prev.nextStep() : 0;
            PLAYER_COMBOS.put(player.getUUID(), new AstralHalberdItem.ComboMemory((style + 1) % 3, now + 90L));
            Vec3 look = player.getLookAngle().normalize();
            Vec3 origin = player.getEyePosition().add(0.0, -0.2, 0.0);
            double maxRange = style == 2 ? 14.0 : 12.0;
            Vec3 desiredEnd = origin.add(look.scale(maxRange));
            BlockHitResult blockHit = serverLevel.clip(new ClipContext(origin, desiredEnd, Block.COLLIDER, Fluid.NONE, player));
            double effectiveRange = blockHit.getType() == Type.BLOCK ? origin.distanceTo(blockHit.getLocation()) : maxRange;
            if (style == 0) {
               this.executeHorizontalStarSweep(serverLevel, player, origin, look, Math.min(effectiveRange, 7.5));
            } else if (style == 1) {
               this.executeAerialDiagonalCleave(serverLevel, player, origin, look, effectiveRange);
            } else {
               this.executeSpiralDragonThrust(serverLevel, player, origin, look, effectiveRange);
            }

            if (style == 1) {
               Vec3 side = new Vec3(-look.z, 0.0, look.x);

               for (int sign : new int[]{-1, 1}) {
                  AstralFlyingSwordEntity.launchFriendly(
                     serverLevel,
                     player,
                     origin.add(side.scale(sign * 0.6)).add(0.0, 0.25, 0.0),
                     look.scale(0.92).add(side.scale(sign * 0.1)),
                     10.0F * (float)powerMultiplier(player)
                  );
               }
            } else if (style == 2) {
               Vec3 horizontal = new Vec3(look.x, 0.0, look.z);
               if (horizontal.lengthSqr() > 1.0E-5) {
                  player.setDeltaMovement(player.getDeltaMovement().add(horizontal.normalize().scale(0.65)));
                  player.hurtMarked = true;
               }

               player.resetFallDistance();
            }
            overlay(player, Component.translatableWithFallback("message.earth_xuanxue.halberd.style." + style, switch (style) {
               case 0 -> "横扫千军星月斩 · Starlight Crescent Sweep";
               case 1 -> "裂空星河劈 · Sky-Splitting Cleave";
               default -> "苍龙贯星刺 · Astral Dragon Thrust";
            }).withStyle(ChatFormatting.AQUA));
            player.getCooldowns().addCooldown(player.getItemInHand(hand), 18);
            return InteractionResult.SUCCESS;
         }
      }
   }

   private InteractionResult useUltimate(Level level, Player player, InteractionHand hand) {
      if (level instanceof ServerLevel serverLevel) {
         long now = serverLevel.getGameTime();
         long readyAt = player.getPersistentData().getLongOr("earth_xuanxue.halberd_ultimate_ready_at", 0L);
         if (now < readyAt) {
            overlay(
               player,
               Component.translatableWithFallback(
                     "message.earth_xuanxue.halberd.ultimate_cooldown", "Astral sword ultimate recharging: %s s", (readyAt - now + 19L) / 20L
                  )
                  .withStyle(ChatFormatting.YELLOW)
            );
            return InteractionResult.FAIL;
         } else if (!ArcanaPower.trySpendMana(player, 35.0)) {
            overlay(
               player,
               Component.translatableWithFallback("message.earth_xuanxue.halberd.need_mana", "The sword ultimate requires 35 mana.")
                  .withStyle(ChatFormatting.YELLOW)
            );
            return InteractionResult.FAIL;
         } else {
            player.getPersistentData().putLong("earth_xuanxue.halberd_ultimate_ready_at", now + 200L);
            player.swing(hand, true);
            Vec3 look = player.getLookAngle().normalize();
            Vec3 forward = new Vec3(look.x, 0.0, look.z);
            forward = forward.lengthSqr() > 1.0E-5 ? forward.normalize() : new Vec3(0.0, 0.0, 1.0);
            Vec3 right = new Vec3(-forward.z, 0.0, forward.x);
            int count = 6 + Math.min(4, ArcanaPower.getRealm(player));
            List<LivingEntity> enemies = serverLevel.getEntitiesOfClass(
               LivingEntity.class,
               player.getBoundingBox().inflate(18.0),
               enemy -> AstralFlyingSwordEntity.isHostileTo(player, enemy)
                  && enemy.distanceToSqr(player) <= 324.0
                  && unobstructed(serverLevel, player, enemy.getBoundingBox().getCenter())
            );
            enemies.sort(Comparator.comparingDouble(enemy -> enemy.distanceToSqr(player)));

            for (int i = 0; i < count; i++) {
               double angle = -1.413716694115407 + (Math.PI * 9.0 / 10.0) * i / (count - 1.0);
               Vec3 spawn = player.getEyePosition()
                  .subtract(forward.scale(0.7))
                  .add(right.scale(Math.sin(angle) * 2.2))
                  .add(0.0, 0.6 + Math.cos(angle) * 1.2, 0.0);
               Vec3 direction = enemies.isEmpty()
                  ? look.add(right.scale(Math.sin(angle) * 0.4)).normalize()
                  : enemies.get(i % enemies.size()).getBoundingBox().getCenter().subtract(spawn).normalize();
               AstralFlyingSwordEntity.launchFriendly(serverLevel, player, spawn, direction.scale(0.92), 14.0F * (float)powerMultiplier(player));
            }

            serverLevel.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 1.2F, 1.2F);
            serverLevel.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 1.4F);
            overlay(player, Component.translatableWithFallback("message.earth_xuanxue.halberd.ultimate", "万剑天罡 · 星陨诛邪").withStyle(ChatFormatting.GOLD));
            return InteractionResult.SUCCESS_SERVER;
         }
      } else {
         return InteractionResult.SUCCESS;
      }
   }

   private static void overlay(Player player, Component message) {
      if (player instanceof ServerPlayer serverPlayer) {
         serverPlayer.sendOverlayMessage(message);
      }
   }

   @Override
   public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
      lines.accept(
         Component.translatableWithFallback(
               "tooltip.earth_xuanxue.halberd.reach", "Mythic polearm · +1.5 blocks melee reach · 16 attack damage · 1.8 attack speed"
            )
            .withStyle(ChatFormatting.GOLD)
      );
      lines.accept(
         Component.translatableWithFallback(
               "tooltip.earth_xuanxue.halberd.melee", "Melee: armor-piercing starlight, Glowing, +4 mana; every third hit releases a shock ring."
            )
            .withStyle(ChatFormatting.AQUA)
      );
      lines.accept(
         Component.translatableWithFallback(
               "tooltip.earth_xuanxue.halberd.combo", "Right-click: Crescent Sweep → Sky Cleave + 2 homing swords → 14-block Dragon Thrust (0.9 s)."
            )
            .withStyle(ChatFormatting.GRAY)
      );
      lines.accept(
         Component.translatableWithFallback(
               "tooltip.earth_xuanxue.halberd.ultimate", "Shift + right-click: 万剑天罡 · 星陨诛邪 · 6–10 homing swords · 35 mana · separate 10 s cooldown."
            )
            .withStyle(ChatFormatting.LIGHT_PURPLE)
      );
      lines.accept(
         Component.translatableWithFallback(
               "tooltip.earth_xuanxue.halberd.scaling", "Damage scales with cultivation realm (+15% per realm) and weapon technique mastery."
            )
            .withStyle(ChatFormatting.DARK_AQUA)
      );
   }

   private void executeHorizontalStarSweep(ServerLevel level, Player player, Vec3 origin, Vec3 look, double range) {
      level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.35F, 0.85F);
      level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.9F, 1.3F);
      Vec3 horiz = new Vec3(look.x, 0.0, look.z);
      horiz = horiz.lengthSqr() > 1.0E-5 ? horiz.normalize() : new Vec3(0.0, 0.0, 1.0);
      Vec3 right = new Vec3(-horiz.z, 0.0, horiz.x);
      Set<LivingEntity> alreadyHit = new HashSet<>();

      for (int rStep = 2; rStep <= (int)Math.floor(range); rStep++) {
         double rad = rStep * 0.95;

         for (int deg = -70; deg <= 70; deg += 10) {
            double a = Math.toRadians(deg);
            Vec3 dir = horiz.scale(Math.cos(a)).add(right.scale(Math.sin(a)));
            Vec3 p = origin.add(dir.scale(rad));
            level.sendParticles(rStep >= (int)range - 1 ? ParticleTypes.END_ROD : XuanhuanParticles.QI_SPARK.get(), p.x, p.y, p.z, 1, 0.04, 0.06, 0.04, 0.02);
            if (deg % 30 == 0 && rStep == 4) {
               level.sendParticles(ParticleTypes.SWEEP_ATTACK, p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
            }

            this.damageAndParryInBox(level, player, p, 1.35, 18.0F, 4.0F, look, 0.65, alreadyHit);
         }
      }
   }

   private void executeAerialDiagonalCleave(ServerLevel level, Player player, Vec3 origin, Vec3 look, double range) {
      level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.85F, 1.25F);
      Set<LivingEntity> alreadyHit = new HashSet<>();
      int steps = (int)Math.floor(range);

      for (int s = 1; s <= steps; s++) {
         double frac = (double)s / steps;
         double verticalArc = Math.sin(frac * Math.PI) * 1.8 - 0.35;
         Vec3 p = origin.add(look.scale(s)).add(0.0, verticalArc, 0.0);

         for (double y = -0.75; y <= 1.5; y += 0.45) {
            level.sendParticles(ParticleTypes.END_ROD, p.x, p.y + y, p.z, 1, 0.035, 0.06, 0.035, 0.01);
            level.sendParticles(XuanhuanParticles.QI_SPARK.get(), p.x, p.y + y, p.z, 1, 0.06, 0.1, 0.06, 0.025);
         }

         this.damageAndParryInBox(level, player, p, 1.5, 22.0F, 6.0F, look, 0.55, alreadyHit);
      }

      Vec3 tip = origin.add(look.scale(range)).add(0.0, 0.35, 0.0);
      level.sendParticles(XuanhuanParticles.QI_RING.get(), tip.x, tip.y, tip.z, 1, 0.0, 0.0, 0.0, 0.0);
      level.sendParticles(ParticleTypes.END_ROD, tip.x, tip.y, tip.z, 6, 0.25, 0.25, 0.25, 0.06);
   }

   private void executeSpiralDragonThrust(ServerLevel level, Player player, Vec3 origin, Vec3 look, double range) {
      level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_RIPTIDE_2.value(), SoundSource.PLAYERS, 1.1F, 1.25F);
      Vec3 upRef = Math.abs(look.y) > 0.92 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
      Vec3 right = look.cross(upRef).normalize();
      Vec3 up = right.cross(look).normalize();
      Set<LivingEntity> alreadyHit = new HashSet<>();
      int steps = (int)Math.floor(range * 2.0);

      for (int s = 1; s <= steps; s++) {
         double dist = s * 0.5;
         double spiral = s * 0.75;
         double rad = 0.55 * (1.0 - (double)s / (steps + 4));
         Vec3 center = origin.add(look.scale(dist));
         Vec3 off = right.scale(Math.cos(spiral) * rad).add(up.scale(Math.sin(spiral) * rad));
         level.sendParticles(ParticleTypes.END_ROD, center.x + off.x, center.y + off.y, center.z + off.z, 1, 0.02, 0.02, 0.02, 0.01);
         level.sendParticles(XuanhuanParticles.QI_SPARK.get(), center.x - off.x, center.y - off.y, center.z - off.z, 1, 0.02, 0.02, 0.02, 0.02);
         if (s % 2 == 0) {
            this.damageAndParryInBox(level, player, center, 1.25, 24.0F, 8.0F, look, 0.95, alreadyHit);
         }
      }

      Vec3 tip = origin.add(look.scale(range));
      level.sendParticles(XuanhuanParticles.QI_RING.get(), tip.x, tip.y, tip.z, 1, 0.0, 0.0, 0.0, 0.0);
      level.sendParticles(ParticleTypes.END_ROD, tip.x, tip.y, tip.z, 18, 0.6, 0.6, 0.6, 0.08);
      level.sendParticles(XuanhuanParticles.QI_SPARK.get(), tip.x, tip.y, tip.z, 24, 0.8, 0.4, 0.8, 0.1);
   }

   private static boolean unobstructed(ServerLevel level, Player player, Vec3 target) {
      return level.clip(new ClipContext(player.getEyePosition().add(0.0, -0.2, 0.0), target, Block.COLLIDER, Fluid.NONE, player)).getType() == Type.MISS;
   }

   private void damageAndParryInBox(
      ServerLevel level, Player player, Vec3 center, double radius, float damage, float magicDamage, Vec3 look, double knockback, Set<LivingEntity> alreadyHit
   ) {
      AABB box = new AABB(center.x - radius, center.y - 1.2, center.z - radius, center.x + radius, center.y + 1.2, center.z + radius);

      for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box, e -> AstralFlyingSwordEntity.isHostileTo(player, e))) {
         if (unobstructed(level, player, target.getBoundingBox().getCenter()) && alreadyHit.add(target)) {
            float forgeBonus = EarthCoreApi.forging().resolveProfile(player.getMainHandItem()).attackBonus() * 0.25F;
            float mult = (float)powerMultiplier(player);
            target.invulnerableTime = 0;
            target.hurtServer(level, player.damageSources().playerAttack(player), damage * mult + forgeBonus);
            target.invulnerableTime = 0;
            target.hurtServer(level, level.damageSources().indirectMagic(player, player), magicDamage * mult);
            target.knockback(knockback, -look.x, -look.z);
         }
      }

      for (AstralFlyingSwordEntity sword : level.getEntitiesOfClass(
         AstralFlyingSwordEntity.class, box, swordx -> swordx.isAlive() && swordx.canBeParriedBy(player)
      )) {
         if (unobstructed(level, player, sword.getBoundingBox().getCenter())) {
            sword.deflectByEntity(level, player, look);
         }
      }

      for (Projectile projectile : level.getEntitiesOfClass(
         Projectile.class,
         box,
         projectilex -> {
            Entity owner = projectilex.getOwner();
            return projectilex.isAlive()
               && (
                  owner instanceof LivingEntity living
                     ? AstralFlyingSwordEntity.isHostileTo(player, living)
                     : owner == null && projectilex.getDeltaMovement().dot(player.position().subtract(projectilex.position())) > 0.0
               );
         }
      )) {
         if (unobstructed(level, player, projectile.getBoundingBox().getCenter())) {
            projectile.setOwner(player);
            projectile.setDeltaMovement(look.scale(Math.max(1.2, projectile.getDeltaMovement().length())));
            projectile.hurtMarked = true;
         }
      }
   }

   private record ComboMemory(int nextStep, long expiresAtTick) {
   }
}
