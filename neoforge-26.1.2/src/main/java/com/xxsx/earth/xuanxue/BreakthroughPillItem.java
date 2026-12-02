package com.xxsx.earth.xuanxue;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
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

public final class BreakthroughPillItem extends XuanhuanPillItem {
   public BreakthroughPillItem(Properties properties) {
      super(properties.stacksTo(16), XuanhuanPills.BREAKTHROUGH.hintKey(), XuanhuanPills.BREAKTHROUGH);
   }

   @Override
   public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
      PillComponent comp = PillComponent.read(stack, "breakthrough_pill");
      lines.accept(
         Component.translatable(
               "tooltip.earth_xuanxue.pill.grade", Component.translatable("grade.earth_lore." + comp.grade().serialized()), Math.round(comp.purity() * 100.0)
            )
            .withStyle(ChatFormatting.GOLD)
      );
      lines.accept(
         Component.translatableWithFallback(
               "tooltip.earth_xuanxue.breakthrough_pill.requirements", "Requires realm knowledge and a sufficiently trained foundation route."
            )
            .withStyle(ChatFormatting.AQUA)
      );
      lines.accept(
         Component.translatableWithFallback(
               "tooltip.earth_xuanxue.breakthrough_pill.consumption", "Consumes one pill on successful breakthrough; failure consumes nothing."
            )
            .withStyle(ChatFormatting.GRAY)
      );
      lines.accept(
         Component.translatableWithFallback("tooltip.earth_xuanxue.pill.use_eat", "Hold right-click to swallow the pill").withStyle(ChatFormatting.GRAY)
      );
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
      return ItemUtils.startUsingInstantly(level, player, hand);
   }

   @Override
   public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
      if (level instanceof ServerLevel serverLevel && entity instanceof ServerPlayer player) {
         RealmBreakthrough.attempt(serverLevel, player);
      }

      return stack;
   }
}
