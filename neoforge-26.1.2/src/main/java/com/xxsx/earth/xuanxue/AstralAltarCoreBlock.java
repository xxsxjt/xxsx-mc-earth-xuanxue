package com.xxsx.earth.xuanxue;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.phys.BlockHitResult;

public final class AstralAltarCoreBlock extends Block {
   public AstralAltarCoreBlock(Properties properties) {
      super(properties);
   }

   @Override
   protected InteractionResult useItemOn(
      ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult
   ) {
      return (InteractionResult)(stack.is(XuanhuanEarth.ASTRAL_SUMMON_EDICT.get())
         ? stack.useOn(new UseOnContext(level, player, hand, stack, hitResult))
         : InteractionResult.TRY_WITH_EMPTY_HAND);
   }

   @Override
   protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
      if (!level.isClientSide()) {
         player.sendSystemMessage(
            Component.translatableWithFallback(
                  "message.earth_xuanxue.astral_altar.guide_1",
                  "Craft 镇岳唤星令 (Astral Summon Edict): I=Spirit Iron Ingot, E=Ender Eye, C=Spirit Crystal Shard, S=Spirit Stone Core, R=Array Rune Stone; pattern IEI / CSC / IRI."
               )
               .withStyle(ChatFormatting.GOLD)
         );
         player.sendSystemMessage(
            Component.translatableWithFallback(
                  "message.earth_xuanxue.astral_altar.guide_2",
                  "Right-click this altar or a formed 3×3 Spirit Array Core with the edict. The Astral Sovereign descends after 3 seconds; realm 2+ recommended!"
               )
               .withStyle(ChatFormatting.AQUA)
         );
      }

      return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
   }
}
