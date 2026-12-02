package com.xxsx.earth.xuanxue;

import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

public class XuanhuanPillItem extends GuidedXuanhuanItem {
   private final XuanhuanPillItem.Pill pill;

   public XuanhuanPillItem(Properties properties, String hintKey, XuanhuanPillItem.Pill pill) {
      super(properties, hintKey);
      this.pill = pill;
   }

   public XuanhuanPillItem.Pill pill() {
      return this.pill;
   }

   @Override
   public int getUseDuration(ItemStack stack, LivingEntity entity) {
      return 20;
   }

   @Override
   public ItemUseAnimation getUseAnimation(ItemStack stack) {
      return ItemUseAnimation.EAT;
   }

   @Override
   public InteractionResult use(Level level, Player player, InteractionHand hand) {
      ItemStack stack = player.getItemInHand(hand);
      if (player.getCooldowns().isOnCooldown(stack)) {
         return InteractionResult.FAIL;
      } else {
         return (InteractionResult)(!level.isClientSide() && !this.canConsume(player)
            ? InteractionResult.FAIL
            : ItemUtils.startUsingInstantly(level, player, hand));
      }
   }

   private boolean canConsume(Player player) {
      String id = this.pill.id();
      if ("marrow_pill".equals(id) && ArcanaPower.getBodyTemperingLevel(player) < 1) {
         player.sendSystemMessage(Component.translatable("message.earth_xuanxue.pill.route_locked").withStyle(ChatFormatting.RED));
         return false;
      } else if ("breath_pill".equals(id) && ArcanaPower.getFetalBreathLevel(player) < 1) {
         player.sendSystemMessage(Component.translatable("message.earth_xuanxue.pill.route_locked").withStyle(ChatFormatting.RED));
         return false;
      } else if ("fast_pill".equals(id) && ArcanaPower.getBiguLevel(player) < 1) {
         player.sendSystemMessage(Component.translatable("message.earth_xuanxue.pill.route_locked").withStyle(ChatFormatting.RED));
         return false;
      } else {
         if ("detox_pill".equals(id)) {
            boolean hasDebuff = player.hasEffect(MobEffects.POISON) || player.hasEffect(MobEffects.WEAKNESS) || player.hasEffect(MobEffects.NAUSEA);
            if (!hasDebuff) {
               player.sendSystemMessage(Component.translatable("message.earth_xuanxue.pill.no_effect").withStyle(ChatFormatting.YELLOW));
               return false;
            }
         }

         boolean manaFull = ArcanaPower.getCurrentMana(player) >= ArcanaPower.getMaxMana(player) - 1.0E-4;
         boolean humanFull = !EarthHumanCompat.canRecover(player);
         if (this.pill.mana() > 0.0
            && manaFull
            && humanFull
            && this.pill.effects().length == 0
            && this.pill.experience() <= 0
            && !"calm_spirit_pill".equals(id)
            && !"resolve_toxin_pill".equals(id)) {
            player.sendSystemMessage(
               Component.translatable(
                     "message.earth_xuanxue.pill.no_need",
                     ArcanaPower.format(ArcanaPower.getCurrentMana(player)),
                     ArcanaPower.format(ArcanaPower.getMaxMana(player))
                  )
                  .withStyle(ChatFormatting.YELLOW)
            );
            return false;
         } else {
            return true;
         }
      }
   }

   @Override
   public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
      if (!(entity instanceof Player player && player instanceof ServerPlayer && !level.isClientSide())) {
         return stack;
      } else if (!player.getCooldowns().isOnCooldown(stack) && this.canConsume(player)) {
         String id = this.pill.id();
         if ("detox_pill".equals(id)) {
            player.removeEffect(MobEffects.POISON);
            player.removeEffect(MobEffects.WEAKNESS);
            player.removeEffect(MobEffects.NAUSEA);
         }

         PillComponent pillComp = PillComponent.read(stack, id);
         double durationMult = ("failed_pill".equals(id) ? 1.0 : pillComp.grade().durationMultiplier()) * TechniqueBonusPolicy.pillDurationMultiplier(player);
         if ("calm_spirit_pill".equals(id)) {
            player.removeEffect(MobEffects.NAUSEA);
            player.removeEffect(MobEffects.WEAKNESS);
            long immuneTicks = Math.max(20L, Math.round(600.0 * durationMult));
            ArcanaPower.data(player).putLong("earth_arcana.calm_spirit_until", level.getGameTime() + immuneTicks);
         } else if ("clear_heat_pill".equals(id)) {
            stepDownDebuff(player, MobEffects.POISON);
            stepDownDebuff(player, MobEffects.WITHER);
            stepDownDebuff(player, MobEffects.HUNGER);
         } else if ("resolve_toxin_pill".equals(id)) {
            player.removeEffect(MobEffects.POISON);
            long immuneTicks = Math.max(20L, Math.round(300.0 * durationMult));
            ArcanaPower.data(player).putLong("earth_arcana.resolve_toxin_until", level.getGameTime() + immuneTicks);
         }

         double before = ArcanaPower.getCurrentMana(player);
         if (this.pill.mana() > 0.0) {
            ArcanaPower.setCurrentMana(player, before + this.pill.mana() * durationMult);
         }

         double restored = ArcanaPower.getCurrentMana(player) - before;
         if (this.pill.focus() != null && this.pill.experience() > 0) {
            ArcanaPower.addCultivationExperience(player, this.pill.focus(), this.pill.experience());
         }

         for (MobEffectInstance effect : this.pill.effects()) {
            int scaledDuration = Math.max(20, (int)Math.round(effect.getDuration() * durationMult));
            player.addEffect(
               new MobEffectInstance(effect.getEffect(), scaledDuration, effect.getAmplifier(), effect.isAmbient(), effect.isVisible(), effect.showIcon())
            );
         }

         if (!"failed_pill".equals(id) && !"detox_pill".equals(id) && !"calm_spirit_pill".equals(id)) {
            double nauseaChance = pillComp.grade().nauseaChance() * (1.0 - TechniqueBonusPolicy.pillToxicityReduction(player));
            if (nauseaChance > 0.0 && level.getRandom().nextDouble() < nauseaChance) {
               player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 120, 0, false, true, true));
            }
         }

         if (this.pill.fatigue() > 0.0 || this.pill.bodyHeal() > 0.0) {
            EarthHumanCompat.recoverCore((ServerPlayer)player, this.pill.fatigue(), this.pill.bodyHeal());
         }

         if (!player.getAbilities().instabuild) {
            stack.shrink(1);
         }

         if (player instanceof ServerPlayer serverPlayer) {
            CultivationNetwork.broadcastVisual(serverPlayer, CultivationVisualAction.RECOVERY);
            XuanhuanJourney.complete(serverPlayer, XuanhuanJourney.Milestone.ARTIFACT_USE);
            if (level instanceof ServerLevel serverLevel) {
               XuanhuanEffects.pillBurst(serverLevel, player.position());
            }
         }

         player.sendSystemMessage(
            Component.translatable(
                  this.pill.messageKey(),
                  ArcanaPower.format(restored),
                  ArcanaPower.format(ArcanaPower.getCurrentMana(player)),
                  ArcanaPower.format(ArcanaPower.getMaxMana(player))
               )
               .withStyle(ChatFormatting.AQUA)
         );
         return stack;
      } else {
         return stack;
      }
   }

   private static void stepDownDebuff(Player player, Holder<MobEffect> effect) {
      MobEffectInstance active = player.getEffect(effect);
      if (active != null) {
         player.removeEffect(effect);
         if (active.getAmplifier() > 0) {
            player.addEffect(
               new MobEffectInstance(effect, active.getDuration(), active.getAmplifier() - 1, active.isAmbient(), active.isVisible(), active.showIcon())
            );
         }
      }
   }

   @Override
   public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
      super.appendHoverText(stack, context, display, lines, flag);
      PillComponent comp = PillComponent.read(stack, this.pill.id());
      lines.accept(
         Component.translatable(
               "tooltip.earth_xuanxue.pill.grade", Component.translatable("grade.earth_lore." + comp.grade().serialized()), Math.round(comp.purity() * 100.0)
            )
            .withStyle(ChatFormatting.GOLD)
      );
      appendEffectTooltip(
         lines,
         "failed_pill".equals(this.pill.id()) ? 1.0 : comp.grade().durationMultiplier(),
         !"failed_pill".equals(this.pill.id()) && !"detox_pill".equals(this.pill.id()) && !"calm_spirit_pill".equals(this.pill.id())
            ? comp.grade().nauseaChance()
            : 0.0
      );
   }

   static void appendEffectTooltip(Consumer<Component> lines, double multiplier, double nauseaChance) {
      lines.accept(
         Component.translatableWithFallback(
               "tooltip.earth_xuanxue.pill.effect_detail",
               "Effect / duration ×%s · Nausea risk %s%%",
               String.format(Locale.ROOT, "%.2f", multiplier),
               Math.round(nauseaChance * 100.0)
            )
            .withStyle(ChatFormatting.AQUA)
      );
      lines.accept(
         Component.translatableWithFallback("tooltip.earth_xuanxue.pill.use_eat", "Hold right-click to swallow the pill").withStyle(ChatFormatting.GRAY)
      );
   }

   public record Pill(String id, double mana, CultivationFocus focus, int experience, double fatigue, double bodyHeal, MobEffectInstance[] effects) {
      public String messageKey() {
         return "message.earth_xuanxue.pill." + this.id;
      }

      public String translationKey() {
         return "item.earth_xuanxue." + this.id;
      }

      public String hintKey() {
         return "tooltip.earth_xuanxue." + this.id;
      }

      public static MobEffectInstance effect(Holder<MobEffect> effect, int seconds, int amplifier) {
         return new MobEffectInstance(effect, seconds * 20, amplifier, true, false, true);
      }

      public static MobEffectInstance regeneration(int seconds, int amplifier) {
         return new MobEffectInstance(MobEffects.REGENERATION, seconds * 20, amplifier, true, false, true);
      }
   }
}
