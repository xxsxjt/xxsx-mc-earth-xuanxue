package com.xxsx.earth.xuanxue;

import java.util.Arrays;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

public final class RealmBreakthrough {
   public static final int MAX_REALM = 5;
   private static final int[] REQUIRED_LEVEL = new int[]{0, 4, 6, 8, 10};

   private RealmBreakthrough() {
   }

   public static int requiredLevel(int nextRealm) {
      return nextRealm >= 1 && nextRealm <= 5 ? REQUIRED_LEVEL[nextRealm - 1] : Integer.MAX_VALUE;
   }

   public static String realmNameKey(int realm) {
      return "realm.earth_xuanxue." + Math.max(0, Math.min(5, realm));
   }

   public static int attempt(ServerLevel level, ServerPlayer player) {
      int realm = ArcanaPower.getRealm(player);
      if (realm >= 5) {
         player.sendSystemMessage(Component.translatable("message.earth_xuanxue.realm.max").withStyle(ChatFormatting.YELLOW));
         return -1;
      } else {
         int next = realm + 1;
         if (!XuanhuanLoreIntegration.knowsRealm(player, next)) {
            player.sendSystemMessage(Component.translatable("lore.earth_lore.fail.lore_locked").withStyle(ChatFormatting.RED));
            return -1;
         } else {
            int required = requiredLevel(next);
            int strongestFoundation = Arrays.stream(CultivationFocus.values())
               .filter(focus -> focus.category() == CultivationFocus.Category.FOUNDATION)
               .mapToInt(focus -> ArcanaPower.getFocusLevel(player, focus))
               .max()
               .orElse(0);
            int progression = Math.max(ArcanaPower.getCultivationLevel(player), strongestFoundation);
            if (progression < Math.max(1, required)) {
               player.sendSystemMessage(
                  Component.translatable(
                        "message.earth_xuanxue.realm.route_low",
                        Component.translatable(CultivationFocus.CIRCULATION.titleKey()),
                        Math.max(1, required),
                        progression
                     )
                     .withStyle(ChatFormatting.YELLOW)
               );
               return -1;
            } else {
               ItemStack pill = findPill(player);
               if (pill.isEmpty()) {
                  player.sendSystemMessage(
                     Component.translatable("message.earth_xuanxue.realm.needs_pill", Component.translatable("item.earth_xuanxue.breakthrough_pill"))
                        .withStyle(ChatFormatting.YELLOW)
                  );
                  return -1;
               } else {
                  if (!player.getAbilities().instabuild) {
                     pill.shrink(1);
                  }

                  ArcanaPower.setRealm(player, next);
                  if (next >= 2) {
                     XuanhuanAdvancements.grant(player, "foundation_realm");
                  }

                  if (next >= 3) {
                     XuanhuanAdvancements.grant(player, "golden_core_realm");
                  }

                  ArcanaPower.addXuanhuanManaBonus(player, 12.0);
                  ArcanaPower.setCurrentMana(player, ArcanaPower.getMaxMana(player));
                  player.swing(InteractionHand.MAIN_HAND, true);
                  CultivationNetwork.broadcastVisual(player, CultivationVisualAction.MEDITATION);
                  XuanhuanEffects.realmBreakthrough(level, player.position());
                  level.playSound(null, player.blockPosition(), SoundEvents.END_PORTAL_SPAWN, SoundSource.PLAYERS, 0.7F, 1.1F);
                  player.sendSystemMessage(
                     Component.translatable(
                           "message.earth_xuanxue.realm.advanced",
                           Component.translatable(realmNameKey(next)),
                           next,
                           ArcanaPower.format(ArcanaPower.getMaxMana(player))
                        )
                        .withStyle(ChatFormatting.LIGHT_PURPLE)
                  );
                  return next;
               }
            }
         }
      }
   }

   private static ItemStack findPill(ServerPlayer player) {
      ItemStack using = player.getUseItem();
      if (using.is(XuanhuanEarth.BREAKTHROUGH_PILL.get())) {
         return using;
      } else {
         for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = player.getItemInHand(hand);
            if (held.is(XuanhuanEarth.BREAKTHROUGH_PILL.get())) {
               return held;
            }
         }

         for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(XuanhuanEarth.BREAKTHROUGH_PILL.get())) {
               return stack;
            }
         }

         return ItemStack.EMPTY;
      }
   }

   public static double realmMultiplier(int realm) {
      return 1.0 + Math.max(0, Math.min(5, realm)) * 0.12;
   }
}
