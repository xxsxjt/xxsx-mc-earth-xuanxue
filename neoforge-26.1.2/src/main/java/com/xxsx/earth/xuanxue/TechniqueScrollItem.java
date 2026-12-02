package com.xxsx.earth.xuanxue;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

public final class TechniqueScrollItem extends Item {
   private final CultivationFocus focus;

   public TechniqueScrollItem(Properties properties, CultivationFocus focus) {
      super(properties);
      this.focus = focus;
   }

   @Override
   public InteractionResult use(Level level, Player player, InteractionHand hand) {
      if (player instanceof ServerPlayer serverPlayer) {
         TechniqueUnlockService.attemptUnlock(serverPlayer, this.focus);
      }

      return InteractionResult.SUCCESS;
   }

   @Override
   public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
      lines.accept(Component.translatable(this.focus.descriptionKey()).withStyle(ChatFormatting.GRAY));
      lines.accept(Component.translatable(this.focus.effectSummaryKey()).withStyle(ChatFormatting.AQUA));
      lines.accept(
         Component.translatableWithFallback(
               "tooltip.earth_xuanxue.technique.realm",
               "Requires initiation and realm: %s",
               Component.translatable(RealmBreakthrough.realmNameKey(this.focus.requiredRealm()))
            )
            .withStyle(ChatFormatting.GOLD)
      );
      if (this.focus.requiredKnowledgeSlug() != null) {
         lines.accept(
            Component.translatableWithFallback(
                  "tooltip.earth_xuanxue.technique.knowledge",
                  "Knowledge: %s",
                  Component.translatable("lore.earth_xuanxue.xua." + this.focus.requiredKnowledgeSlug())
               )
               .withStyle(ChatFormatting.GRAY)
         );
      }

      for (CultivationFocus.ItemCost cost : this.focus.unlockCosts()) {
         Component name = BuiltInRegistries.ITEM
            .getOptional(cost.itemId())
            .map(item -> new ItemStack(item).getHoverName())
            .orElse(Component.literal(cost.itemId().toString()));
         lines.accept(
            Component.translatableWithFallback("tooltip.earth_xuanxue.technique.cost", "Consumes: %s ×%s", name, cost.count()).withStyle(ChatFormatting.YELLOW)
         );
      }

      lines.accept(
         Component.translatableWithFallback("tooltip.earth_xuanxue.technique.use", "Right-click to unlock or select this technique; also available in [G].")
            .withStyle(ChatFormatting.GRAY)
      );
   }
}
