package com.xxsx.earth.xuanxue.settlement;

import com.mojang.serialization.Codec;
import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.xuanxue.XuanhuanEarth;
import com.xxsx.earth.xuanxue.entity.ContractableSpiritBeastEntity;
import com.xxsx.earth.xuanxue.entity.CultivationSettlerEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;

public final class XuanhuanSettlementFeature extends Feature<NoneFeatureConfiguration> {
   private static final int FLAGS = 2;
   private static final ResourceKey<LootTable> LOOT_VILLAGE_SUPPLY = ResourceKey.create(Registries.LOOT_TABLE, XuanhuanEarth.id("chests/village_supply"));
   private static final ResourceKey<LootTable> LOOT_MARKET_STALL = ResourceKey.create(Registries.LOOT_TABLE, XuanhuanEarth.id("chests/market_stall"));
   private static final ResourceKey<LootTable> LOOT_WORKSHOP_CACHE = ResourceKey.create(Registries.LOOT_TABLE, XuanhuanEarth.id("chests/workshop_cache"));
   private static final ResourceKey<LootTable> LOOT_SHRINE_OFFERING = ResourceKey.create(Registries.LOOT_TABLE, XuanhuanEarth.id("chests/shrine_offering"));
   private static final ResourceKey<LootTable> LOOT_KEEPER_CAMP = ResourceKey.create(Registries.LOOT_TABLE, XuanhuanEarth.id("chests/keeper_camp"));
   private final XuanhuanSettlementFeature.Type type;

   public XuanhuanSettlementFeature(Codec<NoneFeatureConfiguration> codec, XuanhuanSettlementFeature.Type type) {
      super(codec);
      this.type = type;
   }

   @Override
   public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
      return placeAsStructure(context.level(), context.origin(), this.type);
   }

   public static boolean placeAsStructure(WorldGenLevel level, BlockPos approxCenter, XuanhuanSettlementFeature.Type type) {
      int radius = type.radius();
      BlockPos center = resolveSolidDrySurface(level, approxCenter, radius);
      if (center == null) {
         return false;
      } else {
         long mixed = level.getSeed()
            ^ center.getX() * -7046029254386353131L
            ^ center.getY() * -4417276706812531889L
            ^ center.getZ() * 1609587929392839161L
            ^ type.ordinal();
         RandomSource random = RandomSource.create(mixed);
         SettlementStyle.Theme theme = type.themeFor(level, center);
         SettlementStyle.Palette palette = SettlementStyle.paletteFor(theme, random);
         SettlementStyle.Layout layout = SettlementStyle.layoutFor(random);
         clearSite(level, center, radius);
         buildSupportPlinth(level, center, type == XuanhuanSettlementFeature.Type.ASTRAL_PEAK_ALTAR ? 8 : radius, palette);
         if (type == XuanhuanSettlementFeature.Type.ASTRAL_PEAK_ALTAR) {
            buildAstralPeakAltar(level, center, radius, palette, random);
            return true;
         } else {
            switch (type) {
               case WANDERING_MARKET:
                  buildMarket(level, center, radius, palette, layout, random);
                  break;
               case SPIRIT_SPRING_VILLAGE:
                  buildVillage(level, center, radius, palette, layout, random);
                  break;
               case SECT_OUTPOST:
                  buildOutpost(level, center, radius, palette, layout, random);
                  break;
               case MOUNTAIN_SPIRIT_SHRINE:
                  buildShrine(level, center, radius, palette, layout, random);
                  break;
               case SPIRIT_BEAST_KEEPER_CAMP:
                  buildKeeperCamp(level, center, radius, palette, layout, random);
                  break;
               case ASTRAL_PEAK_ALTAR:
                  throw new IllegalStateException("altar handled above");
            }

            BlockPos markerPos = placeSettlementSignpostAndCompat(level, center, radius);
            spawnSettlementResidents(level, markerPos, type, spawnOffsets(layout), random);
            return true;
         }
      }
   }

   private static BlockPos resolveSolidDrySurface(WorldGenLevel level, BlockPos approxCenter, int radius) {
      for (int distance = 0; distance <= 4; distance++) {
         for (int dx = -distance; dx <= distance; dx++) {
            int dzAbs = distance - Math.abs(dx);

            for (int dz : dzAbs == 0 ? new int[]{0} : new int[]{-dzAbs, dzAbs}) {
               int x = approxCenter.getX() + dx;
               int z = approxCenter.getZ() + dz;
               int top = Math.min(surfaceHeight(level, x, z), level.getMaxY());
               int minY = level.getMinY() + 1;

               for (int y = top; y >= minY; y--) {
                  BlockState state = level.getBlockState(new BlockPos(x, y, z));
                  if (isForbiddenSurface(state)) {
                     break;
                  }

                  if (!state.isAir() && !isFoliageOrReplaceable(state)) {
                     if (state.getFluidState().isEmpty()) {
                        return new BlockPos(x, y + 1, z);
                     }
                     break;
                  }
               }
            }
         }
      }

      return null;
   }

   static int surfaceHeight(WorldGenLevel level, int x, int z) {
      ChunkAccess chunk = level.getChunk(x >> 4, z >> 4);
      Types heightmap = chunk.hasPrimedHeightmap(Types.WORLD_SURFACE_WG) ? Types.WORLD_SURFACE_WG : Types.WORLD_SURFACE;
      return level.getHeight(heightmap, x, z);
   }

   private static boolean isForbiddenSurface(BlockState state) {
      return state.is(Blocks.WATER) || state.is(Blocks.LAVA) || state.is(Blocks.ICE) || state.is(Blocks.FROSTED_ICE) || !state.getFluidState().isEmpty();
   }

   private static BlockPos resolveGround(WorldGenLevel level, BlockPos start) {
      BlockPos cursor = start;

      for (int minY = level.getMinY() + 4; cursor.getY() > minY; cursor = cursor.below()) {
         BlockState below = level.getBlockState(cursor.below());
         if (!below.getFluidState().isEmpty()
            || below.is(Blocks.WATER)
            || below.is(Blocks.LAVA)
            || below.is(Blocks.ICE)
            || below.is(Blocks.FROSTED_ICE)
            || below.is(Blocks.KELP)
            || below.is(Blocks.KELP_PLANT)
            || below.is(Blocks.SEAGRASS)
            || below.is(Blocks.TALL_SEAGRASS)) {
            return null;
         }

         if (!isFoliageOrReplaceable(below)) {
            break;
         }
      }

      BlockState ground = level.getBlockState(cursor.below());
      return !ground.isAir() && ground.getFluidState().isEmpty() && !isFoliageOrReplaceable(ground) ? cursor : null;
   }

   private static boolean isFoliageOrReplaceable(BlockState state) {
      return state.isAir()
         || state.canBeReplaced()
         || state.is(BlockTags.LEAVES)
         || state.is(BlockTags.LOGS)
         || state.is(BlockTags.FLOWERS)
         || state.is(BlockTags.SAPLINGS)
         || state.is(Blocks.SNOW)
         || state.is(Blocks.VINE)
         || state.is(Blocks.BAMBOO);
   }

   private static boolean isSuitableSite(WorldGenLevel level, BlockPos center, int radius) {
      Holder<Biome> centerBiome = level.getBiome(center);
      if (!centerBiome.is(BiomeTags.IS_OCEAN) && !centerBiome.is(BiomeTags.IS_RIVER)) {
         int minSampleY = center.getY();
         int maxSampleY = center.getY();
         int[][] offsets = new int[][]{
            {0, 0}, {-radius, -radius}, {radius, -radius}, {-radius, radius}, {radius, radius}, {-radius, 0}, {radius, 0}, {0, -radius}, {0, radius}
         };

         for (int[] off : offsets) {
            BlockPos probeStart = new BlockPos(center.getX() + off[0], center.getY() + 6, center.getZ() + off[1]);
            Holder<Biome> biome = level.getBiome(probeStart);
            if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER)) {
               return false;
            }

            BlockPos ground = resolveGround(level, probeStart);
            if (ground == null) {
               return false;
            }

            for (int dy = -1; dy <= 2; dy++) {
               BlockState check = level.getBlockState(ground.offset(0, dy, 0));
               if (!check.getFluidState().isEmpty() || check.is(Blocks.WATER) || check.is(Blocks.LAVA)) {
                  return false;
               }
            }

            minSampleY = Math.min(minSampleY, ground.getY());
            maxSampleY = Math.max(maxSampleY, ground.getY());
         }

         return maxSampleY - minSampleY <= 3;
      } else {
         return false;
      }
   }

   private static void buildSupportPlinth(WorldGenLevel level, BlockPos center, int radius, SettlementStyle.Palette palette) {
      BlockState stone = palette.id().equals("deepslate") ? Blocks.COBBLED_DEEPSLATE.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState();
      BlockState cap = palette.id().equals("deepslate") ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState();

      for (int x = -radius; x <= radius; x++) {
         for (int z = -radius; z <= radius; z++) {
            if (Math.max(Math.abs(x), Math.abs(z)) <= radius) {
               level.setBlock(center.offset(x, -1, z), cap, 2);

               for (int depth = 2; depth <= 7; depth++) {
                  BlockPos support = center.offset(x, -depth, z);
                  BlockState existing = level.getBlockState(support);
                  if (!existing.isAir() && !isFoliageOrReplaceable(existing) && existing.getFluidState().isEmpty()) {
                     break;
                  }

                  level.setBlock(support, stone, 2);
               }
            }
         }
      }
   }

   private static void buildAstralPeakAltar(WorldGenLevel level, BlockPos center, int radius, SettlementStyle.Palette palette, RandomSource random) {
      BlockState stoneBrick = Blocks.STONE_BRICKS.defaultBlockState();
      BlockState polishedDeepslate = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
      BlockState deepslateBrick = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
      BlockState gold = Blocks.GOLD_BLOCK.defaultBlockState();
      BlockState quartz = Blocks.SMOOTH_QUARTZ.defaultBlockState();
      BlockState prismarine = Blocks.PRISMARINE_BRICKS.defaultBlockState();
      int outer = 8;

      for (int y = 0; y < 2; y++) {
         int r = outer - y;

         for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
               if (Math.abs(x) + Math.abs(z) <= r + 3) {
                  level.setBlock(center.offset(x, y - 1, z), y == 0 ? deepslateBrick : stoneBrick, 2);
               }
            }
         }
      }

      for (int x = -6; x <= 6; x++) {
         for (int zx = -6; zx <= 6; zx++) {
            if (Math.abs(x) + Math.abs(zx) <= 9) {
               BlockState floor = Math.abs(x) == Math.abs(zx) && Math.abs(x) > 1 ? polishedDeepslate : stoneBrick;
               level.setBlock(center.offset(x, 1, zx), floor, 2);
            }
         }
      }

      for (int i = -5; i <= 5; i++) {
         level.setBlock(center.offset(0, 1, i), quartz, 2);
         level.setBlock(center.offset(i, 1, 0), prismarine, 2);
      }

      for (int[] point : new int[][]{{0, -6}, {6, 0}, {0, 6}, {-6, 0}}) {
         level.setBlock(center.offset(point[0], 1, point[1]), gold, 2);
         level.setBlock(center.offset(point[0] / 2, 1, point[1] / 2), polishedDeepslate, 2);
      }

      BlockState rune = arrayRuneStoneState();

      for (int[] point : new int[][]{{-4, -4}, {4, -4}, {-4, 4}, {4, 4}}) {
         level.setBlock(center.offset(point[0], 1, point[1]), rune, 2);
      }

      for (int x : new int[]{-6, 6}) {
         for (int zxx : new int[]{-6, 6}) {
            for (int y = 2; y <= 6; y++) {
               level.setBlock(center.offset(x, y, zxx), y == 4 ? gold : polishedDeepslate, 2);
            }

            level.setBlock(center.offset(x, 7, zxx), XuanhuanEarth.ARRAY_PILLAR.get().defaultBlockState(), 2);
            level.setBlock(center.offset(x, 8, zxx), XuanhuanEarth.SPIRIT_VEIN_NODE.get().defaultBlockState(), 2);
            level.setBlock(center.offset(x, 6, zxx), Blocks.SOUL_LANTERN.defaultBlockState(), 2);
         }
      }

      for (int x = -2; x <= 2; x++) {
         for (int zxx = -2; zxx <= 2; zxx++) {
            level.setBlock(center.offset(x, 2, zxx), deepslateBrick, 2);
         }
      }

      level.setBlock(center.above(2), XuanhuanEarth.ASTRAL_ALTAR_CORE.get().defaultBlockState(), 2);
      BlockPos offering = center.north(7).east(2).above(1);
      assignLootContainer(level, offering, Blocks.BARREL.defaultBlockState(), LOOT_SHRINE_OFFERING, random);

      for (int i = 0; i < 3; i++) {
         level.setBlock(center.north(8 - i).above(1), stoneBrick, 2);
      }
   }

   private static BlockState arrayRuneStoneState() {
      return BuiltInRegistries.BLOCK.getOptional(XuanhuanEarth.id("array_rune_stone")).orElse(XuanhuanEarth.SPIRIT_VEIN_NODE.get()).defaultBlockState();
   }

   private static void clearSite(WorldGenLevel level, BlockPos center, int radius) {
      for (int x = -radius; x <= radius; x++) {
         for (int z = -radius; z <= radius; z++) {
            for (int y = 0; y <= 7; y++) {
               level.setBlock(center.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
            }

            for (int y = 8; y <= 32 && center.getY() + y <= level.getMaxY(); y++) {
               BlockPos pos = center.offset(x, y, z);
               if (isFoliageOrReplaceable(level.getBlockState(pos))) {
                  level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
               }
            }
         }
      }
   }

   private static void buildMarket(
      WorldGenLevel level, BlockPos center, int radius, SettlementStyle.Palette palette, SettlementStyle.Layout layout, RandomSource random
   ) {
      pave(level, center, radius, palette);
      switch (layout) {
         case CROSS:
            stall(level, center.offset(-4, 0, -3), palette, random);
            stall(level, center.offset(4, 0, -3), palette, random);
            stall(level, center.offset(-4, 0, 3), palette, random);
            campfire(level, center.offset(0, 0, 0));
            break;
         case STREET:
            for (int i = -2; i <= 2; i++) {
               stall(level, center.offset(i * 4, 0, -3), palette, random);
               stall(level, center.offset(i * 4, 0, 3), palette, random);
            }

            SettlementStyle.path(level, center.offset(-8, 1, 0), center.offset(8, 1, 0), palette.path());
            break;
         case HALL:
            SettlementStyle.hut(level, center.offset(0, 0, -3), palette, 4, 4, true);
            stall(level, center.offset(-5, 0, 3), palette, random);
            stall(level, center.offset(5, 0, 3), palette, random);
            break;
         case RING:
            for (int i = 0; i < 5; i++) {
               double angle = (Math.PI * 2) * i / 5.0;
               stall(level, center.offset((int)Math.round(Math.cos(angle) * 5.0), 0, (int)Math.round(Math.sin(angle) * 5.0)), palette, random);
            }

            campfire(level, center);
      }

      tradePost(level, center.offset(0, 0, -1), palette, random);
      SettlementStyle.lanternRing(level, center, radius - 1, palette);
      scatterProps(level, center, radius - 1, random);
   }

   private static void buildVillage(
      WorldGenLevel level, BlockPos center, int radius, SettlementStyle.Palette palette, SettlementStyle.Layout layout, RandomSource random
   ) {
      pave(level, center, radius, palette);
      spring(level, center, palette);
      switch (layout) {
         case CROSS:
            SettlementStyle.hut(level, center.offset(-4, 0, -3), palette, 2, 3, true);
            assignLootContainer(level, center.offset(-4, 0, -4), Blocks.BARREL.defaultBlockState(), LOOT_VILLAGE_SUPPLY, random);
            SettlementStyle.hut(level, center.offset(4, 0, -3), palette, 2, 3, true);
            assignLootContainer(level, center.offset(4, 0, -4), Blocks.BARREL.defaultBlockState(), LOOT_VILLAGE_SUPPLY, random);
            SettlementStyle.hut(level, center.offset(-4, 0, 3), palette, 2, 3, true);
            SettlementStyle.hut(level, center.offset(4, 0, 3), palette, 2, 3, true);
            break;
         case STREET:
            for (int i = -1; i <= 1; i++) {
               SettlementStyle.hut(level, center.offset(i * 5, 0, -4), palette, 2, 3, true);
               SettlementStyle.hut(level, center.offset(i * 5, 0, 4), palette, 2, 3, true);
            }

            assignLootContainer(level, center.offset(0, 0, -5), Blocks.BARREL.defaultBlockState(), LOOT_VILLAGE_SUPPLY, random);
            break;
         case HALL:
            SettlementStyle.hut(level, center.offset(0, 0, -6), palette, 2, 4, true);
            assignLootContainer(level, center.offset(0, 0, -6), Blocks.BARREL.defaultBlockState(), LOOT_VILLAGE_SUPPLY, random);
            SettlementStyle.hut(level, center.offset(-5, 0, 3), palette, 2, 3, true);
            SettlementStyle.hut(level, center.offset(5, 0, 3), palette, 2, 3, true);
            break;
         case RING:
            for (int i = 0; i < 5; i++) {
               double angle = (Math.PI * 2) * i / 5.0;
               SettlementStyle.hut(level, center.offset((int)Math.round(Math.cos(angle) * 5.0), 0, (int)Math.round(Math.sin(angle) * 5.0)), palette, 2, 3, true);
            }

            assignLootContainer(level, center.offset(5, 0, 0), Blocks.BARREL.defaultBlockState(), LOOT_VILLAGE_SUPPLY, random);
      }

      terrace(level, center.offset(-radius, 0, -radius + 1), palette);
      terrace(level, center.offset(radius - 2, 0, radius - 3), palette);
      workshop(level, center.offset(radius - 3, 0, -radius + 2), palette, random);
      SettlementStyle.lanternRing(level, center, radius - 1, palette);
      scatterProps(level, center, radius - 1, random);
   }

   private static void buildOutpost(
      WorldGenLevel level, BlockPos center, int radius, SettlementStyle.Palette palette, SettlementStyle.Layout layout, RandomSource random
   ) {
      pave(level, center, radius, palette);
      wallRing(level, center, radius, palette);
      gate(level, center.offset(0, 0, radius), palette);
      switch (layout) {
         case CROSS:
            SettlementStyle.hut(level, center.offset(-4, 0, -3), palette, 2, 4, true);
            SettlementStyle.hut(level, center.offset(4, 0, -3), palette, 2, 4, true);
            trainingYard(level, center.offset(0, 0, 1), palette);
            break;
         case STREET:
            SettlementStyle.hut(level, center.offset(-4, 0, -3), palette, 2, 4, true);
            SettlementStyle.hut(level, center.offset(4, 0, -3), palette, 2, 4, true);
            SettlementStyle.hut(level, center.offset(0, 0, -5), palette, 2, 4, true);
            break;
         case HALL:
            SettlementStyle.hut(level, center.offset(0, 0, -4), palette, 4, 5, true);
            trainingYard(level, center.offset(-4, 0, 2), palette);
            trainingYard(level, center.offset(4, 0, 2), palette);
            break;
         case RING:
            for (int i = 0; i < 4; i++) {
               double angle = (Math.PI * 2) * i / 4.0 + (Math.PI / 4);
               SettlementStyle.hut(level, center.offset((int)Math.round(Math.cos(angle) * 4.0), 0, (int)Math.round(Math.sin(angle) * 4.0)), palette, 2, 4, true);
            }
      }

      workshop(level, center.offset(-radius + 3, 0, radius - 3), palette, random);
      SettlementStyle.lanternRing(level, center, radius - 1, palette);
      scatterProps(level, center, radius - 1, random);
   }

   private static void buildShrine(
      WorldGenLevel level, BlockPos center, int radius, SettlementStyle.Palette palette, SettlementStyle.Layout layout, RandomSource random
   ) {
      pave(level, center, radius, palette);

      for (int step = 0; step < 3; step++) {
         int r = 3 - step;

         for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
               level.setBlock(center.offset(x, step, z), palette.wall(), 2);
            }
         }
      }

      formalArray(level, center.offset(0, 2, 0));

      for (int x : new int[]{-2, 2}) {
         for (int z : new int[]{-2, 2}) {
            level.setBlock(center.offset(x, 1, z), Blocks.CAMPFIRE.defaultBlockState(), 2);
            level.setBlock(center.offset(x, 2, z), palette.light(), 2);
         }
      }

      SettlementStyle.hut(level, center.offset(0, 0, -radius + 3), palette, 2, 3, true);
      assignLootContainer(level, center.offset(0, 0, -radius + 3), Blocks.BARREL.defaultBlockState(), LOOT_SHRINE_OFFERING, random);
      SettlementStyle.plantBed(level, center.offset(-radius + 2, 0, radius - 2), 2, palette);
      SettlementStyle.lanternRing(level, center, radius - 1, palette);
      scatterProps(level, center, radius - 1, random);
   }

   private static void buildKeeperCamp(
      WorldGenLevel level, BlockPos center, int radius, SettlementStyle.Palette palette, SettlementStyle.Layout layout, RandomSource random
   ) {
      pave(level, center, radius, palette);
      int pen = radius - 3;

      for (int x = -pen; x <= pen; x++) {
         for (int z = -pen; z <= pen; z++) {
            boolean edge = Math.abs(x) == pen || Math.abs(z) == pen;
            if (edge) {
               level.setBlock(center.offset(x, 0, z), palette.post(), 2);
            } else if ((x + z) % 3 == 0) {
               level.setBlock(center.offset(x, -1, z), XuanhuanEarth.SPIRIT_SOIL.get().defaultBlockState(), 2);
               if ((x + z) % 2 == 0) {
                  level.setBlock(center.offset(x, 0, z), XuanhuanEarth.SPIRIT_HERB_PLANT.get().defaultBlockState(), 2);
               }
            }
         }
      }

      SettlementStyle.hut(level, center.offset(-radius + 3, 0, -radius + 3), palette, 2, 3, true);
      SettlementStyle.hut(level, center.offset(radius - 3, 0, -radius + 3), palette, 2, 3, true);
      level.setBlock(center.offset(-radius + 3, 0, -radius + 3), XuanhuanEarth.ALCHEMY_FURNACE.get().defaultBlockState(), 2);
      assignLootContainer(level, center.offset(radius - 3, 0, -radius + 3), Blocks.BARREL.defaultBlockState(), LOOT_KEEPER_CAMP, random);
      SettlementStyle.lanternRing(level, center, radius - 1, palette);
      scatterProps(level, center, radius - 1, random);
   }

   private static int[][] spawnOffsets(SettlementStyle.Layout layout) {
      return switch (layout) {
         case CROSS -> new int[][]{{-4, 1, -3}, {4, 1, -3}, {-4, 1, 3}, {4, 1, 3}};
         case STREET -> new int[][]{{-4, 1, -3}, {0, 1, -3}, {4, 1, -3}};
         case HALL -> new int[][]{{0, 1, -3}, {-5, 1, 3}, {5, 1, 3}};
         case RING -> new int[][]{{-4, 1, 0}, {4, 1, 0}, {0, 1, -4}};
      };
   }

   private static void pave(WorldGenLevel level, BlockPos center, int radius, SettlementStyle.Palette palette) {
      int minFoundationY = Math.max(level.getMinY() + 1, center.getY() - 3);

      for (int x = -radius; x <= radius; x++) {
         for (int z = -radius; z <= radius; z++) {
            boolean edge = Math.abs(x) == radius || Math.abs(z) == radius;
            BlockState topState = edge ? palette.wall() : palette.path();
            level.setBlock(center.offset(x, -1, z), topState, 2);
            BlockState naturalFoundation = edge ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.DIRT.defaultBlockState();

            for (int y = -2; center.getY() + y >= minFoundationY; y--) {
               BlockPos supportPos = center.offset(x, y, z);
               BlockState existing = level.getBlockState(supportPos);
               if (!isFoliageOrReplaceable(existing) && existing.getFluidState().isEmpty()) {
                  break;
               }

               level.setBlock(supportPos, naturalFoundation, 2);
            }
         }
      }
   }

   private static void wallRing(WorldGenLevel level, BlockPos center, int radius, SettlementStyle.Palette palette) {
      for (int i = -radius; i <= radius; i++) {
         for (int y = 0; y < 3; y++) {
            BlockState state = y == 2 ? palette.roof() : palette.wall();
            level.setBlock(center.offset(i, y, -radius), state, 2);
            level.setBlock(center.offset(i, y, radius), state, 2);
            level.setBlock(center.offset(-radius, y, i), state, 2);
            level.setBlock(center.offset(radius, y, i), state, 2);
         }
      }
   }

   private static void gate(WorldGenLevel level, BlockPos pos, SettlementStyle.Palette palette) {
      for (int x = -1; x <= 1; x++) {
         for (int y = 0; y < 3; y++) {
            level.setBlock(pos.offset(x, y, 0), Blocks.AIR.defaultBlockState(), 2);
         }
      }

      for (int x : new int[]{-2, 2}) {
         for (int y = 0; y < 4; y++) {
            level.setBlock(pos.offset(x, y, 0), palette.post(), 2);
         }

         level.setBlock(pos.offset(x, 4, 0), palette.light(), 2);
      }

      level.setBlock(pos.offset(0, 3, 0), palette.roof(), 2);
   }

   private static void stall(WorldGenLevel level, BlockPos pos, SettlementStyle.Palette palette, RandomSource random) {
      for (int x : new int[]{-1, 1}) {
         for (int z : new int[]{-1, 1}) {
            for (int y = 0; y < 3; y++) {
               level.setBlock(pos.offset(x, y, z), palette.post(), 2);
            }
         }
      }

      for (int x = -1; x <= 1; x++) {
         for (int z = -1; z <= 1; z++) {
            level.setBlock(pos.offset(x, 3, z), palette.roof(), 2);
         }
      }

      level.setBlock(pos.offset(0, 2, 0), palette.light(), 2);
      assignLootContainer(level, pos.offset(0, 0, 1), Blocks.BARREL.defaultBlockState(), LOOT_MARKET_STALL, random);
      if (random.nextBoolean()) {
         assignLootContainer(level, pos.offset(-1, 0, 0), Blocks.CHEST.defaultBlockState(), LOOT_MARKET_STALL, random);
      }
   }

   private static void campfire(WorldGenLevel level, BlockPos pos) {
      level.setBlock(pos, Blocks.CAMPFIRE.defaultBlockState(), 2);

      for (int x = -1; x <= 1; x++) {
         for (int z = -1; z <= 1; z++) {
            if (Math.abs(x) + Math.abs(z) == 2) {
               level.setBlock(pos.offset(x, 0, z), Blocks.SPRUCE_SLAB.defaultBlockState(), 2);
            }
         }
      }
   }

   private static void spring(WorldGenLevel level, BlockPos center, SettlementStyle.Palette palette) {
      for (int x = -2; x <= 2; x++) {
         for (int z = -2; z <= 2; z++) {
            level.setBlock(center.offset(x, -2, z), palette.floor(), 2);
            if (Math.abs(x) != 2 && Math.abs(z) != 2) {
               level.setBlock(center.offset(x, -1, z), XuanhuanEarth.SPIRIT_SPRING_BLOCK.get().defaultBlockState(), 2);
               level.setBlock(center.offset(x, 0, z), Blocks.AIR.defaultBlockState(), 2);
            } else {
               level.setBlock(center.offset(x, -1, z), palette.wall(), 2);
               level.setBlock(center.offset(x, 0, z), Blocks.SMOOTH_STONE_SLAB.defaultBlockState(), 2);
            }
         }
      }

      level.setBlock(center.offset(0, -2, 0), XuanhuanEarth.SPIRIT_SPRING_STONE.get().defaultBlockState(), 2);
      level.setBlock(center.offset(0, -1, 0), XuanhuanEarth.SPIRIT_SPRING_STONE.get().defaultBlockState(), 2);

      for (int x : new int[]{-2, 2}) {
         for (int zx : new int[]{-2, 2}) {
            level.setBlock(center.offset(x, 0, zx), palette.post(), 2);
            level.setBlock(center.offset(x, 1, zx), palette.light(), 2);
         }
      }
   }

   private static void terrace(WorldGenLevel level, BlockPos pos, SettlementStyle.Palette palette) {
      for (int x = 0; x < 4; x++) {
         for (int z = 0; z < 3; z++) {
            level.setBlock(pos.offset(x, -1, z), palette.floor(), 2);
            boolean border = x == 0 || x == 3 || z == 0 || z == 2;
            if (border) {
               level.setBlock(pos.offset(x, 0, z), palette.wall(), 2);
               level.setBlock(pos.offset(x, 1, z), Blocks.SMOOTH_STONE_SLAB.defaultBlockState(), 2);
            } else if (x == 1 && z == 1) {
               level.setBlock(pos.offset(x, -1, z), XuanhuanEarth.SPIRIT_SPRING_STONE.get().defaultBlockState(), 2);
               level.setBlock(pos.offset(x, 0, z), XuanhuanEarth.SPIRIT_SPRING_BLOCK.get().defaultBlockState(), 2);
               level.setBlock(pos.offset(x, 1, z), Blocks.AIR.defaultBlockState(), 2);
            } else {
               level.setBlock(pos.offset(x, 0, z), XuanhuanEarth.SPIRIT_SOIL.get().defaultBlockState(), 2);
               level.setBlock(pos.offset(x, 1, z), XuanhuanEarth.SPIRIT_HERB_PLANT.get().defaultBlockState(), 2);
            }
         }
      }
   }

   private static void workshop(WorldGenLevel level, BlockPos pos, SettlementStyle.Palette palette, RandomSource random) {
      SettlementStyle.hut(level, pos, palette, 3, 3, true);
      switch (random.nextInt(3)) {
         case 0:
            level.setBlock(pos.offset(0, 0, 0), XuanhuanEarth.ALCHEMY_FURNACE.get().defaultBlockState(), 2);
            break;
         case 1:
            level.setBlock(pos.offset(0, 0, 0), XuanhuanEarth.TALISMAN_TABLE.get().defaultBlockState(), 2);
            break;
         default:
            formalArray(level, pos.offset(0, 0, 0));
      }

      level.setBlock(pos.offset(-2, 0, 0), Blocks.CRAFTING_TABLE.defaultBlockState(), 2);
      assignLootContainer(level, pos.offset(2, 0, 0), Blocks.BARREL.defaultBlockState(), LOOT_WORKSHOP_CACHE, random);
   }

   private static void formalArray(WorldGenLevel level, BlockPos core) {
      level.setBlock(core, XuanhuanEarth.SPIRIT_ARRAY_CORE.get().defaultBlockState(), 2);
      BlockState soil = XuanhuanEarth.SPIRIT_SOIL.get().defaultBlockState();
      level.setBlock(core.north(), soil, 2);
      level.setBlock(core.south(), soil, 2);
      level.setBlock(core.east(), soil, 2);
      level.setBlock(core.west(), soil, 2);
      BlockState vein = XuanhuanEarth.SPIRIT_VEIN_NODE.get().defaultBlockState();
      level.setBlock(core.north().east(), vein, 2);
      level.setBlock(core.north().west(), vein, 2);
      level.setBlock(core.south().east(), vein, 2);
      level.setBlock(core.south().west(), vein, 2);
   }

   private static void trainingYard(WorldGenLevel level, BlockPos pos, SettlementStyle.Palette palette) {
      for (int x = -2; x <= 2; x++) {
         for (int z = -2; z <= 2; z++) {
            level.setBlock(pos.offset(x, -1, z), palette.path(), 2);
         }
      }

      level.setBlock(pos.offset(-2, 0, -2), Blocks.TARGET.defaultBlockState(), 2);
      level.setBlock(pos.offset(2, 0, -2), Blocks.TARGET.defaultBlockState(), 2);
      level.setBlock(pos.offset(0, 0, 2), XuanhuanEarth.MEDITATION_CUSHION.get().defaultBlockState(), 2);
   }

   private static void tradePost(WorldGenLevel level, BlockPos pos, SettlementStyle.Palette palette, RandomSource random) {
      SettlementStyle.hut(level, pos, palette, 2, 3, true);
      assignLootContainer(level, pos.offset(0, 0, 0), Blocks.BARREL.defaultBlockState(), LOOT_MARKET_STALL, random);
      placeBoard(level, pos.offset(0, 1, -1));
   }

   private static void scatterProps(WorldGenLevel level, BlockPos center, int radius, RandomSource random) {
      int props = 3 + random.nextInt(4);

      for (int i = 0; i < props; i++) {
         int x = random.nextInt(radius * 2 + 1) - radius;
         int z = random.nextInt(radius * 2 + 1) - radius;
         if (Math.abs(x) >= 2 || Math.abs(z) >= 2) {
            BlockPos pos = center.offset(x, 0, z);
            switch (random.nextInt(5)) {
               case 0:
                  SettlementStyle.placeIfAir(level, pos, Blocks.FLOWER_POT);
                  break;
               case 1:
                  SettlementStyle.placeIfAir(level, pos, Blocks.HAY_BLOCK);
                  break;
               case 2:
                  SettlementStyle.placeIfAir(level, pos, Blocks.COMPOSTER);
                  break;
               case 3:
                  SettlementStyle.placeIfAir(level, pos, Blocks.LECTERN);
                  break;
               default:
                  if (level.isEmptyBlock(pos)) {
                     assignLootContainer(level, pos, Blocks.BARREL.defaultBlockState(), LOOT_MARKET_STALL, random);
                  }
            }
         }
      }
   }

   private static void assignLootContainer(WorldGenLevel level, BlockPos pos, BlockState containerState, ResourceKey<LootTable> lootTable, RandomSource random) {
      if (level.ensureCanWrite(pos)) {
         level.setBlock(pos, containerState, 2);
         RandomizableContainer.setBlockEntityLootTable(level, random, pos, lootTable);
      }
   }

   private static void placeBoard(WorldGenLevel level, BlockPos pos) {
      Block board = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("earth_core", "settlement_board"));
      if (board != null && board != Blocks.AIR) {
         level.setBlock(pos, board.defaultBlockState(), 2);
      }
   }

   private static BlockPos findOpenSignpostSpot(WorldGenLevel level, BlockPos center, int radius) {
      int rim = Math.max(2, radius - 2);
      int[][] candidates = new int[][]{
         {0, rim}, {2, rim}, {-2, rim}, {rim, 0}, {-rim, 0}, {0, -rim}, {rim - 1, rim - 1}, {-rim + 1, rim - 1}, {2, 2}, {-2, 2}, {2, -2}, {-2, -2}
      };

      for (int[] off : candidates) {
         BlockPos pos = center.offset(off[0], 0, off[1]);
         BlockState below = level.getBlockState(pos.below());
         if (level.isEmptyBlock(pos) && level.isEmptyBlock(pos.above()) && !below.isAir() && below.getFluidState().isEmpty()) {
            return pos;
         }
      }

      return center.offset(0, 0, rim);
   }

   private static BlockPos findOpenWaystoneSpot(WorldGenLevel level, BlockPos signPos) {
      int[][] offsets = new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}};

      for (int[] off : offsets) {
         BlockPos pos = signPos.offset(off[0], 0, off[1]);
         if (level.ensureCanWrite(pos) && level.ensureCanWrite(pos.above())) {
            BlockState below = level.getBlockState(pos.below());
            if (!below.isAir() && below.getFluidState().isEmpty() && level.isEmptyBlock(pos) && level.isEmptyBlock(pos.above())) {
               return pos;
            }
         }
      }

      return null;
   }

   private static BlockPos placeSettlementSignpostAndCompat(WorldGenLevel level, BlockPos center, int radius) {
      BlockPos anchorPos = findOpenSignpostSpot(level, center, radius);
      if (EarthCoreApi.compat().isWaystonesLoaded()) {
         try {
            Block waystone = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("waystones", "waystone"));
            BlockPos wsPos = findOpenWaystoneSpot(level, anchorPos);
            if (waystone != null && waystone != Blocks.AIR && wsPos != null && level.ensureCanWrite(wsPos) && level.ensureCanWrite(wsPos.above())) {
               BlockState base = waystone.defaultBlockState();
               if (base.hasProperty(BlockStateProperties.WATERLOGGED)) {
                  base = base.setValue(BlockStateProperties.WATERLOGGED, false);
               }

               if (base.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
                  level.setBlock(wsPos, base.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER), 2);
                  level.setBlock(wsPos.above(), base.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), 2);
               } else {
                  level.setBlock(wsPos, base, 2);
               }

               anchorPos = wsPos;
            }
         } catch (RuntimeException var7) {
         }
      }

      return EarthCoreApi.compat().findNearestSettlementMarker(level, anchorPos, 8).orElse(anchorPos);
   }

   private static void spawnSettlementResidents(
      WorldGenLevel level, BlockPos markerPos, XuanhuanSettlementFeature.Type type, int[][] spawnOffsets, RandomSource random
   ) {
      List<CultivationSettlerEntity.Role> roster = new ArrayList<>(rosterFor(type));

      for (int i = roster.size() - 1; i > 0; i--) {
         int j = random.nextInt(i + 1);
         CultivationSettlerEntity.Role tmp = roster.get(i);
         roster.set(i, roster.get(j));
         roster.set(j, tmp);
      }

      for (int i = 0; i < Math.min(roster.size(), spawnOffsets.length); i++) {
         int[] off = spawnOffsets[i];
         BlockPos preferred = markerPos.offset(off[0], off[1], off[2]);
         BlockPos spawnPos = findOpenSpawn(level, preferred);
         CultivationSettlerEntity resident = XuanhuanEarth.CULTIVATION_SETTLER.get().create(level.getLevel(), EntitySpawnReason.STRUCTURE);
         if (resident != null) {
            resident.setRole(roster.get(i));
            resident.getPersistentData().putString("EarthOnMinecraftResidentRole", "earth_xuanxue:" + roster.get(i).name().toLowerCase(Locale.ROOT));
            resident.getPersistentData().putString("EarthOnMinecraftSettlementProfile", "earth_core:cultivation_settlement");
            resident.getPersistentData().putInt("EarthOnMinecraftSettlementAnchorX", markerPos.getX());
            resident.getPersistentData().putInt("EarthOnMinecraftSettlementAnchorY", markerPos.getY());
            resident.getPersistentData().putInt("EarthOnMinecraftSettlementAnchorZ", markerPos.getZ());
            resident.snapTo(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5, random.nextFloat() * 360.0F, 0.0F);
            resident.setPersistenceRequired();
            level.addFreshEntity(resident);
         }
      }

      if (type != XuanhuanSettlementFeature.Type.WANDERING_MARKET) {
         EntityType<? extends ContractableSpiritBeastEntity> beastType = switch (random.nextInt(5)) {
            case 0 -> (EntityType)XuanhuanEarth.SPIRIT_FOX.get();
            case 1 -> (EntityType)XuanhuanEarth.WIND_WOLF.get();
            case 2 -> (EntityType)XuanhuanEarth.STONEHORN_GOAT.get();
            case 3 -> (EntityType)XuanhuanEarth.CRYSTAL_TURTLE.get();
            default -> (EntityType)XuanhuanEarth.EMBER_CRANE.get();
         };
         BlockPos beastPos = findOpenSpawn(level, markerPos.offset(3, 1, 2));
         ContractableSpiritBeastEntity beast = beastType.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
         if (beast != null) {
            beast.snapTo(beastPos.getX() + 0.5, beastPos.getY(), beastPos.getZ() + 0.5, random.nextFloat() * 360.0F, 0.0F);
            beast.setPersistenceRequired();
            level.addFreshEntity(beast);
         }
      }
   }

   private static List<CultivationSettlerEntity.Role> rosterFor(XuanhuanSettlementFeature.Type type) {
      return switch (type) {
         case WANDERING_MARKET -> List.of(
            CultivationSettlerEntity.Role.WANDERING_MERCHANT, CultivationSettlerEntity.Role.WANDERING_MERCHANT, CultivationSettlerEntity.Role.SECT_STEWARD
         );
         case SPIRIT_SPRING_VILLAGE -> List.of(
            CultivationSettlerEntity.Role.SPIRIT_SPRING_KEEPER,
            CultivationSettlerEntity.Role.SPIRIT_SPRING_KEEPER,
            CultivationSettlerEntity.Role.WANDERING_MERCHANT
         );
         case SECT_OUTPOST -> List.of(
            CultivationSettlerEntity.Role.SECT_STEWARD, CultivationSettlerEntity.Role.SECT_STEWARD, CultivationSettlerEntity.Role.SPIRIT_SPRING_KEEPER
         );
         case MOUNTAIN_SPIRIT_SHRINE -> List.of(
            CultivationSettlerEntity.Role.SPIRIT_SPRING_KEEPER, CultivationSettlerEntity.Role.SECT_STEWARD, CultivationSettlerEntity.Role.WANDERING_MERCHANT
         );
         case SPIRIT_BEAST_KEEPER_CAMP -> List.of(
            CultivationSettlerEntity.Role.SPIRIT_SPRING_KEEPER,
            CultivationSettlerEntity.Role.WANDERING_MERCHANT,
            CultivationSettlerEntity.Role.WANDERING_MERCHANT
         );
         case ASTRAL_PEAK_ALTAR -> List.of();
      };
   }

   private static BlockPos findOpenSpawn(WorldGenLevel level, BlockPos preferred) {
      int[] ys = new int[]{0, 1, -1, 2};

      for (int dy : ys) {
         for (int r = 0; r <= 3; r++) {
            for (int x = -r; x <= r; x++) {
               for (int z = -r; z <= r; z++) {
                  BlockPos c = preferred.offset(x, dy, z);
                  if (!level.isEmptyBlock(c.below()) && level.isEmptyBlock(c) && level.isEmptyBlock(c.above())) {
                     return c;
                  }
               }
            }
         }
      }

      return preferred;
   }

   public static enum Type {
      WANDERING_MARKET("wandering_cultivator_market", 8),
      SPIRIT_SPRING_VILLAGE("spirit_spring_village", 9),
      SECT_OUTPOST("sect_frontier_outpost", 10),
      MOUNTAIN_SPIRIT_SHRINE("mountain_spirit_shrine", 8),
      SPIRIT_BEAST_KEEPER_CAMP("spirit_beast_keeper_camp", 8),
      ASTRAL_PEAK_ALTAR("astral_peak_altar", 10);

      private final String id;
      private final int radius;

      private Type(String id, int radius) {
         this.id = id;
         this.radius = radius;
      }

      public String id() {
         return this.id;
      }

      public int radius() {
         return this.radius;
      }

      public String displayTitle() {
         return switch (this) {
            case WANDERING_MARKET -> "「散修坊市」";
            case SPIRIT_SPRING_VILLAGE -> "「灵泉村」";
            case SECT_OUTPOST -> "「宗门前哨」";
            case MOUNTAIN_SPIRIT_SHRINE -> "「山灵古祠」";
            case SPIRIT_BEAST_KEEPER_CAMP -> "「御兽营地」";
            case ASTRAL_PEAK_ALTAR -> "「镇岳星坛」";
         };
      }

      public SettlementStyle.Theme themeFor(WorldGenLevel level, BlockPos pos) {
         Biome biome = level.getBiome(pos).value();
         boolean cold = biome.coldEnoughToSnow(pos, level.getSeaLevel());
         boolean dry = biome.getBaseTemperature() > 0.9F;
         if (cold) {
            return SettlementStyle.Theme.HIGHLAND;
         } else if (dry) {
            return SettlementStyle.Theme.DESERT;
         } else {
            return switch (this) {
               case WANDERING_MARKET -> SettlementStyle.Theme.TEMPERATE;
               case SPIRIT_SPRING_VILLAGE, SPIRIT_BEAST_KEEPER_CAMP -> SettlementStyle.Theme.FOREST;
               case SECT_OUTPOST, MOUNTAIN_SPIRIT_SHRINE -> SettlementStyle.Theme.HIGHLAND;
               case ASTRAL_PEAK_ALTAR -> SettlementStyle.Theme.HIGHLAND;
            };
         }
      }

      public String serializedName() {
         return this.id;
      }

      public static XuanhuanSettlementFeature.Type byNameOrDefault(String name, XuanhuanSettlementFeature.Type fallback) {
         for (XuanhuanSettlementFeature.Type type : values()) {
            if (type.id.equals(name)) {
               return type;
            }
         }

         return fallback;
      }

      public static XuanhuanSettlementFeature.Type byId(String id) {
         return byNameOrDefault(id, WANDERING_MARKET);
      }
   }
}
