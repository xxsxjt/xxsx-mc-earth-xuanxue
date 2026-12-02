package com.xxsx.earth.xuanxue;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.api.v1.ForgingPresetApi.MaterialProfile;
import com.xxsx.earth.xuanxue.entity.ContractableSpiritBeastEntity;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class SpiritImplementItem extends GuidedXuanhuanItem {
   private final SpiritImplementItem.Implement kind;

   public SpiritImplementItem(Properties properties, String hintKey, SpiritImplementItem.Implement kind) {
      super(properties, hintKey);
      this.kind = kind;
   }

   public SpiritImplementItem.Implement implement() {
      return this.kind;
   }

   @Override
   public InteractionResult use(Level level, Player player, InteractionHand hand) {
      if (level.isClientSide()) {
         return InteractionResult.SUCCESS;
      } else {
         ItemStack stack = player.getItemInHand(hand);
         return player.isShiftKeyDown() ? this.charge(level, player, hand, stack) : this.cast(level, player, hand, stack);
      }
   }

   private InteractionResult charge(Level level, Player player, InteractionHand hand, ItemStack stack) {
      ImplementComponent state = ImplementComponent.read(stack);
      ArcanaChunkField.Reading reading = Spirituality.reading(level, player.blockPosition());
      double usable = SpiritFieldLedger.availableField(reading.value(), reading.depletion());
      double coupling = usable / 100.0;
      double missing = this.kind.capacity() - state.charge();
      if (missing <= 1.0E-4) {
         player.sendSystemMessage(Component.translatable("message.earth_xuanxue.implement.full").withStyle(ChatFormatting.YELLOW));
         return InteractionResult.SUCCESS_SERVER;
      } else {
         double drawAeu = Math.min(this.kind.chargeBatch(), missing / 0.8) * coupling * coupling;
         if (drawAeu <= 1.0E-4) {
            player.sendSystemMessage(Component.translatable("message.earth_xuanxue.implement.no_field").withStyle(ChatFormatting.YELLOW));
            return InteractionResult.SUCCESS_SERVER;
         } else {
            double gained = drawAeu * 0.8;
            stack.set(XuanhuanEarth.IMPLEMENT_CHARGE, state.withCharge(state.charge() + gained));
            Spirituality.consumeField(level, player.blockPosition(), drawAeu);
            player.swing(hand, true);
            if (player instanceof ServerPlayer serverPlayer) {
               CultivationNetwork.broadcastVisual(serverPlayer, CultivationVisualAction.RECOVERY);
            }

            if (level instanceof ServerLevel serverLevel) {
               XuanhuanEffects.stoneCharge(serverLevel, player.position());
            }

            player.sendSystemMessage(
               Component.translatable(
                     "message.earth_xuanxue.implement.charged",
                     ArcanaPower.format(gained),
                     ArcanaPower.format(state.charge() + gained),
                     ArcanaPower.format(this.kind.capacity())
                  )
                  .withStyle(ChatFormatting.AQUA)
            );
            return InteractionResult.SUCCESS_SERVER;
         }
      }
   }

   private InteractionResult cast(Level level, Player player, InteractionHand hand, ItemStack stack) {
      MaterialProfile forgeProfile = EarthCoreApi.forging().resolveProfile(stack);
      double affinityDiscount = Math.max(0.65, Math.min(1.15, 1.3 - forgeProfile.qiAffinity() * 0.25));
      double effectiveCost = this.kind.costPerCast() * affinityDiscount;
      ImplementComponent state = ImplementComponent.read(stack);
      if (this.kind == SpiritImplementItem.Implement.GATHER_ORB) {
         return this.castGatherOrb(level, player, hand, stack, state, effectiveCost);
      } else {
         double remainingCharge = state.charge();
         if (state.charge() < effectiveCost - 1.0E-4) {
            double manaFallbackCost = Math.max(4.0, effectiveCost * 0.12);
            if (!ArcanaPower.trySpendMana(player, manaFallbackCost)) {
               player.sendSystemMessage(
                  Component.translatable("message.earth_xuanxue.implement.empty", ArcanaPower.format(effectiveCost), ArcanaPower.format(state.charge()))
                     .withStyle(ChatFormatting.YELLOW)
               );
               return InteractionResult.SUCCESS_SERVER;
            }
         } else {
            remainingCharge = Math.max(0.0, state.charge() - effectiveCost);
            stack.set(XuanhuanEarth.IMPLEMENT_CHARGE, state.withCharge(remainingCharge));
         }

         if (level instanceof ServerLevel serverLevel) {
            this.kind.apply(serverLevel, player);
            XuanhuanEffects.implementCast(serverLevel, player.position(), this.kind);
            player.swing(hand, true);
            if (player instanceof ServerPlayer serverPlayer) {
               CultivationNetwork.broadcastVisual(serverPlayer, CultivationVisualAction.IMPLEMENT_CAST);
               XuanhuanJourney.complete(serverPlayer, XuanhuanJourney.Milestone.ARTIFACT_USE);
            }

            player.sendSystemMessage(
               Component.translatable(this.kind.messageKey(), ArcanaPower.format(remainingCharge), ArcanaPower.format(this.kind.capacity()))
                  .withStyle(ChatFormatting.GOLD)
            );
            return InteractionResult.SUCCESS_SERVER;
         } else {
            return InteractionResult.SUCCESS_SERVER;
         }
      }
   }

   private InteractionResult castGatherOrb(Level level, Player player, InteractionHand hand, ItemStack stack, ImplementComponent state, double effectiveCost) {
      if (state.charge() <= 1.0E-4) {
         player.sendSystemMessage(
            Component.translatable("message.earth_xuanxue.implement.empty", ArcanaPower.format(effectiveCost), ArcanaPower.format(state.charge()))
               .withStyle(ChatFormatting.YELLOW)
         );
         return InteractionResult.SUCCESS_SERVER;
      } else if (level instanceof ServerLevel serverLevel) {
         double actualSpent = Math.min(state.charge(), effectiveCost);
         double remainingCharge = Math.max(0.0, state.charge() - actualSpent);
         stack.set(XuanhuanEarth.IMPLEMENT_CHARGE, state.withCharge(remainingCharge));
         double before = ArcanaPower.getCurrentMana(player);
         double max = ArcanaPower.getMaxMana(player);
         double missing = Math.max(0.0, max - before);
         SpiritFieldLedger.GatherRelease release = SpiritFieldLedger.gatherRelease(actualSpent, missing);
         double manaGain = release.manaRestored();
         ArcanaPower.setCurrentMana(player, before + manaGain);
         if (manaGain > 1.0E-4 && player instanceof ServerPlayer serverPlayer) {
            EarthHumanCompat.treatFractureAndCleanseAir(serverPlayer, 0.45, 2.5, 35.0, 15.0, 12.0);
         }

         double returnedQi = Spirituality.replenishField(serverLevel, player.blockPosition(), release.returnedAeu());
         XuanhuanEffects.implementCast(serverLevel, player.position(), this.kind);
         player.swing(hand, true);
         if (player instanceof ServerPlayer serverPlayer) {
            CultivationNetwork.broadcastVisual(serverPlayer, CultivationVisualAction.IMPLEMENT_CAST);
         }

         MutableComponent message;
         if (manaGain <= 1.0E-4) {
            message = Component.translatable(
               "message.earth_xuanxue.implement.cast.gather_orb_chunk",
               ArcanaPower.format(returnedQi),
               Spirituality.measure(serverLevel, player.blockPosition()),
               ArcanaPower.format(remainingCharge),
               ArcanaPower.format(this.kind.capacity())
            );
         } else if (returnedQi > 1.0E-4) {
            message = Component.translatable(
               "message.earth_xuanxue.implement.cast.gather_orb_mixed",
               ArcanaPower.format(manaGain),
               ArcanaPower.format(returnedQi),
               Spirituality.measure(serverLevel, player.blockPosition()),
               ArcanaPower.format(remainingCharge),
               ArcanaPower.format(this.kind.capacity())
            );
         } else {
            message = Component.translatable(this.kind.messageKey(), ArcanaPower.format(remainingCharge), ArcanaPower.format(this.kind.capacity()));
         }

         player.sendSystemMessage(message.withStyle(ChatFormatting.GOLD));
         return InteractionResult.SUCCESS_SERVER;
      } else {
         return InteractionResult.SUCCESS_SERVER;
      }
   }

   @Override
   public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
      super.appendHoverText(stack, context, display, lines, flag);
      ImplementComponent state = ImplementComponent.read(stack);
      lines.accept(
         Component.translatable(
               "tooltip.earth_xuanxue.implement.charge",
               ArcanaPower.format(state.charge()),
               ArcanaPower.format(this.kind.capacity()),
               ArcanaPower.format(this.kind.costPerCast())
            )
            .withStyle(ChatFormatting.AQUA)
      );
      lines.accept(Component.translatable("tooltip.earth_xuanxue.implement.use").withStyle(ChatFormatting.DARK_GRAY));
   }

   public static enum Implement {
      WIND_FAN("wind_fan", 160.0, 40.0, 60.0, 6.0) {
         @Override
         public void apply(ServerLevel level, Player player) {
            Vec3 origin = player.position();
            Vec3 look = player.getLookAngle().normalize();
            player.setDeltaMovement(look.x * 1.15, Math.max(0.35, look.y * 0.7 + 0.25), look.z * 1.15);
            player.hurtMarked = true;
            player.resetFallDistance();

            for (Entity entity : level.getEntities(player, player.getBoundingBox().expandTowards(look.scale(9.0)).inflate(3.5))) {
               if (entity != player && entity instanceof LivingEntity mob && !(mob instanceof ContractableSpiritBeastEntity)) {
                  Vec3 push = mob.position().subtract(origin).normalize().scale(0.95).add(0.0, 0.35, 0.0);
                  mob.push(push.x, push.y, push.z);
                  mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 1, true, false, true));
                  mob.hurtServer(level, level.damageSources().playerAttack(player), 6.5F);
               }
            }
         }
      },
      STONE_SEAL("stone_seal", 200.0, 50.0, 80.0, 8.0) {
         @Override
         public void apply(ServerLevel level, Player player) {
            player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 200, 1, true, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 2, true, false, true));

            for (Entity entity : level.getEntities(player, player.getBoundingBox().inflate(5.0))) {
               if (entity instanceof LivingEntity mob && !(mob instanceof ContractableSpiritBeastEntity)) {
                  mob.hurtServer(level, level.damageSources().playerAttack(player), 8.0F);
               }
            }

            if (player instanceof ServerPlayer serverPlayer) {
               CultivationSkill.applySwordQiAndRockShatter(level, serverPlayer, 4);
            }
         }
      },
      GATHER_ORB("gather_orb", 240.0, 60.0, 100.0, 10.0) {
         @Override
         public void apply(ServerLevel level, Player player) {
            throw new IllegalStateException("Gather Orb must use its metered release path");
         }
      },
      LANTERN_ROD("lantern_rod", 120.0, 30.0, 50.0, 5.0) {
         @Override
         public void apply(ServerLevel level, Player player) {
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 300, 0, true, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0, true, false, true));

            for (Entity entity : level.getEntities(player, player.getBoundingBox().inflate(16.0))) {
               if (entity instanceof Mob mob && !(mob instanceof ContractableSpiritBeastEntity)) {
                  mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120, 0, true, false, true));
               }
            }
         }
      };

      private final String id;
      private final double capacity;
      private final double chargeBatch;
      private final double costPerCast;
      private final double reach;

      private Implement(String id, double capacity, double chargeBatch, double costPerCast, double reach) {
         this.id = id;
         this.capacity = capacity;
         this.chargeBatch = chargeBatch;
         this.costPerCast = costPerCast;
         this.reach = reach;
      }

      public abstract void apply(ServerLevel var1, Player var2);

      public String id() {
         return this.id;
      }

      public double capacity() {
         return this.capacity;
      }

      public double chargeBatch() {
         return this.chargeBatch;
      }

      public double costPerCast() {
         return this.costPerCast;
      }

      public double reach() {
         return this.reach;
      }

      public String translationKey() {
         return "item.earth_xuanxue." + this.id;
      }

      public String hintKey() {
         return "tooltip.earth_xuanxue." + this.id;
      }

      public String messageKey() {
         return "message.earth_xuanxue.implement.cast." + this.id;
      }
   }
}
