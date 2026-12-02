package com.xxsx.earth.xuanxue;

import java.util.ArrayList;
import java.util.Locale;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class ArcanaPower {
   private static final String ARCANA_PREFIX = "earth_arcana.";
   private static final String LEGACY_ARCANA_PREFIX = "earth_online_arcana.";
   public static final String CURRENT_MANA = "earth_arcana.current_mana";
   public static final String BASE_MANA = "earth_arcana.base_mana";
   public static final String XUANHUAN_MANA_BONUS = "earth_arcana.xuanhuan_mana_bonus";
   public static final String MAGIC_MANA_BONUS = "earth_arcana.magic_mana_bonus";
   public static final String EQUIPMENT_MANA_BONUS = "earth_arcana.equipment_mana_bonus";
   public static final String TEMPORARY_MANA_BONUS = "earth_arcana.temporary_mana_bonus";
   public static final String QI_ABSORPTION_RATE = "earth_arcana.qi_absorption_rate";
   public static final String MAGIC_ATTUNEMENT_RATE = "earth_arcana.magic_attunement_rate";
   public static final String CULTIVATION_LEVEL = "earth_arcana.cultivation_level";
   public static final String REALM = "earth_arcana.realm";
   public static final String REALM_MANA_BONUS = "earth_arcana.realm_mana_bonus";
   public static final String MAGIC_RESEARCH_LEVEL = "earth_arcana.magic_research_level";
   public static final String FASTING_FOOD_BONUS = "earth_arcana.fasting_food_bonus";
   public static final String BREATH_CAPACITY_BONUS = "earth_arcana.breath_capacity_bonus";
   public static final String ENDURANCE_BONUS = "earth_arcana.endurance_bonus";
   public static final String BODY_TEMPERING_BONUS = "earth_arcana.body_tempering_bonus";
   public static final String BIGU_LEVEL = "earth_arcana.bigu_level";
   public static final String BODY_TEMPERING_LEVEL = "earth_arcana.body_tempering_level";
   public static final String FETAL_BREATH_LEVEL = "earth_arcana.fetal_breath_level";
   public static final String SWORD_HALBERD_ART_LEVEL = "earth_arcana.sword_halberd_art_level";
   public static final String ALCHEMY_ART_LEVEL = "earth_arcana.alchemy_art_level";
   public static final String TALISMAN_ART_LEVEL = "earth_arcana.talisman_art_level";
   public static final String ARRAY_ART_LEVEL = "earth_arcana.array_art_level";
   public static final String CULTIVATION_XP = "earth_arcana.cultivation_xp";
   public static final String BIGU_XP = "earth_arcana.bigu_xp";
   public static final String BODY_TEMPERING_XP = "earth_arcana.body_tempering_xp";
   public static final String FETAL_BREATH_XP = "earth_arcana.fetal_breath_xp";
   public static final String SWORD_HALBERD_ART_XP = "earth_arcana.sword_halberd_art_xp";
   public static final String ALCHEMY_ART_XP = "earth_arcana.alchemy_art_xp";
   public static final String TALISMAN_ART_XP = "earth_arcana.talisman_art_xp";
   public static final String ARRAY_ART_XP = "earth_arcana.array_art_xp";
   public static final String QI_MEDITATION_COOLDOWN_UNTIL = "earth_arcana.qi_meditation_cooldown_until";
   public static final String XUANHUAN_SKILL_COOLDOWN_UNTIL = "earth_arcana.xuanhuan_skill_cooldown_until";
   public static final String CULTIVATION_FOCUS = "earth_arcana.cultivation_focus";
   public static final String DIVINATION_DAY = "earth_arcana.divination_day";
   private static final double DEFAULT_BASE_MANA = 20.0;
   private static final double MAX_REASONABLE_MANA = 1000000.0;
   public static final int QI_MEDITATION_COOLDOWN_TICKS = 360;
   public static final int XUANHUAN_SKILL_COOLDOWN_TICKS = 240;
   public static final int MAX_CULTIVATION_LEVEL = 10;

   private ArcanaPower() {
   }

   public static double getBaseMana(Player player) {
      return Math.max(0.0, data(player).getDoubleOr("earth_arcana.base_mana", 20.0));
   }

   public static double getXuanhuanBonus(Player player) {
      return Math.max(0.0, data(player).getDoubleOr("earth_arcana.xuanhuan_mana_bonus", 0.0));
   }

   public static double getMagicBonus(Player player) {
      return Math.max(0.0, data(player).getDoubleOr("earth_arcana.magic_mana_bonus", 0.0));
   }

   public static double getMaxMana(Player player) {
      CompoundTag tag = data(player);
      double max = getBaseMana(player)
         + getXuanhuanBonus(player)
         + getMagicBonus(player)
         + Math.max(0.0, tag.getDoubleOr("earth_arcana.equipment_mana_bonus", 0.0))
         + Math.max(0.0, tag.getDoubleOr("earth_arcana.temporary_mana_bonus", 0.0));
      return clamp(max, 0.0, 1000000.0);
   }

   public static double getCurrentMana(Player player) {
      double max = getMaxMana(player);
      return clamp(data(player).getDoubleOr("earth_arcana.current_mana", max), 0.0, max);
   }

   public static void setCurrentMana(Player player, double value) {
      data(player).putDouble("earth_arcana.current_mana", clamp(value, 0.0, getMaxMana(player)));
   }

   public static boolean trySpendMana(Player player, double amount) {
      double cost = Math.max(0.0, amount);
      double current = getCurrentMana(player);
      if (current + 1.0E-4 < cost) {
         return false;
      } else {
         setCurrentMana(player, current - cost);
         return true;
      }
   }

   public static boolean canSpendMana(Player player, double amount) {
      double cost = Math.max(0.0, amount);
      return getCurrentMana(player) + 1.0E-4 >= cost;
   }

   public static int getCultivationLevel(Player player) {
      return Math.max(0, data(player).getIntOr("earth_arcana.cultivation_level", 0));
   }

   public static int getRealm(Player player) {
      return Math.max(0, Math.min(5, data(player).getIntOr("earth_arcana.realm", 0)));
   }

   public static void setRealm(Player player, int realm) {
      data(player).putInt("earth_arcana.realm", Math.max(0, Math.min(5, realm)));
   }

   public static void addXuanhuanManaBonus(Player player, double amount) {
      if (Double.isFinite(amount) && !(amount <= 0.0)) {
         CompoundTag tag = data(player);
         tag.putDouble("earth_arcana.xuanhuan_mana_bonus", Math.max(0.0, tag.getDoubleOr("earth_arcana.xuanhuan_mana_bonus", 0.0)) + amount);
      }
   }

   public static double getQiAbsorptionRate(Player player) {
      return Math.max(0.0, data(player).getDoubleOr("earth_arcana.qi_absorption_rate", 0.0));
   }

   public static int getBiguLevel(Player player) {
      return Math.max(0, data(player).getIntOr("earth_arcana.bigu_level", 0));
   }

   public static int getBodyTemperingLevel(Player player) {
      return Math.max(0, data(player).getIntOr("earth_arcana.body_tempering_level", 0));
   }

   public static int getFetalBreathLevel(Player player) {
      return Math.max(0, data(player).getIntOr("earth_arcana.fetal_breath_level", 0));
   }

   public static int getFocusLevel(Player player, CultivationFocus focus) {
      return switch (focus) {
         case CIRCULATION -> getCultivationLevel(player);
         case BODY_TEMPERING -> getBodyTemperingLevel(player);
         case FETAL_BREATH -> getFetalBreathLevel(player);
         case BIGU -> getBiguLevel(player);
         case SWORD_HALBERD_ART, ALCHEMY_ART, TALISMAN_ART, ARRAY_ART -> Math.max(0, data(player).getIntOr(levelKey(focus), 0));
      };
   }

   public static boolean unlockFocus(Player player, CultivationFocus focus) {
      boolean newlyUnlocked = getFocusLevel(player, focus) <= 0;
      if (newlyUnlocked) {
         switch (focus) {
            case CIRCULATION:
               learnQiGuiding(player);
               break;
            case BODY_TEMPERING:
               if (!learnBodyTempering(player)) {
                  initializeFocus(player, focus);
               }
               break;
            case FETAL_BREATH:
               if (!learnFetalBreath(player)) {
                  initializeFocus(player, focus);
               }
               break;
            case BIGU:
               if (!learnBigu(player)) {
                  initializeFocus(player, focus);
               }
               break;
            case SWORD_HALBERD_ART:
            case ALCHEMY_ART:
            case TALISMAN_ART:
            case ARRAY_ART:
               initializeFocus(player, focus);
         }
      }

      data(player).putInt("earth_arcana.cultivation_focus", focus.id());
      return newlyUnlocked;
   }

   private static void initializeFocus(Player player, CultivationFocus focus) {
      CompoundTag tag = data(player);
      tag.putInt(levelKey(focus), 1);
      tag.putInt(xpKey(focus), 0);
   }

   public static int getFocusXp(Player player, CultivationFocus focus) {
      return Math.max(0, data(player).getIntOr(xpKey(focus), 0));
   }

   public static int getFocusXpNeeded(Player player, CultivationFocus focus) {
      return xpNeededForLevel(getFocusLevel(player, focus));
   }

   public static ArcanaPower.ProgressResult addCultivationExperience(Player player, CultivationFocus focus, int amount) {
      if (player instanceof ServerPlayer serverPlayer && !XuanhuanLoreIntegration.knowsFocus(serverPlayer, focus)) {
         int cur = getFocusLevel(player, focus);
         return new ArcanaPower.ProgressResult(cur, cur, getFocusXp(player, focus), getFocusXpNeeded(player, focus), 0, false, cur >= 10);
      } else {
         int previousLevel = getFocusLevel(player, focus);
         if (previousLevel > 0 && amount > 0 && previousLevel < 10) {
            CompoundTag tag = data(player);
            int level = previousLevel;
            int xp = getFocusXp(player, focus) + amount;
            double manaBefore = getCurrentMana(player);

            while (level < 10) {
               int needed = xpNeededForLevel(level);
               if (xp < needed) {
                  break;
               }

               xp -= needed;
               level++;
               applyLevelReward(tag, focus);
            }

            if (level >= 10) {
               xp = 0;
            }

            tag.putInt(levelKey(focus), level);
            tag.putInt(xpKey(focus), xp);
            if (level > previousLevel) {
               setCurrentMana(player, manaBefore + 4.0 * (level - previousLevel));
            }

            return new ArcanaPower.ProgressResult(previousLevel, level, xp, xpNeededForLevel(level), amount, level > previousLevel, level >= 10);
         } else {
            return new ArcanaPower.ProgressResult(
               previousLevel, previousLevel, getFocusXp(player, focus), getFocusXpNeeded(player, focus), 0, false, previousLevel >= 10
            );
         }
      }
   }

   public static double getFastingFoodBonus(Player player) {
      return Math.max(0.0, data(player).getDoubleOr("earth_arcana.fasting_food_bonus", 0.0));
   }

   public static double getBreathCapacityBonus(Player player) {
      return Math.max(0.0, data(player).getDoubleOr("earth_arcana.breath_capacity_bonus", 0.0));
   }

   public static double getEnduranceBonus(Player player) {
      return Math.max(0.0, data(player).getDoubleOr("earth_arcana.endurance_bonus", 0.0));
   }

   public static double getBodyTemperingBonus(Player player) {
      return Math.max(0.0, data(player).getDoubleOr("earth_arcana.body_tempering_bonus", 0.0));
   }

   public static double getExhaustionReduction(Player player) {
      return ArcanaBalance.exhaustionReduction(getEnduranceBonus(player), getFastingFoodBonus(player));
   }

   public static double getCombatDamageReduction(Player player) {
      return ArcanaBalance.combatDamageReduction(getBodyTemperingBonus(player));
   }

   public static double getBreathMultiplier(Player player) {
      return ArcanaBalance.breathMultiplier(getBreathCapacityBonus(player));
   }

   public static CultivationFocus getCultivationFocus(Player player) {
      CultivationFocus focus = CultivationFocus.byId(data(player).getIntOr("earth_arcana.cultivation_focus", 0));
      return focus.isUnlocked(player) ? focus : CultivationFocus.CIRCULATION;
   }

   public static boolean setCultivationFocus(Player player, CultivationFocus focus) {
      if (focus.isUnlocked(player) && getCultivationFocus(player) != focus) {
         data(player).putInt("earth_arcana.cultivation_focus", focus.id());
         return true;
      } else {
         return false;
      }
   }

   public static int getCultivationFocusMask(Player player) {
      int mask = 0;

      for (CultivationFocus focus : CultivationFocus.values()) {
         if (focus.isUnlocked(player)) {
            mask |= 1 << focus.id();
         }
      }

      return mask;
   }

   public static boolean learnQiGuiding(Player player) {
      CompoundTag tag = data(player);
      if (getCultivationLevel(player) > 0) {
         return false;
      } else {
         tag.putInt("earth_arcana.cultivation_level", 1);
         tag.putInt("earth_arcana.cultivation_xp", 0);
         add(tag, "earth_arcana.xuanhuan_mana_bonus", 30.0);
         add(tag, "earth_arcana.qi_absorption_rate", 0.08);
         add(tag, "earth_arcana.endurance_bonus", 0.04);
         setCurrentMana(player, getMaxMana(player));
         if (player instanceof ServerPlayer serverPlayer) {
            ArcanaEvents.onQiGuidingLearned(serverPlayer);
         }

         return true;
      }
   }

   public static boolean learnBigu(Player player) {
      CompoundTag tag = data(player);
      if (getCultivationLevel(player) > 0 && getBiguLevel(player) <= 0) {
         tag.putInt("earth_arcana.bigu_level", 1);
         tag.putInt("earth_arcana.bigu_xp", 0);
         add(tag, "earth_arcana.fasting_food_bonus", 0.6);
         add(tag, "earth_arcana.endurance_bonus", 0.1);
         add(tag, "earth_arcana.xuanhuan_mana_bonus", 10.0);
         setCurrentMana(player, getMaxMana(player));
         return true;
      } else {
         return false;
      }
   }

   public static boolean learnBodyTempering(Player player) {
      CompoundTag tag = data(player);
      if (getCultivationLevel(player) > 0 && getBodyTemperingLevel(player) <= 0) {
         tag.putInt("earth_arcana.body_tempering_level", 1);
         tag.putInt("earth_arcana.body_tempering_xp", 0);
         add(tag, "earth_arcana.body_tempering_bonus", 0.45);
         add(tag, "earth_arcana.endurance_bonus", 0.22);
         add(tag, "earth_arcana.breath_capacity_bonus", 60.0);
         add(tag, "earth_arcana.xuanhuan_mana_bonus", 15.0);
         setCurrentMana(player, getMaxMana(player));
         return true;
      } else {
         return false;
      }
   }

   public static boolean learnFetalBreath(Player player) {
      CompoundTag tag = data(player);
      if (getCultivationLevel(player) > 0 && getFetalBreathLevel(player) <= 0) {
         tag.putInt("earth_arcana.fetal_breath_level", 1);
         tag.putInt("earth_arcana.fetal_breath_xp", 0);
         add(tag, "earth_arcana.breath_capacity_bonus", 180.0);
         add(tag, "earth_arcana.endurance_bonus", 0.08);
         add(tag, "earth_arcana.xuanhuan_mana_bonus", 12.0);
         setCurrentMana(player, getMaxMana(player));
         return true;
      } else {
         return false;
      }
   }

   public static boolean learnBodyTemperingFromLore(Player player) {
      CompoundTag tag = data(player);
      if (getBodyTemperingLevel(player) > 0) {
         return false;
      } else {
         tag.putInt("earth_arcana.body_tempering_level", 1);
         tag.putInt("earth_arcana.body_tempering_xp", 0);
         add(tag, "earth_arcana.body_tempering_bonus", 0.45);
         add(tag, "earth_arcana.endurance_bonus", 0.22);
         add(tag, "earth_arcana.breath_capacity_bonus", 60.0);
         add(tag, "earth_arcana.xuanhuan_mana_bonus", 15.0);
         setCurrentMana(player, getMaxMana(player));
         return true;
      }
   }

   public static boolean learnFetalBreathFromLore(Player player) {
      CompoundTag tag = data(player);
      if (getFetalBreathLevel(player) > 0) {
         return false;
      } else {
         tag.putInt("earth_arcana.fetal_breath_level", 1);
         tag.putInt("earth_arcana.fetal_breath_xp", 0);
         add(tag, "earth_arcana.breath_capacity_bonus", 180.0);
         add(tag, "earth_arcana.endurance_bonus", 0.08);
         add(tag, "earth_arcana.xuanhuan_mana_bonus", 12.0);
         setCurrentMana(player, getMaxMana(player));
         return true;
      }
   }

   public static boolean learnBiguFromLore(Player player) {
      CompoundTag tag = data(player);
      if (getBiguLevel(player) > 0) {
         return false;
      } else {
         tag.putInt("earth_arcana.bigu_level", 1);
         tag.putInt("earth_arcana.bigu_xp", 0);
         add(tag, "earth_arcana.fasting_food_bonus", 0.6);
         add(tag, "earth_arcana.endurance_bonus", 0.1);
         add(tag, "earth_arcana.xuanhuan_mana_bonus", 10.0);
         setCurrentMana(player, getMaxMana(player));
         return true;
      }
   }

   public static long getDivinationDay(Player player) {
      return data(player).getLongOr("earth_arcana.divination_day", -1L);
   }

   public static void setDivinationDay(Player player, long day) {
      data(player).putLong("earth_arcana.divination_day", day);
   }

   public static long getQiMeditationCooldownTicks(Player player, Level level) {
      long until = data(player).getLongOr("earth_arcana.qi_meditation_cooldown_until", 0L);
      return Math.max(0L, until - level.getGameTime());
   }

   public static void startQiMeditationCooldown(Player player, Level level) {
      data(player).putLong("earth_arcana.qi_meditation_cooldown_until", level.getGameTime() + 360L);
   }

   public static long getSkillCooldownTicks(Player player, Level level) {
      long until = data(player).getLongOr("earth_arcana.xuanhuan_skill_cooldown_until", 0L);
      return Math.max(0L, until - level.getGameTime());
   }

   public static void startSkillCooldown(Player player, Level level) {
      data(player).putLong("earth_arcana.xuanhuan_skill_cooldown_until", level.getGameTime() + 240L);
   }

   public static String format(double value) {
      return Math.abs(value - Math.rint(value)) < 0.05 ? Integer.toString((int)Math.rint(value)) : String.format(Locale.ROOT, "%.1f", value);
   }

   static CompoundTag data(Player player) {
      CompoundTag data = player.getPersistentData();
      migrateLegacyData(data);
      return data;
   }

   static void migrateLegacyData(CompoundTag data) {
      for (String legacyKey : new ArrayList<>(data.keySet())) {
         if (legacyKey.startsWith("earth_online_arcana.")) {
            String currentKey = "earth_arcana." + legacyKey.substring("earth_online_arcana.".length());
            Tag value = data.get(legacyKey);
            if (value != null && data.get(currentKey) == null) {
               data.put(currentKey, value.copy());
            }

            data.remove(legacyKey);
         }
      }
   }

   private static void add(CompoundTag tag, String key, double amount) {
      tag.putDouble(key, Math.max(0.0, tag.getDoubleOr(key, 0.0) + amount));
   }

   private static int xpNeededForLevel(int level) {
      return ArcanaBalance.xpNeededForLevel(level, 10);
   }

   private static String levelKey(CultivationFocus focus) {
      return switch (focus) {
         case CIRCULATION -> "earth_arcana.cultivation_level";
         case BODY_TEMPERING -> "earth_arcana.body_tempering_level";
         case FETAL_BREATH -> "earth_arcana.fetal_breath_level";
         case BIGU -> "earth_arcana.bigu_level";
         case SWORD_HALBERD_ART -> "earth_arcana.sword_halberd_art_level";
         case ALCHEMY_ART -> "earth_arcana.alchemy_art_level";
         case TALISMAN_ART -> "earth_arcana.talisman_art_level";
         case ARRAY_ART -> "earth_arcana.array_art_level";
      };
   }

   private static String xpKey(CultivationFocus focus) {
      return switch (focus) {
         case CIRCULATION -> "earth_arcana.cultivation_xp";
         case BODY_TEMPERING -> "earth_arcana.body_tempering_xp";
         case FETAL_BREATH -> "earth_arcana.fetal_breath_xp";
         case BIGU -> "earth_arcana.bigu_xp";
         case SWORD_HALBERD_ART -> "earth_arcana.sword_halberd_art_xp";
         case ALCHEMY_ART -> "earth_arcana.alchemy_art_xp";
         case TALISMAN_ART -> "earth_arcana.talisman_art_xp";
         case ARRAY_ART -> "earth_arcana.array_art_xp";
      };
   }

   private static void applyLevelReward(CompoundTag tag, CultivationFocus focus) {
      switch (focus) {
         case CIRCULATION:
            add(tag, "earth_arcana.xuanhuan_mana_bonus", 6.0);
            add(tag, "earth_arcana.qi_absorption_rate", 0.012);
            add(tag, "earth_arcana.endurance_bonus", 0.01);
            break;
         case BODY_TEMPERING:
            add(tag, "earth_arcana.xuanhuan_mana_bonus", 4.0);
            add(tag, "earth_arcana.body_tempering_bonus", 0.09);
            add(tag, "earth_arcana.endurance_bonus", 0.04);
            break;
         case FETAL_BREATH:
            add(tag, "earth_arcana.xuanhuan_mana_bonus", 4.0);
            add(tag, "earth_arcana.breath_capacity_bonus", 30.0);
            add(tag, "earth_arcana.endurance_bonus", 0.02);
            break;
         case BIGU:
            add(tag, "earth_arcana.xuanhuan_mana_bonus", 3.0);
            add(tag, "earth_arcana.fasting_food_bonus", 0.12);
            add(tag, "earth_arcana.endurance_bonus", 0.025);
            break;
         case SWORD_HALBERD_ART:
            add(tag, "earth_arcana.xuanhuan_mana_bonus", 4.0);
            add(tag, "earth_arcana.body_tempering_bonus", 0.025);
            break;
         case ALCHEMY_ART:
            add(tag, "earth_arcana.xuanhuan_mana_bonus", 4.0);
            add(tag, "earth_arcana.qi_absorption_rate", 0.008);
            break;
         case TALISMAN_ART:
            add(tag, "earth_arcana.xuanhuan_mana_bonus", 4.0);
            add(tag, "earth_arcana.endurance_bonus", 0.015);
            break;
         case ARRAY_ART:
            add(tag, "earth_arcana.xuanhuan_mana_bonus", 5.0);
            add(tag, "earth_arcana.qi_absorption_rate", 0.01);
      }
   }

   private static double clamp(double value, double min, double max) {
      return ArcanaBalance.clamp(value, min, max);
   }

   public record ProgressResult(int previousLevel, int level, int xp, int xpNeeded, int gainedXp, boolean leveledUp, boolean atCap) {
   }
}
