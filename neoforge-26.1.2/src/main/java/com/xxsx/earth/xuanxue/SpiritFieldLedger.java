package com.xxsx.earth.xuanxue;

public final class SpiritFieldLedger {
   public static final double FIELD_MAX = 100.0;
   public static final double AEU_PER_FIELD_UNIT = 10.0;
   private static final double EPSILON = 1.0E-6;

   private SpiritFieldLedger() {
   }

   public static double availableField(double level, double depletion) {
      return Double.isFinite(level) ? Math.max(0.0, Math.min(100.0, level)) : 0.0;
   }

   public static SpiritFieldLedger.GatherRelease gatherRelease(double actualSpent, double missingMana) {
      double released = Double.isFinite(actualSpent) ? Math.max(0.0, actualSpent) * 0.9 : 0.0;
      double missing = Double.isFinite(missingMana) ? Math.max(0.0, missingMana) : 0.0;
      double mana = Math.min(missing, released / 10.0);
      return new SpiritFieldLedger.GatherRelease(mana, Math.max(0.0, released - mana * 10.0));
   }

   public static double extractableAeu(double usableField, double coupling) {
      return Double.isFinite(usableField) && !(usableField <= 0.0) && Double.isFinite(coupling) && !(coupling <= 0.0)
         ? Math.min(100.0, usableField) * 10.0 * Math.min(1.0, coupling)
         : 0.0;
   }

   public static double fieldCostOfAeu(double aeu) {
      return Double.isFinite(aeu) && !(aeu <= 0.0) ? aeu / 10.0 : 0.0;
   }

   public static double meditationMana(double processedField, double absorption) {
      double aeu = absorbedAeu(processedField, absorption);
      return aeu * 0.9 / 10.0;
   }

   public static double absorbedAeu(double processedField, double absorption) {
      return extractableAeu(processedField, absorption);
   }

   public static double meditationFieldCost(double processedField, double absorption) {
      return fieldCostOfAeu(absorbedAeu(processedField, absorption));
   }

   public static boolean isNegligible(double value) {
      return !Double.isFinite(value) || value <= 1.0E-6;
   }

   public record GatherRelease(double manaRestored, double returnedAeu) {
   }
}
