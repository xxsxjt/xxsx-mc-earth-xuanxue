package com.xxsx.earth.xuanxue;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;

public final class XuanhuanAdvancements {
   private XuanhuanAdvancements() {
   }

   public static void grant(ServerPlayer player, String slug) {
      AdvancementHolder holder = player.level().getServer().getAdvancements().get(XuanhuanEarth.id("xuanxue/" + slug));
      if (holder != null) {
         PlayerAdvancements advancements = player.getAdvancements();

         for (String criterion : advancements.getOrStartProgress(holder).getRemainingCriteria()) {
            advancements.award(holder, criterion);
         }
      }
   }
}
