package com.xxsx.earth.xuanxue;

import com.xxsx.earth.core.component.SolutionComposition;
import com.xxsx.earth.core.fluid.FluidCellMixture;
import java.util.LinkedHashMap;
import java.util.Map;

final class SpiritSpringMixture {
   private SpiritSpringMixture() {
   }

   static FluidCellMixture toMixture(SolutionComposition composition, double fraction) {
      Map<String, Integer> ppm = new LinkedHashMap<>();
      composition.solutePermille().forEach((solute, permille) -> ppm.put(solute, (int)Math.round(permille.intValue() * 1000.0 * fraction)));
      return new FluidCellMixture(ppm, composition.temperatureK());
   }

   static SolutionComposition toComposition(FluidCellMixture mass, double fraction, int volume) {
      Map<String, Integer> concentrations = new LinkedHashMap<>();
      mass.solutePpm().forEach((solute, ppm) -> concentrations.put(solute, Math.min(1000, (int)Math.round(ppm.intValue() / (1000.0 * fraction)))));
      return new SolutionComposition("minecraft:water", concentrations, volume, mass.temperatureK());
   }
}
