package com.xxsx.earth.xuanxue;

import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class TechniqueBonusPolicy {
   private TechniqueBonusPolicy() {
   }

   public static double weaponDamageMultiplier(int level) {
      return level <= 0 ? 1.0 : 1.1400000000000001 + Math.min(10, level) * 0.041;
   }

   public static double weaponDamageMultiplier(Player player) {
      return weaponDamageMultiplier(ArcanaPower.getFocusLevel(player, CultivationFocus.SWORD_HALBERD_ART));
   }

   public static double weaponCritManaGain(int level) {
      return level <= 0 ? 0.0 : 2.5 + Math.min(10, level) * 0.55;
   }

   public static double weaponCritManaGain(Player player) {
      return weaponCritManaGain(ArcanaPower.getFocusLevel(player, CultivationFocus.SWORD_HALBERD_ART));
   }

   public static double alchemySpeedMultiplier(int level) {
      return level <= 0 ? 1.0 : 1.16 + Math.min(10, level) * 0.034;
   }

   public static double alchemySpeedMultiplier(Player player) {
      return alchemySpeedMultiplier(ArcanaPower.getFocusLevel(player, CultivationFocus.ALCHEMY_ART));
   }

   public static double alchemyGradeUpgradeChance(int level) {
      return level <= 0 ? 0.0 : Math.min(0.65, 0.15 + Math.min(10, level) * 0.05);
   }

   public static double alchemyGradeUpgradeChance(Player player) {
      return alchemyGradeUpgradeChance(ArcanaPower.getFocusLevel(player, CultivationFocus.ALCHEMY_ART));
   }

   public static double alchemyDoubleYieldChance(int level) {
      return level <= 0 ? 0.0 : Math.min(0.4, 0.08 + Math.min(10, level) * 0.032);
   }

   public static double alchemyDoubleYieldChance(Player player) {
      return alchemyDoubleYieldChance(ArcanaPower.getFocusLevel(player, CultivationFocus.ALCHEMY_ART));
   }

   public static double pillDurationMultiplier(int level) {
      return level <= 0 ? 1.0 : 1.1 + Math.min(10, level) * 0.025;
   }

   public static double pillDurationMultiplier(Player player) {
      return pillDurationMultiplier(ArcanaPower.getFocusLevel(player, CultivationFocus.ALCHEMY_ART));
   }

   public static double pillToxicityReduction(int level) {
      return level <= 0 ? 0.0 : Math.min(0.5, 0.15 + Math.min(10, level) * 0.035);
   }

   public static double pillToxicityReduction(Player player) {
      return pillToxicityReduction(ArcanaPower.getFocusLevel(player, CultivationFocus.ALCHEMY_ART));
   }

   public static double talismanCraftFieldCostMultiplier(int level) {
      return level <= 0 ? 1.0 : Math.max(0.5, 1.0 - (0.2 + Math.min(10, level) * 0.03));
   }

   public static double talismanCraftFieldCostMultiplier(Player player) {
      return talismanCraftFieldCostMultiplier(ArcanaPower.getFocusLevel(player, CultivationFocus.TALISMAN_ART));
   }

   public static double talismanPowerMultiplier(int level) {
      return level <= 0 ? 1.0 : 1.24 + Math.min(10, level) * 0.056;
   }

   public static double talismanPowerMultiplier(Player player) {
      return talismanPowerMultiplier(ArcanaPower.getFocusLevel(player, CultivationFocus.TALISMAN_ART));
   }

   public static double talismanCooldownMultiplier(int level) {
      return level <= 0 ? 1.0 : Math.max(0.65, 1.0 - (0.12 + Math.min(10, level) * 0.023));
   }

   public static double talismanCooldownMultiplier(Player player) {
      return talismanCooldownMultiplier(ArcanaPower.getFocusLevel(player, CultivationFocus.TALISMAN_ART));
   }

   public static double talismanExtraChargeBonus(int level) {
      return level <= 0 ? 0.0 : 4.0 + Math.min(10, level) * 1.6;
   }

   public static double talismanExtraChargeBonus(Player player) {
      return talismanExtraChargeBonus(ArcanaPower.getFocusLevel(player, CultivationFocus.TALISMAN_ART));
   }

   public static double arraySpeedMultiplier(int level) {
      return level <= 0 ? 1.0 : 1.25 + Math.min(10, level) * 0.06;
   }

   public static double arraySpeedMultiplier(Player player) {
      return arraySpeedMultiplier(ArcanaPower.getFocusLevel(player, CultivationFocus.ARRAY_ART));
   }

   public static double arrayDepletionMultiplier(int level) {
      return level <= 0 ? 1.0 : Math.max(0.5, 1.0 - (0.18 + Math.min(10, level) * 0.032));
   }

   public static double arrayDepletionMultiplier(Player player) {
      return arrayDepletionMultiplier(ArcanaPower.getFocusLevel(player, CultivationFocus.ARRAY_ART));
   }

   public static double spiritStoneCaptureBonus(int level) {
      return level <= 0 ? 0.0 : Math.min(0.15, 0.03 + Math.min(10, level) * 0.012);
   }

   public static double spiritStoneCaptureBonus(Player player) {
      return spiritStoneCaptureBonus(ArcanaPower.getFocusLevel(player, CultivationFocus.ARRAY_ART));
   }

   public static boolean isSwordOrHalberd(ItemStack stack) {
      return stack.getItem() instanceof AstralHalberdItem || stack.is(ItemTags.SWORDS) || stack.getItem() instanceof SpiritImplementItem;
   }
}
