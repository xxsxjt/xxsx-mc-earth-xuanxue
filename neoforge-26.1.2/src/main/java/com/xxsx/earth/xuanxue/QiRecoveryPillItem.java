package com.xxsx.earth.xuanxue;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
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

public class QiRecoveryPillItem extends GuidedXuanhuanItem {
   public static final int COOLDOWN_TICKS = 200;

   public QiRecoveryPillItem(Properties properties, String hintKey) {
      super(properties, hintKey);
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
         if (!level.isClientSide()) {
            double before = ArcanaPower.getCurrentMana(player);
            if (before >= ArcanaPower.getMaxMana(player) - 1.0E-4 && !EarthHumanCompat.canRecover(player)) {
               player.sendSystemMessage(
                  Component.translatable("message.earth_xuanxue.qi_pill.full", ArcanaPower.format(before), ArcanaPower.format(ArcanaPower.getMaxMana(player)))
                     .withStyle(ChatFormatting.YELLOW)
               );
               return InteractionResult.FAIL;
            }
         }

         return ItemUtils.startUsingInstantly(level, player, hand);
      }
   }

   @Override
   public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
      if (entity instanceof Player player && player instanceof ServerPlayer && !level.isClientSide()) {
         double before = ArcanaPower.getCurrentMana(player);
         if (!player.getCooldowns().isOnCooldown(stack) && (!(before >= ArcanaPower.getMaxMana(player) - 1.0E-4) || EarthHumanCompat.canRecover(player))) {
            PillComponent pillComp = PillComponent.read(stack, "qi_recovery_pill");
            double mult = pillComp.grade().durationMultiplier() * TechniqueBonusPolicy.pillDurationMultiplier(player);
            ArcanaPower.setCurrentMana(player, before + 40.0 * mult);
            double restored = ArcanaPower.getCurrentMana(player) - before;
            double nauseaChance = pillComp.grade().nauseaChance() * (1.0 - TechniqueBonusPolicy.pillToxicityReduction(player));
            if (nauseaChance > 0.0 && level.getRandom().nextDouble() < nauseaChance) {
               player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 120, 0, false, true, true));
            }

            player.getCooldowns().addCooldown(stack, 200);
            if (player instanceof ServerPlayer serverPlayer) {
               CultivationNetwork.broadcastVisual(serverPlayer, CultivationVisualAction.RECOVERY);
            }

            EarthHumanCompat.RecoveryReport report = player instanceof ServerPlayer serverPlayer
               ? EarthHumanCompat.recoverCore(serverPlayer, 4.0, 0.16)
               : new EarthHumanCompat.RecoveryReport(0.0, 0.0);
            if (!player.getAbilities().instabuild) {
               stack.shrink(1);
            }

            if (player instanceof ServerPlayer serverPlayerx) {
               XuanhuanJourney.complete(serverPlayerx, XuanhuanJourney.Milestone.ARTIFACT_USE);
            }

            player.sendSystemMessage(
               Component.translatable(
                     "message.earth_xuanxue.qi_pill.used",
                     ArcanaPower.format(restored),
                     ArcanaPower.format(ArcanaPower.getCurrentMana(player)),
                     ArcanaPower.format(ArcanaPower.getMaxMana(player))
                  )
                  .withStyle(ChatFormatting.AQUA)
            );
            if (report.changed()) {
               player.sendSystemMessage(
                  Component.translatable(
                        "message.earth_xuanxue.human_recovery", ArcanaPower.format(report.fatigueReduced()), ArcanaPower.format(report.bodyHealed())
                     )
                     .withStyle(ChatFormatting.GREEN)
               );
            }

            return stack;
         } else {
            return stack;
         }
      } else {
         return stack;
      }
   }

   @Override
   public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
      super.appendHoverText(stack, context, display, lines, flag);
      PillComponent comp = PillComponent.read(stack, "qi_recovery_pill");
      lines.accept(
         Component.translatable(
               "tooltip.earth_xuanxue.pill.grade", Component.translatable("grade.earth_lore." + comp.grade().serialized()), Math.round(comp.purity() * 100.0)
            )
            .withStyle(ChatFormatting.GOLD)
      );
      XuanhuanPillItem.appendEffectTooltip(lines, comp.grade().durationMultiplier(), comp.grade().nauseaChance());
   }
}
