package com.xxsx.earth.xuanxue;

import java.util.List;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public enum CultivationFocus {
   CIRCULATION(0, "circulation", CultivationFocus.Category.FOUNDATION, 0, null, List.of()),
   BODY_TEMPERING(
      1, "body_tempering", CultivationFocus.Category.FOUNDATION, 1, null, List.of(cost("earth_xuanxue:spirit_iron_ingot", 4), cost("minecraft:bone_meal", 8))
   ),
   FETAL_BREATH(
      2,
      "fetal_breath",
      CultivationFocus.Category.FOUNDATION,
      1,
      null,
      List.of(cost("earth_xuanxue:spirit_spring_bottle", 2), cost("minecraft:prismarine_shard", 4))
   ),
   BIGU(3, "bigu", CultivationFocus.Category.FOUNDATION, 1, "herb_tasting", List.of(cost("earth_xuanxue:spirit_herb", 4), cost("minecraft:wheat", 8))),
   SWORD_HALBERD_ART(
      4,
      "sword_halberd_art",
      CultivationFocus.Category.SPECIALIZED,
      2,
      "spirit_materials",
      List.of(cost("earth_xuanxue:spirit_crystal_shard", 6), cost("earth_xuanxue:spirit_iron_ingot", 4))
   ),
   ALCHEMY_ART(
      5,
      "alchemy_art",
      CultivationFocus.Category.SPECIALIZED,
      1,
      "pill_refining",
      List.of(cost("minecraft:blaze_powder", 4), cost("earth_xuanxue:spirit_herb", 6))
   ),
   TALISMAN_ART(
      6,
      "talisman_art",
      CultivationFocus.Category.SPECIALIZED,
      1,
      "talisman_basics",
      List.of(cost("earth_xuanxue:cinnabar_spirit_ink", 4), cost("earth_xuanxue:talisman_paper", 8))
   ),
   ARRAY_ART(
      7,
      "array_art",
      CultivationFocus.Category.SPECIALIZED,
      2,
      "array_basics",
      List.of(cost("earth_xuanxue:array_rune_stone", 6), cost("earth_xuanxue:spirit_stone", 2))
   );

   private final int id;
   private final String path;
   private final CultivationFocus.Category category;
   private final int requiredRealm;
   private final String requiredKnowledgeSlug;
   private final List<CultivationFocus.ItemCost> unlockCosts;

   private CultivationFocus(
      int id, String path, CultivationFocus.Category category, int requiredRealm, String requiredKnowledgeSlug, List<CultivationFocus.ItemCost> unlockCosts
   ) {
      this.id = id;
      this.path = path;
      this.category = category;
      this.requiredRealm = requiredRealm;
      this.requiredKnowledgeSlug = requiredKnowledgeSlug;
      this.unlockCosts = List.copyOf(unlockCosts);
   }

   private static CultivationFocus.ItemCost cost(String itemId, int count) {
      return new CultivationFocus.ItemCost(Identifier.parse(itemId), count);
   }

   public int id() {
      return this.id;
   }

   public String path() {
      return this.path;
   }

   public CultivationFocus.Category category() {
      return this.category;
   }

   public int requiredRealm() {
      return this.requiredRealm;
   }

   public String requiredKnowledgeSlug() {
      return this.requiredKnowledgeSlug;
   }

   public List<CultivationFocus.ItemCost> unlockCosts() {
      return this.unlockCosts;
   }

   public String titleKey() {
      return "screen.earth_xuanxue.cultivation.focus." + this.path;
   }

   public String descriptionKey() {
      return this.titleKey() + ".desc";
   }

   public String effectSummaryKey() {
      return this.titleKey() + ".effect";
   }

   public boolean isSpecialized() {
      return this.category == CultivationFocus.Category.SPECIALIZED;
   }

   public boolean isUnlocked(Player player) {
      return ArcanaPower.getFocusLevel(player, this) > 0
         && !(player instanceof ServerPlayer serverPlayer && !XuanhuanLoreIntegration.knowsFocus(serverPlayer, this));
   }

   public static CultivationFocus byId(int id) {
      for (CultivationFocus focus : values()) {
         if (focus.id == id) {
            return focus;
         }
      }

      return CIRCULATION;
   }

   public static enum Category {
      FOUNDATION,
      SPECIALIZED;
   }

   public record ItemCost(Identifier itemId, int count) {
   }
}
