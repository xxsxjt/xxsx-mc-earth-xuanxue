package com.xxsx.earth.xuanxue;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

public class SpiritStoneItem extends GuidedXuanhuanItem {
   private static final double CHARGE_BATCH_AEU = 24.0;
   private static final double RELEASE_BATCH_MANA = 10.0;
   private final boolean cracked;

   public SpiritStoneItem(Properties properties, String hintKey) {
      this(properties, hintKey, false);
   }

   public SpiritStoneItem(Properties properties, String hintKey, boolean cracked) {
      super(properties, hintKey);
      this.cracked = cracked;
   }

   @Override
   public InteractionResult use(Level level, Player player, InteractionHand hand) {
      if (level.isClientSide()) {
         return InteractionResult.SUCCESS;
      } else {
         ItemStack stack = player.getItemInHand(hand);
         if (player.isShiftKeyDown()) {
            this.releaseIntoMana(level, player, hand, stack);
         } else {
            this.chargeFromField(level, player, hand, stack);
         }

         return InteractionResult.SUCCESS_SERVER;
      }
   }

   private void chargeFromField(Level level, Player player, InteractionHand hand, ItemStack stack) {
      SpiritStoneComponent state = SpiritStoneComponent.read(stack);
      double cap = this.cracked ? 60.0 : 120.0;
      ArcanaChunkField.Reading reading = Spirituality.reading(level, player.blockPosition());
      double usableField = SpiritFieldLedger.availableField(reading.value(), reading.depletion());
      double coupling = Math.min(1.0, Math.max(0.0, usableField / 100.0));
      if (coupling <= 0.0) {
         player.sendSystemMessage(Component.translatable("message.earth_xuanxue.spirit_stone.no_field").withStyle(ChatFormatting.YELLOW));
      } else {
         double requested = 24.0 * coupling * coupling;
         double remaining = Math.max(0.0, cap - state.chargeAeu());
         double captureEfficiency = 0.8 * (1.0 + TechniqueBonusPolicy.spiritStoneCaptureBonus(player));
         double capturable = remaining / captureEfficiency;
         double fieldSpent = Math.min(requested, capturable);
         double rejected = Math.max(0.0, requested - fieldSpent);
         double nextStability = Math.max(0.0, state.stability() - 0.02 * rejected);
         double gained = fieldSpent * captureEfficiency;
         double nextCharge = Math.min(cap, state.chargeAeu() + gained);
         String sig = SpiritStoneComponent.computeSignature(level, player.blockPosition(), reading.mainSourceKey());
         if (!this.cracked && nextStability < 0.2) {
            ItemStack crackedStack = new ItemStack(XuanhuanEarth.SPIRIT_STONE_CRACKED.get());
            double clamped = Math.min(60.0, nextCharge);
            crackedStack.set(XuanhuanEarth.SPIRIT_STONE_CHARGE.get(), state.withStoneState(clamped, 60.0, nextStability, sig));
            player.setItemInHand(hand, crackedStack);
            if (fieldSpent > 0.0) {
               Spirituality.consumeField(level, player.blockPosition(), fieldSpent);
            }

            player.sendSystemMessage(Component.translatable("message.earth_xuanxue.spirit_stone.cracked").withStyle(ChatFormatting.RED));
         } else if (fieldSpent <= 1.0E-4) {
            stack.set(XuanhuanEarth.SPIRIT_STONE_CHARGE.get(), state.withStoneState(nextCharge, cap, nextStability, sig));
            player.sendSystemMessage(Component.translatable("message.earth_xuanxue.spirit_stone.full").withStyle(ChatFormatting.YELLOW));
         } else {
            stack.set(XuanhuanEarth.SPIRIT_STONE_CHARGE.get(), state.withStoneState(nextCharge, cap, nextStability, sig));
            Spirituality.consumeField(level, player.blockPosition(), fieldSpent);
            player.swing(hand, true);
            if (player instanceof ServerPlayer serverPlayer) {
               CultivationNetwork.broadcastVisual(serverPlayer, CultivationVisualAction.RECOVERY);
            }

            if (level instanceof ServerLevel serverLevel) {
               XuanhuanEffects.stoneCharge(serverLevel, player.position());
            }

            player.sendSystemMessage(
               Component.translatable(
                     "message.earth_xuanxue.spirit_stone.charged",
                     ArcanaPower.format(fieldSpent),
                     ArcanaPower.format(gained),
                     ArcanaPower.format(nextCharge),
                     ArcanaPower.format(cap),
                     ArcanaPower.format(Math.max(0.0, fieldSpent - gained)),
                     Spirituality.gradeName(reading.value())
                  )
                  .withStyle(ChatFormatting.AQUA)
            );
         }
      }
   }

   private void releaseIntoMana(Level level, Player player, InteractionHand hand, ItemStack stack) {
      SpiritStoneComponent state = SpiritStoneComponent.read(stack);
      double cap = this.cracked ? 60.0 : 120.0;
      double missing = ArcanaPower.getMaxMana(player) - ArcanaPower.getCurrentMana(player);
      if (state.chargeAeu() <= 1.0E-4) {
         player.sendSystemMessage(Component.translatable("message.earth_xuanxue.spirit_stone.empty").withStyle(ChatFormatting.YELLOW));
      } else if (missing <= 1.0E-4) {
         double spend = Math.min(state.chargeAeu(), 40.0);
         double returned = spend * 0.9;
         Spirituality.replenishField(level, player.blockPosition(), returned);
         ArcanaChunkField.invalidateCache(level, player.blockPosition());
         double after = Math.max(0.0, state.chargeAeu() - spend);
         stack.set(XuanhuanEarth.SPIRIT_STONE_CHARGE.get(), state.withStoneState(after, cap, state.stability(), state.fieldSignature()));
         player.swing(hand, true);
         if (player instanceof ServerPlayer serverPlayer) {
            CultivationNetwork.broadcastVisual(serverPlayer, CultivationVisualAction.RECOVERY);
            XuanhuanJourney.complete(serverPlayer, XuanhuanJourney.Milestone.ARTIFACT_USE);
            if (level instanceof ServerLevel serverLevel) {
               XuanhuanEffects.stoneRelease(serverLevel, player.position());
            }
         }

         player.sendSystemMessage(
            Component.translatable(
                  "message.earth_xuanxue.spirit_stone.returned_chunk",
                  ArcanaPower.format(returned),
                  Spirituality.measure(level, player.blockPosition()),
                  ArcanaPower.format(after),
                  ArcanaPower.format(cap)
               )
               .withStyle(ChatFormatting.GOLD)
         );
      } else {
         SpiritStoneCharge.ReleaseResult result = SpiritStoneCharge.release(state.chargeAeu(), Math.min(10.0, missing));
         if (!(result.aeuSpent() <= 0.0) && !(result.manaRestored() <= 0.0)) {
            double before = ArcanaPower.getCurrentMana(player);
            ArcanaPower.setCurrentMana(player, before + result.manaRestored());
            double restored = ArcanaPower.getCurrentMana(player) - before;
            stack.set(
               XuanhuanEarth.SPIRIT_STONE_CHARGE.get(), state.withStoneState(Math.min(cap, result.charge()), cap, state.stability(), state.fieldSignature())
            );
            player.swing(hand, true);
            if (player instanceof ServerPlayer serverPlayerx) {
               CultivationNetwork.broadcastVisual(serverPlayerx, CultivationVisualAction.RECOVERY);
               XuanhuanJourney.complete(serverPlayerx, XuanhuanJourney.Milestone.ARTIFACT_USE);
               if (level instanceof ServerLevel serverLevel) {
                  XuanhuanEffects.stoneRelease(serverLevel, player.position());
               }
            }

            player.sendSystemMessage(
               Component.translatable(
                     "message.earth_xuanxue.spirit_stone.released",
                     ArcanaPower.format(result.aeuSpent()),
                     ArcanaPower.format(restored),
                     ArcanaPower.format(Math.min(cap, result.charge())),
                     ArcanaPower.format(cap)
                  )
                  .withStyle(ChatFormatting.GOLD)
            );
         } else {
            player.sendSystemMessage(Component.translatable("message.earth_xuanxue.spirit_stone.empty").withStyle(ChatFormatting.YELLOW));
         }
      }
   }

   @Override
   public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
      super.appendHoverText(stack, context, display, lines, flag);
      SpiritStoneComponent state = SpiritStoneComponent.read(stack);
      double cap = this.cracked ? 60.0 : 120.0;
      lines.accept(Component.translatable("tooltip.earth_xuanxue.spirit_stone.matrix").withStyle(ChatFormatting.GRAY));
      lines.accept(
         Component.translatable(
               "tooltip.earth_xuanxue.spirit_stone.charge",
               ArcanaPower.format(state.chargeAeu()),
               ArcanaPower.format(cap),
               Component.translatable("spirit_stone.earth_xuanxue.grade." + SpiritStoneCharge.grade(state.chargeAeu()))
            )
            .withStyle(ChatFormatting.AQUA)
      );
      lines.accept(Component.translatable("tooltip.earth_xuanxue.spirit_stone.use").withStyle(ChatFormatting.DARK_GRAY));
   }
}
