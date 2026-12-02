package com.xxsx.earth.xuanxue;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.component.SolutionComposition;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;

public final class SpiritSpringBottleItem extends GuidedXuanhuanItem {
   public SpiritSpringBottleItem(Properties properties, String hintKey) {
      super(properties, hintKey);
   }

   public static SolutionComposition defaultComposition() {
      return SolutionComposition.singleSolute("minecraft:water", "earth_xuanxue:spirit_qi", 1000, 333, 295);
   }

   public static int readPermille(ItemStack stack) {
      Optional<SolutionComposition> opt = EarthCoreApi.fluids().readComposition(stack);
      return opt.isEmpty() ? 1000 : Math.max(0, Math.min(1000, opt.get().concentrationOf("earth_xuanxue:spirit_qi")));
   }

   public static int readConcentration(ItemStack stack) {
      return SpiritSpringFluidBlock.concentrationFromPermille(readPermille(stack));
   }

   @Override
   public InteractionResult useOn(UseOnContext ctx) {
      Level level = ctx.getLevel();
      BlockPos pos = ctx.getClickedPos();
      BlockState state = level.getBlockState(pos);
      Player player = ctx.getPlayer();
      if (player != null && state.is(Blocks.WATER_CAULDRON)) {
         ItemStack held = ctx.getItemInHand();
         SolutionComposition current = EarthCoreApi.fluids().readComposition(held).orElseGet(SpiritSpringBottleItem::defaultComposition);
         int curPm = current.concentrationOf("earth_xuanxue:spirit_qi");
         if (curPm > 50) {
            if (!level.isClientSide()) {
               SolutionComposition dilutedComp = EarthCoreApi.fluids().diluteWithSolvent(current, current.volumeMb(), 293).withVolume(333);
               int nextPm = dilutedComp.concentrationOf("earth_xuanxue:spirit_qi");
               ItemStack diluted = new ItemStack(XuanhuanEarth.SPIRIT_SPRING_BOTTLE.get());
               EarthCoreApi.fluids().writeComposition(diluted, dilutedComp);
               if (!player.getAbilities().instabuild) {
                  held.shrink(1);
               }

               if (!player.getInventory().add(diluted)) {
                  player.drop(diluted, false);
               }

               LayeredCauldronBlock.lowerFillLevel(state, level, pos);
               level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.9F, 1.2F);
               if (player instanceof ServerPlayer sp) {
                  sp.sendSystemMessage(
                     Component.translatable(
                           "msg.earth_xuanxue.spirit_spring_bottle_diluted", String.format("%.1f", curPm / 10.0), String.format("%.1f", nextPm / 10.0)
                        )
                        .withStyle(ChatFormatting.AQUA),
                     true
                  );
               }
            }

            return InteractionResult.SUCCESS;
         }
      }

      return super.useOn(ctx);
   }

   @Override
   public int getUseDuration(ItemStack stack, LivingEntity entity) {
      return 32;
   }

   @Override
   public ItemUseAnimation getUseAnimation(ItemStack stack) {
      return ItemUseAnimation.DRINK;
   }

   @Override
   public InteractionResult use(Level level, Player player, InteractionHand hand) {
      return (InteractionResult)(player.getCooldowns().isOnCooldown(player.getItemInHand(hand))
         ? InteractionResult.FAIL
         : ItemUtils.startUsingInstantly(level, player, hand));
   }

   @Override
   public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
      if (!(entity instanceof Player player)) {
         return stack;
      } else {
         if (!level.isClientSide()) {
            int permille = readPermille(stack);
            String pctText = String.format("%.1f", permille / 10.0);
            int realm = ArcanaPower.getRealm(player);
            int cultLevel = ArcanaPower.getCultivationLevel(player);
            int effectiveStage = Math.max(realm, cultLevel >= 1 ? 1 : 0);
            int required = SpiritSpringFluidBlock.requiredRealmForPermille(permille);
            if (!player.isCreative() && !player.isSpectator() && (effectiveStage <= 0 && permille >= 100 || effectiveStage > 0 && effectiveStage < required)) {
               int amp = effectiveStage <= 0 ? Math.max(0, Math.min(3, permille / 280)) : Math.max(0, required - effectiveStage);
               player.addEffect(new MobEffectInstance(XuanhuanEarth.QI_OVERLOAD, 140, amp, false, true, true));
               if (player instanceof ServerPlayer sp) {
                  sp.sendSystemMessage(Component.translatable("msg.earth_xuanxue.spirit_spring_bottle_overload", pctText).withStyle(ChatFormatting.RED), true);
               }
            } else {
               double gain = Math.max(4.0, 72.0 * (permille / 1000.0));
               int ampNourish = Math.max(0, Math.min(3, Math.max(0, permille - 1) / 250));
               ArcanaPower.setCurrentMana(player, ArcanaPower.getCurrentMana(player) + gain);
               player.addEffect(new MobEffectInstance(XuanhuanEarth.SPIRIT_SPRING_NOURISH, 180, ampNourish, true, false, true));
               if (player instanceof ServerPlayer sp) {
                  XuanhuanAdvancements.grant(sp, "drink_spirit_spring");
                  sp.sendSystemMessage(
                     Component.translatable("msg.earth_xuanxue.spirit_spring_bottle_drink", pctText, (int)Math.round(gain)).withStyle(ChatFormatting.AQUA),
                     true
                  );
               }
            }

            level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_DRINK.value(), SoundSource.PLAYERS, 0.85F, 1.08F);
            player.getCooldowns().addCooldown(stack, 20);
            if (!player.getAbilities().instabuild) {
               stack.shrink(1);
               ItemStack emptyBottle = new ItemStack(Items.GLASS_BOTTLE);
               if (stack.isEmpty()) {
                  return emptyBottle;
               }

               if (!player.getInventory().add(emptyBottle)) {
                  player.drop(emptyBottle, false);
               }
            }
         }

         return stack;
      }
   }
}
