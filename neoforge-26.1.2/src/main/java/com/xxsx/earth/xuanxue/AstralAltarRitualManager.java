package com.xxsx.earth.xuanxue;

import com.xxsx.earth.xuanxue.entity.AstralSovereignEntity;
import com.xxsx.earth.xuanxue.particle.XuanhuanParticles;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class AstralAltarRitualManager {
   private static final Map<ResourceKey<Level>, List<AstralAltarRitualManager.PendingRitual>> ACTIVE_RITUALS = new HashMap<>();

   private AstralAltarRitualManager() {
   }

   public static boolean startRitual(ServerLevel level, BlockPos altarPos, ServerPlayer summoner) {
      Vec3 center = Vec3.atCenterOf(altarPos);
      List<AstralAltarRitualManager.PendingRitual> rituals = ACTIVE_RITUALS.computeIfAbsent(level.dimension(), key -> new ArrayList<>());
      boolean active = rituals.stream().anyMatch(r -> r.altarPos.distSqr(altarPos) <= 576.0)
         || !level.getEntitiesOfClass(
               AstralSovereignEntity.class, new AABB(altarPos).inflate(48.0), boss -> boss.isAlive() && boss.distanceToSqr(center) <= 2304.0
            )
            .isEmpty();
      if (active) {
         summoner.sendSystemMessage(
            Component.translatableWithFallback("message.earth_xuanxue.astral_altar.already_active", "A nearby ritual or Astral Sovereign is already active.")
               .withStyle(ChatFormatting.YELLOW)
         );
         return false;
      } else {
         rituals.add(new AstralAltarRitualManager.PendingRitual(altarPos.immutable(), summoner.getUUID(), 60));
         level.playSound(null, altarPos, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 1.2F, 0.7F);
         level.playSound(null, altarPos, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.BLOCKS, 0.6F, 1.5F);
         broadcast(
            level,
            center,
            64.0,
            Component.translatableWithFallback(
                  "message.earth_xuanxue.astral_altar.ritual_start", "The astral ritual begins! Starlight gathers above the altar..."
               )
               .withStyle(ChatFormatting.AQUA)
         );
         return true;
      }
   }

   public static void tickServer(ServerLevel level) {
      List<AstralAltarRitualManager.PendingRitual> rituals = ACTIVE_RITUALS.get(level.dimension());
      if (rituals != null) {
         Iterator<AstralAltarRitualManager.PendingRitual> it = rituals.iterator();

         while (it.hasNext()) {
            AstralAltarRitualManager.PendingRitual ritual = it.next();
            int remaining = --ritual.ticksRemaining;
            Vec3 base = Vec3.atBottomCenterOf(ritual.altarPos).add(0.0, 1.0, 0.0);
            double progress = (60 - remaining) / 60.0;
            double height = 13.0 * progress;

            for (double y = 0.0; y <= height; y += 0.8) {
               double phase = y * 1.3 + progress * Math.PI * 8.0;
               level.sendParticles(ParticleTypes.END_ROD, base.x, base.y + y, base.z, 1, 0.12, 0.08, 0.12, 0.025);
               level.sendParticles(
                  XuanhuanParticles.QI_SPARK.get(), base.x + Math.cos(phase) * 0.4, base.y + y, base.z + Math.sin(phase) * 0.4, 1, 0.04, 0.05, 0.04, 0.035
               );
            }

            if (remaining % 10 == 0) {
               double radius = 0.8 + progress * 3.2;

               for (int i = 0; i < 8; i++) {
                  double angle = i * Math.PI / 4.0;
                  level.sendParticles(
                     XuanhuanParticles.QI_RING.get(),
                     base.x + Math.cos(angle) * radius,
                     base.y + 0.15,
                     base.z + Math.sin(angle) * radius,
                     1,
                     0.0,
                     0.0,
                     0.0,
                     0.0
                  );
               }

               level.playSound(null, ritual.altarPos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 0.6F + (float)progress * 1.2F);
               level.playSound(null, ritual.altarPos, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 0.55F, 0.7F + (float)progress);
            }

            if (remaining <= 0) {
               it.remove();
               descend(level, ritual, base);
            }
         }

         if (rituals.isEmpty()) {
            ACTIVE_RITUALS.remove(level.dimension());
         }
      }
   }

   private static void descend(ServerLevel level, AstralAltarRitualManager.PendingRitual ritual, Vec3 base) {
      AstralSovereignEntity entity = XuanhuanEarth.ASTRAL_SOVEREIGN.get().create(level, EntitySpawnReason.EVENT);
      if (entity != null) {
         entity.setPos(ritual.altarPos.getX() + 0.5, ritual.altarPos.getY() + 2.0, ritual.altarPos.getZ() + 0.5);
         entity.setPersistenceRequired();
         if (level.addFreshEntity(entity)) {
            level.playSound(null, ritual.altarPos, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 1.4F, 1.15F);
            level.playSound(null, ritual.altarPos, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.4F, 1.15F);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, base.x, base.y + 1.0, base.z, 80, 1.8, 2.0, 1.8, 0.1);
            level.sendParticles(ParticleTypes.END_ROD, base.x, base.y + 2.0, base.z, 100, 2.0, 3.0, 2.0, 0.15);
            level.sendParticles(XuanhuanParticles.QI_RING.get(), base.x, base.y, base.z, 8, 0.8, 0.2, 0.8, 0.05);
            broadcast(
               level,
               base,
               80.0,
               Component.translatableWithFallback("message.earth_xuanxue.astral_altar.boss_descended", "The Astral Sovereign has descended!")
                  .withStyle(ChatFormatting.GOLD)
            );
            ServerPlayer summoner = level.getServer().getPlayerList().getPlayer(ritual.summoner);
            if (summoner != null) {
               XuanhuanAdvancements.grant(summoner, "locate_astral_altar");
            }
         }
      }
   }

   private static void broadcast(ServerLevel level, Vec3 center, double radius, Component message) {
      for (ServerPlayer player : level.players()) {
         if (player.distanceToSqr(center) <= radius * radius) {
            player.sendSystemMessage(message);
         }
      }
   }

   private static final class PendingRitual {
      final BlockPos altarPos;
      final UUID summoner;
      int ticksRemaining;

      PendingRitual(BlockPos altarPos, UUID summoner, int ticksRemaining) {
         this.altarPos = altarPos;
         this.summoner = summoner;
         this.ticksRemaining = ticksRemaining;
      }
   }
}
