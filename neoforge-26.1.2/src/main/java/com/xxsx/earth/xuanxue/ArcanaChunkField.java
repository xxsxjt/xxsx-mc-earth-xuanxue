package com.xxsx.earth.xuanxue;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.component.SolutionComposition;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Map.Entry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public final class ArcanaChunkField extends SavedData {
   private static final long REFRESH_INTERVAL_TICKS = 600L;
   public static final double MAX_ENRICHMENT = 25.0;
   private static final double MAX_DEPLETION = 45.0;
   private static final double DEPLETION_RECOVERY_PER_TICK = 0.003;
   private static final int SCAN_RADIUS_XZ = 8;
   private static final int SCAN_RADIUS_Y = 5;
   private static final int MAX_SOURCE_CACHE_ENTRIES = 256;
   private static final Codec<ArcanaChunkField> CODEC = RecordCodecBuilder.create(
      instance -> instance.group(
            Codec.unboundedMap(Codec.STRING, ArcanaChunkField.DepletionState.CODEC).optionalFieldOf("chunks", Map.of()).forGetter(data -> data.depletedChunks),
            Codec.unboundedMap(Codec.STRING, BlockPos.CODEC).optionalFieldOf("acupoints", Map.of()).forGetter(data -> data.acupoints)
         )
         .apply(instance, ArcanaChunkField::new)
   );
   private static final SavedDataType<ArcanaChunkField> TYPE = new SavedDataType<>(XuanhuanEarth.id("arcana_chunk_field"), ArcanaChunkField::new, CODEC);
   private final Map<String, ArcanaChunkField.DepletionState> depletedChunks = new HashMap<>();
   private final Map<String, BlockPos> acupoints = new HashMap<>();
   private final Map<String, ArcanaChunkField.CachedSources> sourceCache = new LinkedHashMap<String, ArcanaChunkField.CachedSources>(64, 0.75F, true) {
      {
         Objects.requireNonNull(ArcanaChunkField.this);
      }

      @Override
      protected boolean removeEldestEntry(Entry<String, ArcanaChunkField.CachedSources> eldest) {
         return this.size() > 256;
      }
   };
   private final Map<String, ArcanaChunkField.CachedVeins> veinCache = new LinkedHashMap<String, ArcanaChunkField.CachedVeins>(64, 0.75F, true) {
      {
         Objects.requireNonNull(ArcanaChunkField.this);
      }

      @Override
      protected boolean removeEldestEntry(Entry<String, ArcanaChunkField.CachedVeins> eldest) {
         return this.size() > 256;
      }
   };

   private ArcanaChunkField() {
   }

   private ArcanaChunkField(Map<String, ArcanaChunkField.DepletionState> states, Map<String, BlockPos> savedAcupoints) {
      states.forEach((key, state) -> {
         double depletion = clamp(state.depletion(), -25.0, 45.0);
         if (Math.abs(depletion) > 1.0E-6) {
            this.depletedChunks.put(key, new ArcanaChunkField.DepletionState(depletion, state.lastUpdate()));
         }
      });
      if (savedAcupoints != null) {
         this.acupoints.putAll(savedAcupoints);
      }
   }

   public static ArcanaChunkField.Reading read(Level level, BlockPos pos) {
      return level instanceof ServerLevel serverLevel ? data(serverLevel).readAt(serverLevel, pos) : buildReading(level, pos, scanSources(level, pos), 0.0);
   }

   public static void consumeField(Level level, BlockPos pos, double aeu) {
      if (Double.isFinite(aeu) && !(aeu <= 0.0) && level instanceof ServerLevel serverLevel) {
         data(serverLevel).consumeAt(serverLevel, pos, SpiritFieldLedger.fieldCostOfAeu(aeu));
      }
   }

   public static void consumeFieldLevels(Level level, BlockPos pos, double levels) {
      if (Double.isFinite(levels) && !(levels <= 0.0) && level instanceof ServerLevel serverLevel) {
         data(serverLevel).consumeAt(serverLevel, pos, levels);
      }
   }

   public static double applyEnrichmentDelta(double currentDepletion, double aeu) {
      return clamp(currentDepletion - SpiritFieldLedger.fieldCostOfAeu(aeu) * 0.35, -25.0, 45.0);
   }

   public static double replenishField(Level level, BlockPos pos, double aeu) {
      return replenishFieldLevels(level, pos, SpiritFieldLedger.fieldCostOfAeu(aeu));
   }

   public static double replenishFieldLevels(Level level, BlockPos pos, double fieldLevels) {
      return Double.isFinite(fieldLevels) && !(fieldLevels <= 0.0) && level instanceof ServerLevel serverLevel
         ? data(serverLevel).replenishAt(serverLevel, pos, fieldLevels)
         : 0.0;
   }

   public static void invalidateCache(Level level, BlockPos pos) {
      if (level instanceof ServerLevel serverLevel) {
         ArcanaChunkField field = data(serverLevel);
         String key = chunkKey(level, pos);
         field.veinCache.remove(key);

         for (int dx = -16; dx <= 16; dx += 16) {
            for (int dz = -16; dz <= 16; dz += 16) {
               field.sourceCache.remove(chunkKey(level, pos.offset(dx, 0, dz)));
            }
         }
      }
   }

   public static double restoreDepletion(Level level, BlockPos pos, double amount) {
      if (level instanceof ServerLevel serverLevel && Double.isFinite(amount) && !(amount <= 0.0)) {
         ArcanaChunkField field = data(serverLevel);
         String key = chunkKey(level, pos);
         long now = level.getGameTime();
         double current = field.currentDepletion(key, now);
         double restored = Math.min(Math.max(0.0, current), amount);
         if (restored > 0.0) {
            double updated = Math.max(0.0, current - restored);
            if (updated == 0.0) {
               field.depletedChunks.remove(key);
            } else {
               field.depletedChunks.put(key, new ArcanaChunkField.DepletionState(updated, now));
            }

            field.setDirty();
         }

         invalidateCache(level, pos);
         return restored;
      } else {
         return 0.0;
      }
   }

   public static Optional<BlockPos> getAcupoint(Level level, BlockPos pos) {
      return level instanceof ServerLevel serverLevel ? Optional.ofNullable(data(serverLevel).acupoints.get(chunkKey(serverLevel, pos))) : Optional.empty();
   }

   public static boolean isAcupoint(Level level, BlockPos pos) {
      return getAcupoint(level, pos).map(pos::equals).orElse(false);
   }

   public static BlockPos locateAndMarkAcupoint(ServerLevel level, BlockPos origin) {
      ChunkPos chunkPos = ChunkPos.containing(origin);
      LevelChunk chunk = level.getChunk(chunkPos.x(), chunkPos.z());
      double weightedX = 0.0;
      double weightedZ = 0.0;
      double totalWeight = 0.0;
      LevelChunkSection[] sections = chunk.getSections();
      int minSectionY = level.getMinSectionY();

      for (int s = 0; s < sections.length; s++) {
         LevelChunkSection section = sections[s];
         if (section != null && !section.hasOnlyAir()) {
            int baseY = minSectionY + s << 4;

            for (int ly = 0; ly < 16; ly++) {
               for (int lz = 0; lz < 16; lz++) {
                  for (int lx = 0; lx < 16; lx++) {
                     Block block = section.getBlockState(lx, ly, lz).getBlock();
                     int weight = 0;
                     if (block == XuanhuanEarth.SPIRIT_VEIN_NODE.get()) {
                        weight = 18;
                     } else if (block == XuanhuanEarth.SPIRIT_SPRING_STONE.get()) {
                        weight = 13;
                     } else if (block == XuanhuanEarth.SPIRIT_SOIL.get()) {
                        weight = 5;
                     }

                     if (weight > 0) {
                        weightedX += (chunkPos.getMinBlockX() + lx) * weight;
                        weightedZ += (chunkPos.getMinBlockZ() + lz) * weight;
                        totalWeight += weight;
                     }
                  }
               }
            }
         }
      }

      int targetX;
      int targetZ;
      if (totalWeight > 0.0) {
         targetX = clamp((int)Math.round(weightedX / totalWeight), chunkPos.getMinBlockX(), chunkPos.getMaxBlockX());
         targetZ = clamp((int)Math.round(weightedZ / totalWeight), chunkPos.getMinBlockZ(), chunkPos.getMaxBlockZ());
      } else {
         targetX = chunkPos.getMiddleBlockX();
         targetZ = chunkPos.getMiddleBlockZ();
      }

      int surfaceAbove = level.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, targetX, targetZ);
      int clampedY = clamp(surfaceAbove, level.getMinY() + 1, level.getMaxY() - 1);
      BlockPos acupoint = new BlockPos(targetX, clampedY, targetZ);
      ArcanaChunkField fieldData = data(level);
      String key = chunkKey(level, acupoint);
      fieldData.acupoints.put(key, acupoint);
      fieldData.sourceCache.remove(key);
      fieldData.setDirty();
      return acupoint;
   }

   public static Optional<BlockPos> findNearestSpiritVein(Level level, BlockPos origin, int radius) {
      if (!(level instanceof ServerLevel serverLevel)) {
         return Optional.empty();
      } else {
         ArcanaChunkField fieldData = data(serverLevel);
         long now = serverLevel.getGameTime();
         int chunkRadius = radius + 15 >> 4;
         ChunkPos center = ChunkPos.containing(origin);
         double maxDistSq = (double)radius * radius;
         BlockPos best = null;
         double bestDistSq = Double.MAX_VALUE;

         for (int dx = -chunkRadius; dx <= chunkRadius; dx++) {
            for (int dz = -chunkRadius; dz <= chunkRadius; dz++) {
               int cx = center.x() + dx;
               int cz = center.z() + dz;
               if (serverLevel.hasChunk(cx, cz)) {
                  ChunkPos cp = new ChunkPos(cx, cz);
                  String key = serverLevel.dimension().identifier() + "|" + cp.pack();
                  ArcanaChunkField.CachedVeins cached = fieldData.veinCache.get(key);
                  if (cached == null || now < cached.lastRefresh() || now - cached.lastRefresh() >= 600L) {
                     cached = new ArcanaChunkField.CachedVeins(scanChunkVeins(serverLevel, serverLevel.getChunk(cx, cz), cp), now);
                     fieldData.veinCache.put(key, cached);
                  }

                  for (BlockPos veinPos : cached.positions()) {
                     double distSq = veinPos.distSqr(origin);
                     if (distSq <= maxDistSq && distSq < bestDistSq) {
                        bestDistSq = distSq;
                        best = veinPos;
                     }
                  }
               }
            }
         }

         return Optional.ofNullable(best);
      }
   }

   private static List<BlockPos> scanChunkVeins(ServerLevel level, LevelChunk chunk, ChunkPos cp) {
      List<BlockPos> found = new ArrayList<>();
      LevelChunkSection[] sections = chunk.getSections();
      int minSectionY = level.getMinSectionY();
      Block target = XuanhuanEarth.SPIRIT_VEIN_NODE.get();

      for (int s = 0; s < sections.length; s++) {
         LevelChunkSection section = sections[s];
         if (section != null && !section.hasOnlyAir()) {
            int baseY = minSectionY + s << 4;

            for (int ly = 0; ly < 16; ly++) {
               for (int lz = 0; lz < 16; lz++) {
                  for (int lx = 0; lx < 16; lx++) {
                     if (section.getBlockState(lx, ly, lz).getBlock() == target) {
                        found.add(new BlockPos(cp.getMinBlockX() + lx, baseY + ly, cp.getMinBlockZ() + lz));
                     }
                  }
               }
            }
         }
      }

      found.sort(Comparator.comparingInt(Vec3i::getY));
      return List.copyOf(found);
   }

   private static ArcanaChunkField data(ServerLevel level) {
      return level.getServer().getDataStorage().computeIfAbsent(TYPE);
   }

   private ArcanaChunkField.Reading readAt(ServerLevel level, BlockPos pos) {
      String key = chunkKey(level, pos);
      double depletion = this.currentDepletion(key, level.getGameTime());
      ArcanaChunkField.SourceScan sources = this.cachedSources(level, pos, key);
      return buildReading(level, pos, sources, depletion);
   }

   private void consumeAt(ServerLevel level, BlockPos pos, double fieldLevels) {
      String key = chunkKey(level, pos);
      long now = level.getGameTime();
      double current = this.currentDepletion(key, now);
      double added = Math.max(0.5, fieldLevels * 0.35);
      double updated = clamp(current + added, -25.0, 45.0);
      this.depletedChunks.put(key, new ArcanaChunkField.DepletionState(updated, now));
      this.setDirty();
   }

   private double replenishAt(ServerLevel level, BlockPos pos, double fieldLevels) {
      String key = chunkKey(level, pos);
      long now = level.getGameTime();
      double current = this.currentDepletion(key, now);
      double updated = clamp(current - fieldLevels * 0.35, -25.0, 45.0);
      this.depletedChunks.put(key, new ArcanaChunkField.DepletionState(updated, now));
      this.setDirty();
      return Math.max(0.0, current - updated);
   }

   private double currentDepletion(String key, long now) {
      ArcanaChunkField.DepletionState state = this.depletedChunks.get(key);
      if (state == null) {
         return 0.0;
      } else if (now < state.lastUpdate()) {
         this.depletedChunks.put(key, new ArcanaChunkField.DepletionState(state.depletion(), now));
         this.setDirty();
         return state.depletion();
      } else {
         double recovery = (now - state.lastUpdate()) * 0.003;
         double recovered = Math.copySign(Math.max(0.0, Math.abs(state.depletion()) - recovery), state.depletion());
         if (Math.abs(recovered) <= 1.0E-6) {
            this.depletedChunks.remove(key);
            this.setDirty();
            return 0.0;
         } else {
            return recovered;
         }
      }
   }

   private ArcanaChunkField.SourceScan cachedSources(ServerLevel level, BlockPos pos, String key) {
      long now = level.getGameTime();
      ArcanaChunkField.CachedSources cached = this.sourceCache.get(key);
      if (cached != null && now >= cached.lastRefresh() && now - cached.lastRefresh() < 600L && Math.abs(pos.getY() - cached.anchorY()) <= 5) {
         return cached.sources();
      } else {
         ArcanaChunkField.SourceScan scan = scanSources(level, pos);
         this.sourceCache.put(key, new ArcanaChunkField.CachedSources(scan, now, pos.getY()));
         return scan;
      }
   }

   private static ArcanaChunkField.Reading buildReading(Level level, BlockPos pos, ArcanaChunkField.SourceScan scan, double rawDepletion) {
      int base = naturalBase(level, pos, ChunkPos.containing(pos));
      int value = clamp((int)Math.round(base + scan.vein() + scan.spring() + scan.flora() + scan.structure() - rawDepletion), 0, 100);
      String sourceKey = rawDepletion >= 28.0 && value < 35 ? "spirituality.earth_xuanxue.source.depleted" : scan.mainSourceKey();
      return new ArcanaChunkField.Reading(value, Math.max(0.0, rawDepletion), sourceKey);
   }

   private static String chunkKey(Level level, BlockPos pos) {
      return level.dimension().identifier() + "|" + ChunkPos.containing(pos).pack();
   }

   private static int naturalBase(Level level, BlockPos pos, ChunkPos chunk) {
      String dimension = level.dimension().identifier().toString();
      int value;
      if ("minecraft:overworld".equals(dimension)) {
         value = 34;
      } else if ("minecraft:the_nether".equals(dimension)) {
         value = 18;
      } else if ("minecraft:the_end".equals(dimension)) {
         value = 12;
      } else {
         value = 22;
      }

      int y = pos.getY();
      if (y < 0) {
         value += 12;
      } else if (y > 120) {
         value += 8;
      } else if (y > 72) {
         value += 4;
      }

      long seed = level instanceof ServerLevel serverLevel ? serverLevel.getSeed() : 0L;
      long mixed = mix(seed ^ chunk.x() * -7046029254386353131L ^ chunk.z() * -4417276706812531889L ^ dimension.hashCode());
      value += Math.floorMod(mixed, 31) - 10;
      return clamp(value, 0, 100);
   }

   private static ArcanaChunkField.SourceScan scanSources(Level level, BlockPos pos) {
      int vein = 0;
      int spring = 0;
      int flora = 0;
      int structure = 0;
      int minX = pos.getX() - 8;
      int maxX = pos.getX() + 8;
      int minY = pos.getY() - 5;
      int maxY = pos.getY() + 5;
      int minZ = pos.getZ() - 8;
      int maxZ = pos.getZ() + 8;

      for (BlockPos sample : BlockPos.betweenClosed(minX, minY, minZ, maxX, maxY, maxZ)) {
         Block block = level.getBlockState(sample).getBlock();
         if (block == XuanhuanEarth.SPIRIT_VEIN_NODE.get()) {
            vein = Math.min(36, vein + 18);
         } else if (block == XuanhuanEarth.SPIRIT_STONE_ORE.get() || block == XuanhuanEarth.DEEPSLATE_SPIRIT_STONE_ORE.get()) {
            vein = Math.min(36, vein + 3);
         } else if (block == XuanhuanEarth.SPIRIT_SPRING_BLOCK.get()) {
            spring = Math.min(32, spring + 5);
         } else if (block == Blocks.WATER) {
            SolutionComposition comp = EarthCoreApi.fluids().sampleWorldFluid(level, sample);
            int permille = Math.max(comp.solutePermille().getOrDefault("spirit_qi", 0), comp.solutePermille().getOrDefault("earth_xuanxue:spirit_qi", 0));
            if (permille > 0) {
               spring = Math.min(32, spring + Math.max(2, permille / 200));
            }
         } else if (block == XuanhuanEarth.SPIRIT_HERB_PLANT.get()) {
            flora = Math.min(24, flora + 3);
         } else if (block == XuanhuanEarth.SPIRIT_SPRING_STONE.get()) {
            spring = Math.min(32, spring + 13);
         } else if (block == XuanhuanEarth.SPIRIT_SOIL.get()) {
            flora = Math.min(24, flora + 5);
         } else if (block == XuanhuanEarth.SPIRIT_ARRAY_CORE.get()) {
            boolean formal = XuanhuanStructures.isFormalSpiritArray(level, sample);
            boolean onAcupoint = isAcupoint(level, sample);
            int arrayBonus;
            if (level.getBlockEntity(sample) instanceof XuanhuanMachineBlockEntity machine) {
               arrayBonus = machine.arrayFieldBonus(formal, onAcupoint);
            } else {
               arrayBonus = formal ? (onAcupoint ? 32 : 28) : 12;
            }

            structure = Math.min(36, structure + arrayBonus);
         } else if (block == XuanhuanEarth.MEDITATION_CUSHION.get()) {
            structure = Math.min(30, structure + 8);
         } else if (block == XuanhuanEarth.ALCHEMY_FURNACE.get() || block == XuanhuanEarth.TALISMAN_TABLE.get()) {
            structure = Math.min(28, structure + 4);
         }
      }

      String sourceKey = "spirituality.earth_xuanxue.source.natural";
      int strongest = 0;
      if (vein > strongest) {
         strongest = vein;
         sourceKey = "spirituality.earth_xuanxue.source.vein";
      }

      if (spring > strongest) {
         strongest = spring;
         sourceKey = "spirituality.earth_xuanxue.source.spring";
      }

      if (structure > strongest) {
         strongest = structure;
         sourceKey = "spirituality.earth_xuanxue.source.array";
      }

      if (flora > strongest) {
         sourceKey = "spirituality.earth_xuanxue.source.flora";
      }

      return new ArcanaChunkField.SourceScan(vein, spring, flora, structure, sourceKey);
   }

   private static long mix(long value) {
      value ^= value >>> 33;
      value *= -49064778989728563L;
      value ^= value >>> 33;
      value *= -4265267296055464877L;
      return value ^ value >>> 33;
   }

   private static int clamp(int value, int min, int max) {
      return Math.max(min, Math.min(max, value));
   }

   private static double clamp(double value, double min, double max) {
      return Math.max(min, Math.min(max, value));
   }

   private record CachedSources(ArcanaChunkField.SourceScan sources, long lastRefresh, int anchorY) {
   }

   private record CachedVeins(List<BlockPos> positions, long lastRefresh) {
   }

   private record DepletionState(double depletion, long lastUpdate) {
      private static final Codec<ArcanaChunkField.DepletionState> CODEC = RecordCodecBuilder.create(
         instance -> instance.group(
               Codec.DOUBLE.fieldOf("depletion").forGetter(ArcanaChunkField.DepletionState::depletion),
               Codec.LONG.fieldOf("last_update").forGetter(ArcanaChunkField.DepletionState::lastUpdate)
            )
            .apply(instance, ArcanaChunkField.DepletionState::new)
      );
   }

   public record Reading(int value, double depletion, String mainSourceKey) {
      public Component mainSource() {
         return Component.translatable(this.mainSourceKey);
      }
   }

   private record SourceScan(int vein, int spring, int flora, int structure, String mainSourceKey) {
   }
}
