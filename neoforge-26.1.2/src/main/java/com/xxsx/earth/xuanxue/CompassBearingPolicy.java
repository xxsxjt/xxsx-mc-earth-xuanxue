package com.xxsx.earth.xuanxue;

public final class CompassBearingPolicy {
   public static final int SEARCH_RADIUS_CHUNKS = 100;
   public static final int COOLDOWN_FOUND_TICKS = 100;
   public static final int COOLDOWN_NOT_FOUND_TICKS = 40;
   private static final String[] DIRECTIONS = new String[]{"n", "ne", "e", "se", "s", "sw", "w", "nw"};

   private CompassBearingPolicy() {
   }

   public static CompassBearingPolicy.BearingResult resolveBearing(int px, int pz, int tx, int tz) {
      double dx = (double)tx - px;
      double dz = (double)tz - pz;
      double distance = Math.hypot(dx, dz);
      int octant = Math.floorMod((int)Math.round(Math.atan2(dx, -dz) / (Math.PI / 4)), 8);
      if (distance == 0.0) {
         octant = 0;
      }

      return new CompassBearingPolicy.BearingResult(
         "direction.earth_xuanxue." + DIRECTIONS[octant],
         (int)Math.min(2147483647L, Math.round(distance)),
         distance == 0.0 ? 0.0 : dx / distance,
         distance == 0.0 ? 0.0 : dz / distance
      );
   }

   public record BearingResult(String directionKey, int distanceBlocks, double dxNorm, double dzNorm) {
   }
}
