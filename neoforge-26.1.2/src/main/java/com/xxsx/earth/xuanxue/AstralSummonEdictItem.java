package com.xxsx.earth.xuanxue;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;

public final class AstralSummonEdictItem extends Item {
   public AstralSummonEdictItem(Properties properties) {
      super(properties);
   }

   @Override
   public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
      return (InteractionResult)(context.getLevel().getBlockState(context.getClickedPos()).getBlock() instanceof AstralAltarCoreBlock
         ? InteractionResult.PASS
         : this.useOn(context));
   }

   @Override
   public InteractionResult useOn(UseOnContext context) {
      if (context.getPlayer() instanceof ServerPlayer player && context.getLevel() instanceof ServerLevel level) {
         BlockPos var8 = context.getClickedPos();
         BlockState state = level.getBlockState(var8);
         boolean array = state.is(XuanhuanEarth.SPIRIT_ARRAY_CORE.get());
         if (!(state.getBlock() instanceof AstralAltarCoreBlock) && !array) {
            player.sendSystemMessage(
               Component.translatableWithFallback(
                     "message.earth_xuanxue.astral_edict.use_hint",
                     "Use on 镇岳星坛祭坛核 (Astral Altar Core; Shift + right-click a Spirit Compass to locate) or a formed 3×3 Spirit Array Core."
                  )
                  .withStyle(ChatFormatting.YELLOW)
            );
            return InteractionResult.SUCCESS_SERVER;
         } else if (array && !XuanhuanStructures.isFormalSpiritArray(level, var8)) {
            player.sendSystemMessage(
               Component.translatableWithFallback(
                     "message.earth_xuanxue.astral_edict.array_not_formed", "Form the full 3×3 Spirit Array before using this edict."
                  )
                  .withStyle(ChatFormatting.YELLOW)
            );
            return InteractionResult.SUCCESS_SERVER;
         } else {
            if (AstralAltarRitualManager.startRitual(level, var8, player)) {
               if (!player.getAbilities().instabuild) {
                  context.getItemInHand().shrink(1);
               }

               if (ArcanaPower.getRealm(player) < 2) {
                  player.sendSystemMessage(
                     Component.translatableWithFallback(
                           "message.earth_xuanxue.astral_altar.low_realm_warn", "Warning: realm 2+ is recommended. The summoning will still proceed!"
                        )
                        .withStyle(ChatFormatting.RED)
                  );
               }
            }

            return InteractionResult.SUCCESS_SERVER;
         }
      } else {
         return (InteractionResult)(context.getLevel().isClientSide() ? InteractionResult.SUCCESS : InteractionResult.PASS);
      }
   }

   @Override
   public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
      lines.accept(
         Component.translatableWithFallback(
               "tooltip.earth_xuanxue.astral_edict.craft",
               "镇岳唤星令 · Craft: Spirit Stone Core, Spirit Iron Ingots, Ender Eye, Spirit Crystal Shards, Array Rune Stone."
            )
            .withStyle(ChatFormatting.GOLD)
      );
      lines.accept(
         Component.translatableWithFallback(
               "tooltip.earth_xuanxue.astral_edict.use", "Right-click an Astral Altar Core or formed 3×3 Spirit Array Core; consumed on successful summoning."
            )
            .withStyle(ChatFormatting.AQUA)
      );
      lines.accept(
         Component.translatableWithFallback(
               "tooltip.earth_xuanxue.astral_edict.locate", "Shift + right-click Spirit Compass to locate the altar. Realm 2+ recommended; 3-second ritual."
            )
            .withStyle(ChatFormatting.GRAY)
      );
      lines.accept(
         Component.translatableWithFallback(
               "tooltip.earth_xuanxue.astral_edict.rewards", "Boss rewards: 方天星辰戟 (Astral Halberd), 灵石核心 (Spirit Stone Core), 突破丹 (Breakthrough Pill)."
            )
            .withStyle(ChatFormatting.LIGHT_PURPLE)
      );
   }
}
