package com.xxsx.earth.xuanxue.settlement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.xxsx.earth.xuanxue.XuanhuanEarth;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationStub;
import net.minecraft.world.level.levelgen.structure.Structure.StructureSettings;

public final class XuanhuanStructure extends Structure {
   public static final MapCodec<XuanhuanStructure> CODEC = RecordCodecBuilder.mapCodec(
      instance -> instance.group(
            Structure.settingsCodec(instance),
            Codec.STRING
               .fieldOf("settlement_type")
               .xmap(
                  name -> XuanhuanSettlementFeature.Type.byNameOrDefault(name, XuanhuanSettlementFeature.Type.WANDERING_MARKET),
                  XuanhuanSettlementFeature.Type::serializedName
               )
               .forGetter(structure -> structure.settlementType)
         )
         .apply(instance, XuanhuanStructure::new)
   );
   private final XuanhuanSettlementFeature.Type settlementType;

   public XuanhuanStructure(StructureSettings settings, XuanhuanSettlementFeature.Type settlementType) {
      super(settings);
      this.settlementType = settlementType;
   }

   @Override
   protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
      ChunkPos chunk = ctx.chunkPos();
      int x = chunk.getMiddleBlockX();
      int z = chunk.getMiddleBlockZ();
      int y = ctx.chunkGenerator().getFirstFreeHeight(x, z, Types.WORLD_SURFACE_WG, ctx.heightAccessor(), ctx.randomState());
      if (y < 60) {
         return Optional.empty();
      } else {
         BlockPos pos = new BlockPos(x, y, z);
         return Optional.of(new GenerationStub(pos, builder -> builder.addPiece(new XuanhuanStructurePiece(this.settlementType, pos))));
      }
   }

   @Override
   public StructureType<?> type() {
      return XuanhuanEarth.XUANHUAN_STRUCTURE_TYPE.get();
   }
}
