package com.xxsx.earth.xuanxue;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

public final class SpellExecutor {
   private SpellExecutor() {
   }

   public static SpellExecutor.Plan plan(ServerPlayer player, SpellGraph graph) {
      return plan(player, graph, InteractionHand.MAIN_HAND);
   }

   public static SpellExecutor.Plan plan(ServerPlayer player, SpellGraph graph, InteractionHand hand) {
      if (player != null && player.isSpectator()) {
         return SpellExecutor.Plan.reject("spectator", "spectators cannot cast spells");
      } else {
         SpellGraph resolved = resolve(graph);
         SpellGraph.Validation validation = resolved.validate();
         if (!validation.valid()) {
            return SpellExecutor.Plan.reject(validation.errorCode(), validation.message());
         } else {
            boolean builtIn = resolved.id().equals(SpellCatalog.WARD_TALISMAN.id()) || resolved.id().equals(SpellCatalog.CIRCULATION.id());
            if (!builtIn && player != null && !XuanhuanLoreIntegration.knowsSpellGraphs(player)) {
               return SpellExecutor.Plan.reject("lore_locked", "spell_graphs knowledge is required for custom spell graphs");
            } else if (resolved.id().equals(SpellCatalog.WARD_TALISMAN.id())) {
               ItemStack talisman = player.getItemInHand(hand);
               if (!talisman.is(XuanhuanEarth.BASIC_TALISMAN.get())) {
                  return SpellExecutor.Plan.reject("missing_talisman", "a charged talisman must be held");
               } else if (!TalismanComponent.isSealed(talisman)) {
                  return SpellExecutor.Plan.reject("talisman_empty", "the talisman carries no sealed field charge");
               } else {
                  double manaCost = resolved.manaCost();
                  if (!ArcanaPower.canSpendMana(player, manaCost)) {
                     return SpellExecutor.Plan.reject("mana_low", "not enough mana to excite the talisman");
                  } else {
                     if (resolved.energyCostAeu() > 0.0) {
                        if (resolved.requires(SpellSource.CHARGED_TALISMAN)) {
                           if (TalismanComponent.read(talisman).chargeAeu() < resolved.energyCostAeu()) {
                              return SpellExecutor.Plan.reject("talisman_low", "the sealed charge cannot pay the graph's AEU cost");
                           }
                        } else if (!resolved.requires(SpellSource.LOCAL_FIELD)) {
                           return SpellExecutor.Plan.reject("unsupported_energy_source", "ward AEU requires sealed charge or the local field");
                        }
                     }

                     return SpellExecutor.Plan.ok(resolved, resolved.energyCostAeu(), manaCost);
                  }
               }
            } else if (resolved.id().equals(SpellCatalog.CIRCULATION.id())) {
               if (ArcanaPower.getCultivationLevel(player) <= 0) {
                  return SpellExecutor.Plan.reject("requires_technique", "learn the qi guiding method first");
               } else {
                  double absorption = ArcanaPower.getQiAbsorptionRate(player);
                  if (absorption <= 0.0) {
                     return SpellExecutor.Plan.reject("no_absorption", "the current route cannot absorb ambient qi");
                  } else if (!resolved.requires(SpellSource.LOCAL_FIELD)) {
                     return SpellExecutor.Plan.reject("unsupported_energy_source", "circulation requires the local field");
                  } else {
                     return !ArcanaPower.canSpendMana(player, resolved.manaCost())
                        ? SpellExecutor.Plan.reject("mana_low", "not enough mana for circulation")
                        : SpellExecutor.Plan.ok(resolved, resolved.energyCostAeu(), resolved.manaCost());
                  }
               }
            } else {
               return SpellExecutor.Plan.reject("unknown_graph", "no executor is registered for " + resolved.id());
            }
         }
      }
   }

   private static SpellGraph resolve(SpellGraph graph) {
      if (graph == null) {
         throw new IllegalArgumentException("spell graph is required");
      } else {
         SpellGraph loaded = SpellGraphLoader.find(graph.id());
         return loaded == null ? graph : loaded;
      }
   }

   public static boolean commitTalisman(ServerLevel level, ServerPlayer player) {
      return commitTalisman(level, player, InteractionHand.MAIN_HAND);
   }

   public static boolean commitTalisman(ServerLevel level, ServerPlayer player, InteractionHand hand) {
      SpellExecutor.Plan plan = plan(player, SpellCatalog.wardTalisman(), hand);
      if (!plan.accepted()) {
         return false;
      } else {
         boolean drawField = plan.aeuCost() > 0.0 && !plan.graph().requires(SpellSource.CHARGED_TALISMAN);
         if (drawField) {
            if (level == null) {
               return false;
            }

            ArcanaChunkField.Reading reading = Spirituality.reading(level, player.blockPosition());
            if (SpiritFieldLedger.availableField(reading.value(), reading.depletion()) < SpiritFieldLedger.fieldCostOfAeu(plan.aeuCost())) {
               return false;
            }
         }

         if (!ArcanaPower.trySpendMana(player, plan.manaCost())) {
            return false;
         } else {
            if (drawField) {
               Spirituality.consumeField(level, player.blockPosition(), plan.aeuCost());
            }

            if (!player.getAbilities().instabuild) {
               player.getItemInHand(hand).shrink(1);
            }

            XuanhuanJourney.complete(player, XuanhuanJourney.Milestone.ARTIFACT_USE);
            if (level != null) {
               CultivationNetwork.broadcastVisual(player, CultivationVisualAction.TALISMAN);
               XuanhuanEffects.talismanActivation(level, player.position());
            }

            return true;
         }
      }
   }

   public static SpellExecutor.CirculationCommit commitCirculation(
      ServerLevel level, ServerPlayer player, ArcanaChunkField.Reading reading, double ambientLevels
   ) {
      SpellExecutor.Plan plan = plan(player, SpellCatalog.circulation());
      if (!plan.accepted()) {
         return SpellExecutor.CirculationCommit.reject(plan.errorCode(), plan.message());
      } else {
         double overheadField = SpiritFieldLedger.fieldCostOfAeu(plan.aeuCost());
         double usable = SpiritFieldLedger.availableField(reading.value(), reading.depletion());
         double ambient = Double.isFinite(ambientLevels) ? Math.max(0.0, ambientLevels) : 0.0;
         double absorption = ArcanaPower.getQiAbsorptionRate(player);
         double absorbedField = SpiritFieldLedger.meditationFieldCost(ambient, absorption);
         double totalField = overheadField + absorbedField;
         if (totalField <= 1.0E-4) {
            return SpellExecutor.CirculationCommit.reject("empty_graph", "circulation did not request any field energy");
         } else if (usable + 1.0E-4 < totalField) {
            return SpellExecutor.CirculationCommit.reject("field_low", "the local qi field cannot support this cycle");
         } else {
            double manaGain = SpiritFieldLedger.meditationMana(ambient, absorption);
            if (SpiritFieldLedger.isNegligible(manaGain)) {
               return SpellExecutor.CirculationCommit.reject("no_gain", "this cycle would not restore any mana");
            } else {
               double before = ArcanaPower.getCurrentMana(player);
               double afterCost = before - plan.manaCost();
               double restored = Math.min(manaGain, Math.max(0.0, ArcanaPower.getMaxMana(player) - afterCost));
               if (SpiritFieldLedger.isNegligible(restored)) {
                  return SpellExecutor.CirculationCommit.reject("mana_full", "the mana pool is already full");
               } else if (!ArcanaPower.trySpendMana(player, plan.manaCost())) {
                  return SpellExecutor.CirculationCommit.reject("mana_low", "not enough mana for circulation");
               } else {
                  ArcanaPower.setCurrentMana(player, afterCost + restored);
                  double aeuDrawn = totalField * 10.0;
                  Spirituality.consumeFieldLevels(level, player.blockPosition(), totalField);
                  return SpellExecutor.CirculationCommit.ok(aeuDrawn, totalField, restored);
               }
            }
         }
      }
   }

   public record CirculationCommit(boolean accepted, double aeuDrawn, double fieldCost, double manaRestored, String errorCode, String message) {
      public static SpellExecutor.CirculationCommit ok(double aeuDrawn, double fieldCost, double manaRestored) {
         return new SpellExecutor.CirculationCommit(true, aeuDrawn, fieldCost, manaRestored, "", "");
      }

      public static SpellExecutor.CirculationCommit reject(String code, String message) {
         return new SpellExecutor.CirculationCommit(false, 0.0, 0.0, 0.0, code, message);
      }
   }

   public record Plan(boolean accepted, SpellGraph graph, double aeuCost, double manaCost, String errorCode, String message) {
      public static SpellExecutor.Plan ok(SpellGraph graph, double aeuCost, double manaCost) {
         return new SpellExecutor.Plan(true, graph, aeuCost, manaCost, "", "");
      }

      public static SpellExecutor.Plan reject(String code, String message) {
         return new SpellExecutor.Plan(false, null, 0.0, 0.0, code, message);
      }
   }
}
