package com.xxsx.earth.xuanxue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class TechniqueUnlockService {
   private TechniqueUnlockService() {
   }

   public static TechniqueUnlockService.UnlockCheck inspect(Player player, CultivationFocus focus) {
      int realm = ArcanaPower.getRealm(player);
      String knowledge = focus.requiredKnowledgeSlug();
      boolean knowledgeMet = knowledge == null
         || !(XuanhuanLoreIntegration.isLoreLoaded() && player instanceof ServerPlayer serverPlayer)
         || XuanhuanLoreIntegration.knowsAll(serverPlayer, List.of(XuanhuanLoreIntegration.node(knowledge)));
      List<TechniqueUnlockService.ItemProgress> items = new ArrayList<>();

      for (CultivationFocus.ItemCost cost : focus.unlockCosts()) {
         int owned = 0;
         Optional<Item> item = BuiltInRegistries.ITEM.getOptional(cost.itemId());
         if (item.isPresent()) {
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
               ItemStack stack = player.getInventory().getItem(slot);
               if (stack.is(item.get())) {
                  owned += stack.getCount();
               }
            }
         }

         items.add(new TechniqueUnlockService.ItemProgress(cost.itemId(), cost.count(), owned));
      }

      return new TechniqueUnlockService.UnlockCheck(
         focus.isUnlocked(player),
         focus == CultivationFocus.CIRCULATION || ArcanaPower.getCultivationLevel(player) > 0,
         realm >= focus.requiredRealm(),
         knowledgeMet,
         items.stream().allMatch(TechniqueUnlockService.ItemProgress::met),
         focus.requiredRealm(),
         realm,
         knowledge,
         items
      );
   }

   public static boolean attemptUnlock(ServerPlayer player, CultivationFocus focus) {
      TechniqueUnlockService.UnlockCheck check = inspect(player, focus);
      if (check.alreadyUnlocked()) {
         ArcanaPower.setCultivationFocus(player, focus);
         return true;
      } else if (!check.initiationMet()) {
         return fail(player, "need_initiation");
      } else if (!check.realmMet()) {
         return fail(player, "need_realm", Component.translatable(RealmBreakthrough.realmNameKey(focus.requiredRealm())));
      } else if (!check.knowledgeMet()) {
         return fail(player, "need_knowledge", Component.translatable("lore.earth_xuanxue.xua." + focus.requiredKnowledgeSlug()));
      } else if (!check.itemsMet()) {
         return fail(player, "need_items");
      } else if (!player.getAbilities().instabuild && !consumeCosts(player, focus)) {
         return fail(player, "need_items");
      } else {
         ArcanaPower.unlockFocus(player, focus);
         XuanhuanLoreIntegration.grantNode(player, XuanhuanLoreIntegration.focusNode(focus));
         ArcanaPower.setCultivationFocus(player, focus);
         player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8F, 1.0F);
         player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.2F);
         player.sendSystemMessage(
            Component.translatable("message.earth_xuanxue.technique.unlocked", Component.translatable(focus.titleKey())).withStyle(ChatFormatting.GOLD)
         );
         if (focus.isSpecialized()) {
            XuanhuanAdvancements.grant(player, "master_school_art");
         }

         return true;
      }
   }

   private static boolean fail(ServerPlayer player, String reason, Object... args) {
      player.sendSystemMessage(Component.translatable("message.earth_xuanxue.technique." + reason, args).withStyle(ChatFormatting.YELLOW));
      return false;
   }

   private static boolean consumeCosts(ServerPlayer player, CultivationFocus focus) {
      Map<Integer, Integer> reserved = new LinkedHashMap<>();

      for (CultivationFocus.ItemCost cost : focus.unlockCosts()) {
         Optional<Item> item = BuiltInRegistries.ITEM.getOptional(cost.itemId());
         if (item.isEmpty()) {
            return false;
         }

         int remaining = cost.count();

         for (int slot = 0; slot < player.getInventory().getContainerSize() && remaining > 0; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(item.get())) {
               int take = Math.min(remaining, stack.getCount() - reserved.getOrDefault(slot, 0));
               if (take > 0) {
                  reserved.merge(slot, take, Integer::sum);
                  remaining -= take;
               }
            }
         }

         if (remaining > 0) {
            return false;
         }
      }

      reserved.forEach((slotx, count) -> player.getInventory().getItem(slotx).shrink(count));
      player.getInventory().setChanged();
      return true;
   }

   public record ItemProgress(Identifier itemId, int required, int owned) {
      public boolean met() {
         return this.owned >= this.required;
      }
   }

   public record UnlockCheck(
      boolean alreadyUnlocked,
      boolean initiationMet,
      boolean realmMet,
      boolean knowledgeMet,
      boolean itemsMet,
      int requiredRealm,
      int currentRealm,
      String requiredKnowledgeSlug,
      List<TechniqueUnlockService.ItemProgress> items
   ) {
      public UnlockCheck(
         boolean alreadyUnlocked,
         boolean initiationMet,
         boolean realmMet,
         boolean knowledgeMet,
         boolean itemsMet,
         int requiredRealm,
         int currentRealm,
         String requiredKnowledgeSlug,
         List<TechniqueUnlockService.ItemProgress> items
      ) {
         items = List.copyOf(items);
         this.alreadyUnlocked = alreadyUnlocked;
         this.initiationMet = initiationMet;
         this.realmMet = realmMet;
         this.knowledgeMet = knowledgeMet;
         this.itemsMet = itemsMet;
         this.requiredRealm = requiredRealm;
         this.currentRealm = currentRealm;
         this.requiredKnowledgeSlug = requiredKnowledgeSlug;
         this.items = items;
      }

      public boolean canUnlock() {
         return !this.alreadyUnlocked && this.initiationMet && this.realmMet && this.knowledgeMet && this.itemsMet;
      }
   }
}
