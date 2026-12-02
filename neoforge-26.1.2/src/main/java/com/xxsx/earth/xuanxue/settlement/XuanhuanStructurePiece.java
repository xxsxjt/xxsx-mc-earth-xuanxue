package com.xxsx.earth.xuanxue.settlement;

import com.xxsx.earth.xuanxue.XuanhuanEarth;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

public final class XuanhuanStructurePiece extends StructurePiece {
   private static final int BOUNDING_BOX_FORMAT = 1;
   private final XuanhuanSettlementFeature.Type settlementType;

   public XuanhuanStructurePiece(CompoundTag tag) {
      super(XuanhuanEarth.XUANHUAN_STRUCTURE_PIECE.get(), 0, makeBoundingBox(tag));
      this.settlementType = XuanhuanSettlementFeature.Type.byNameOrDefault(
         tag.getString("settlement_type").orElse(XuanhuanSettlementFeature.Type.WANDERING_MARKET.serializedName()),
         XuanhuanSettlementFeature.Type.WANDERING_MARKET
      );
   }

   public XuanhuanStructurePiece(XuanhuanSettlementFeature.Type type, BlockPos center) {
      super(XuanhuanEarth.XUANHUAN_STRUCTURE_PIECE.get(), 0, makeBoundingBox(type, center));
      this.settlementType = type;
   }

   private static BoundingBox makeBoundingBox(XuanhuanSettlementFeature.Type type, BlockPos center) {
      int halfXZ = Math.max(16, type.radius() + 4);
      return new BoundingBox(
         center.getX() - halfXZ, center.getY() - 8, center.getZ() - halfXZ, center.getX() + halfXZ, center.getY() + 20, center.getZ() + halfXZ
      );
   }

   private static BoundingBox makeBoundingBox(CompoundTag tag) {
      int minX = tag.getInt("BBx").orElse(0);
      int minY = tag.getInt("BBy").orElse(64);
      int minZ = tag.getInt("BBz").orElse(0);
      int width = Math.max(1, tag.getInt("BBw").orElse(33));
      int height = Math.max(1, tag.getInt("BBh").orElse(29));
      int depth = Math.max(1, tag.getInt("BBd").orElse(33));
      return new BoundingBox(minX, minY, minZ, minX + width - 1, minY + height - 1, minZ + depth - 1);
   }

   @Override
   protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
      tag.putString("settlement_type", this.settlementType.serializedName());
      tag.putInt("BBx", this.boundingBox.minX());
      tag.putInt("BBy", this.boundingBox.minY());
      tag.putInt("BBz", this.boundingBox.minZ());
      tag.putInt("BBFormat", 1);
      tag.putInt("BBw", this.boundingBox.getXSpan());
      tag.putInt("BBh", this.boundingBox.getYSpan());
      tag.putInt("BBd", this.boundingBox.getZSpan());
   }

   @Override
   public void postProcess(
      WorldGenLevel level, StructureManager manager, ChunkGenerator generator, RandomSource random, BoundingBox box, ChunkPos chunkPos, BlockPos pos
   ) {
      int centerX = (this.boundingBox.minX() + this.boundingBox.maxX()) / 2;
      int centerZ = (this.boundingBox.minZ() + this.boundingBox.maxZ()) / 2;
      if (box.minX() <= centerX && centerX <= box.maxX() && box.minZ() <= centerZ && centerZ <= box.maxZ()) {
         int baseY = this.boundingBox.minY() + 8;
         XuanhuanSettlementFeature.placeAsStructure(level, new BlockPos(centerX, baseY, centerZ), this.settlementType);
      }
   }
}
