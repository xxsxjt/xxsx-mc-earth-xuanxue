package com.xxsx.earth.xuanxue;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.component.SolutionComposition;
import com.xxsx.earth.core.fluid.FluidCellMixture;
import com.xxsx.earth.core.fluid.WorldFluidMixtureData;
import com.xxsx.earth.core.matter.ItemSubstanceRegistry;
import com.xxsx.earth.core.matter.MatterMixture;
import com.xxsx.earth.core.matter.MiscibilityGroup;
import com.xxsx.earth.core.matter.SubstancePhase;
import com.xxsx.earth.core.matter.SubstanceSpec;
import com.xxsx.earth.core.matter.ItemSubstanceRegistry.ItemSubstanceProfile;
import com.xxsx.earth.xuanxue.particle.XuanhuanParticles;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem;
import org.jetbrains.annotations.Nullable;

public class SpiritSpringFluidBlock extends LiquidBlock {
   public static final String SOLUTE_SPIRIT_QI = "earth_xuanxue:spirit_qi";
   public static final int MAX_BOTTLE_CHARGES = 3;
   public static final int MAX_CONCENTRATION = 4;
   public static final int MIN_DIFFUSED_IMMERSION_PPM = 10000;
   public static final int MIN_BOTTLE_PICKUP_PPM = 20000;
   public static final IntegerProperty CHARGES = IntegerProperty.create("charges", 1, 3);
   public static final IntegerProperty CONCENTRATION = IntegerProperty.create("concentration", 1, 4);
   private static volatile boolean coreBridgeRegistered = false;

   public SpiritSpringFluidBlock(FlowingFluid fluid, Properties properties) {
      super(fluid, properties);
      this.registerDefaultState(this.stateDefinition.any().setValue(LEVEL, 0).setValue(CHARGES, 3).setValue(CONCENTRATION, 4));
   }

   public static void registerCoreFluidIntegration() {
      if (!coreBridgeRegistered) {
         coreBridgeRegistered = true;
         EarthCoreApi.substances()
            .register(
               new SubstanceSpec(
                  "earth_xuanxue:spirit_qi",
                  "solute.earth_xuanxue.spirit_qi",
                  SubstancePhase.SOLUTE,
                  MiscibilityGroup.AQUEOUS,
                  980.0,
                  270.0,
                  385.0,
                  0.0,
                  1.25,
                  0.95,
                  2.5,
                  1000,
                  0.3,
                  3991764
               )
            );
         ItemSubstanceRegistry items = EarthCoreApi.itemSubstances();
         items.register(
            new ItemSubstanceProfile(
               "earth_xuanxue:spirit_stone_raw",
               MatterMixture.single("earth_xuanxue:spirit_qi", SubstancePhase.SOLID, 80000L, 293),
               "earth_xuanxue:spirit_qi",
               80000,
               true,
               35,
               false
            )
         );
         items.register(
            new ItemSubstanceProfile(
               "earth_xuanxue:spirit_stone_core",
               MatterMixture.single("earth_xuanxue:spirit_qi", SubstancePhase.SOLID, 240000L, 293),
               "earth_xuanxue:spirit_qi",
               240000,
               true,
               90,
               false
            )
         );
         items.register(
            new ItemSubstanceProfile(
               "earth_xuanxue:spirit_herb",
               MatterMixture.single("earth_xuanxue:spirit_qi", SubstancePhase.SOLID, 35000L, 293),
               "earth_xuanxue:spirit_qi",
               35000,
               false,
               0,
               false
            )
         );
         MatterMixture spiritIronMix = new MatterMixture(SubstancePhase.SOLID, Map.of("earth_core:iron", 860000L, "earth_xuanxue:spirit_qi", 140000L), 293);
         items.register(new ItemSubstanceProfile("earth_xuanxue:spirit_iron_blank", spiritIronMix, null, 0, true, 120, true));
         items.register(new ItemSubstanceProfile("earth_xuanxue:spirit_iron_ingot", spiritIronMix, null, 0, true, 120, true));
         items.registerPrecipitate("earth_xuanxue:spirit_qi", "earth_xuanxue:spirit_stone_raw");
         EarthCoreApi.fluids().registerImmersionHook((serverLevel, player, pos, sparseCell, effective) -> {
            int qiPpm = sparseCell.ppmOf("earth_xuanxue:spirit_qi") + (int)Math.round(sparseCell.ppmOf("earth_core:resonant_flux") * 1.25);
            if (qiPpm >= 10000) {
               int permille = Math.max(10, Math.min(1000, (int)Math.round(qiPpm / 1000.0)));
               applyImmersionEffect(player, permille);
            }
         });
      }
   }

   public static int concentrationFromPermille(int permille) {
      return Math.max(1, Math.min(4, Math.round(Math.max(250, permille) / 250.0F)));
   }

   public static int requiredRealmForPermille(int permille) {
      int clamped = Math.max(0, Math.min(1000, permille));
      if (clamped < 250) {
         return 1;
      } else if (clamped < 550) {
         return 1;
      } else {
         return clamped < 800 ? 2 : 3;
      }
   }

   public static int requiredRealmForConcentration(int concentration) {
      return requiredRealmForPermille(Math.max(1, Math.min(4, concentration)) * 250);
   }

   @Override
   protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
      super.createBlockStateDefinition(builder);
      builder.add(CHARGES, CONCENTRATION);
   }

   @Override
   protected boolean isRandomlyTicking(BlockState state) {
      return state.getValue(LEVEL) == 0;
   }

   @Override
   protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
      super.onPlace(state, level, pos, oldState, movedByPiston);
      ArcanaChunkField.invalidateCache(level, pos);
      if (!level.isClientSide() && state.getValue(LEVEL) == 0) {
         level.scheduleTick(pos, this, 10);
      }
   }

   @Override
   protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, @Nullable Orientation orientation, boolean movedByPiston) {
      super.neighborChanged(state, level, pos, neighborBlock, orientation, movedByPiston);
      ArcanaChunkField.invalidateCache(level, pos);
      if (!level.isClientSide() && state.getValue(LEVEL) == 0) {
         level.scheduleTick(pos, this, 10);
      }
   }

   @Override
   protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
      super.tick(state, level, pos, random);
      this.tryDiffuseWithNeighbors(state, level, pos);
   }

   @Override
   protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
      super.randomTick(state, level, pos, random);
      this.tryDiffuseWithNeighbors(state, level, pos);
   }

   private void tryDiffuseWithNeighbors(BlockState state, ServerLevel level, BlockPos pos) {
      if (state.getValue(LEVEL) == 0) {
         for (Direction dir : Direction.values()) {
            BlockPos neighbor = pos.relative(dir);
            BlockState adjacent = level.getBlockState(neighbor);
            if (!(adjacent.getBlock() instanceof SpiritSpringFluidBlock) && adjacent.getFluidState().is(FluidTags.WATER)) {
               FluidCellMixture remaining = sourceMixture(level, pos, state);
               level.setBlock(pos, Blocks.WATER.defaultBlockState(), 3);
               WorldFluidMixtureData.get(level).replaceCell(pos, remaining);
               ArcanaChunkField.invalidateCache(level, pos);
               return;
            }
         }
      }
   }

   private static FluidCellMixture sourceMixture(ServerLevel level, BlockPos pos, BlockState state) {
      FluidCellMixture stored = WorldFluidMixtureData.get(level).getSparse(pos);
      return !stored.isEmpty()
         ? stored
         : SpiritSpringMixture.toMixture(
            SolutionComposition.singleSolute("minecraft:water", "earth_xuanxue:spirit_qi", state.getValue(CONCENTRATION) * 250, 1000, 295),
            state.getValue(CHARGES).intValue() / 3.0
         );
   }

   static SolutionComposition sourceComposition(ServerLevel level, BlockPos pos, BlockState state, int volume) {
      FluidCellMixture mass = sourceMixture(level, pos, state);
      double fraction = state.getValue(CHARGES).intValue() / 3.0;
      return SpiritSpringMixture.toComposition(mass, fraction, volume);
   }

   static int immersionPermille(ServerLevel level, BlockPos pos, BlockState state) {
      return immersionPermille(level, pos, state, new HashSet<>(), 0);
   }

   private static int immersionPermille(ServerLevel level, BlockPos pos, BlockState state, Set<BlockPos> visited, int depth) {
      if (depth <= 256 && visited.add(pos.immutable())) {
         if (state.getValue(LEVEL) == 0) {
            return sourceComposition(level, pos, state, 1000).concentrationOf("earth_xuanxue:spirit_qi");
         } else {
            FluidCellMixture own = WorldFluidMixtureData.get(level).getSparse(pos);
            if (!own.isEmpty()) {
               return own.permilleOf("earth_xuanxue:spirit_qi");
            } else {
               for (Direction direction : new Direction[]{Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST}) {
                  BlockPos upstream = pos.relative(direction);
                  if (level.isLoaded(upstream)) {
                     BlockState neighbor = level.getBlockState(upstream);
                     if (neighbor.getBlock() instanceof SpiritSpringFluidBlock
                        && (
                           direction == Direction.UP
                              || neighbor.getValue(LEVEL) == 0
                              || neighbor.getFluidState().getAmount() > state.getFluidState().getAmount()
                        )) {
                        int concentration = immersionPermille(level, upstream, neighbor, visited, depth + 1);
                        if (concentration > 0) {
                           return concentration;
                        }
                     }
                  }
               }

               return 0;
            }
         }
      } else {
         return 0;
      }
   }

   @Override
   protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier, boolean intersects) {
      super.entityInside(state, level, pos, entity, effectApplier, intersects);
      if (!level.isClientSide() && entity instanceof Player player) {
         if (player.tickCount % 15 == 0) {
            if (level instanceof ServerLevel serverLevel) {
               int concentration = immersionPermille(serverLevel, pos, state);
               if (concentration >= 10) {
                  applyImmersionEffect(player, concentration);
               }
            }
         }
      }
   }

   public static void applyImmersionEffect(Player player, int permille) {
      int clamped = Math.max(10, Math.min(1000, permille));
      String pctText = String.format("%.1f", clamped / 10.0);
      int ampNourish = Math.max(0, Math.min(3, (clamped - 1) / 250));
      if (!player.isCreative() && !player.isSpectator()) {
         int realm = ArcanaPower.getRealm(player);
         int cultLevel = ArcanaPower.getCultivationLevel(player);
         int effectiveStage = Math.max(realm, cultLevel >= 1 ? 1 : 0);
         int required = requiredRealmForPermille(clamped);
         if (effectiveStage <= 0) {
            if (clamped < 100) {
               return;
            }

            int amp = Math.max(0, Math.min(3, clamped / 280));
            player.addEffect(new MobEffectInstance(XuanhuanEarth.QI_OVERLOAD, 100, amp, false, true, true));
            if (player.tickCount % 60 == 0 && player instanceof ServerPlayer sp) {
               sp.sendSystemMessage(Component.translatable("msg.earth_xuanxue.spirit_spring_mortal_overload", pctText).withStyle(ChatFormatting.RED), true);
            }
         } else if (effectiveStage < required) {
            int amp = Math.max(0, required - effectiveStage);
            player.addEffect(new MobEffectInstance(XuanhuanEarth.QI_OVERLOAD, 100, amp, false, true, true));
            if (player.tickCount % 60 == 0 && player instanceof ServerPlayer sp) {
               sp.sendSystemMessage(
                  Component.translatable("msg.earth_xuanxue.spirit_spring_too_concentrated", pctText, required).withStyle(ChatFormatting.LIGHT_PURPLE), true
               );
            }
         } else {
            player.removeEffect(XuanhuanEarth.QI_OVERLOAD);
            player.addEffect(new MobEffectInstance(XuanhuanEarth.SPIRIT_SPRING_NOURISH, 90, ampNourish, true, false, true));
            if (player.tickCount % 75 == 0 && player instanceof ServerPlayer sp) {
               sp.sendSystemMessage(Component.translatable("msg.earth_xuanxue.spirit_spring_nourish", pctText).withStyle(ChatFormatting.AQUA), true);
            }
         }
      } else {
         player.addEffect(new MobEffectInstance(XuanhuanEarth.SPIRIT_SPRING_NOURISH, 80, ampNourish, true, false, true));
      }
   }

   @Override
   public ItemStack pickupBlock(@Nullable LivingEntity entity, LevelAccessor level, BlockPos pos, BlockState state) {
      if (state.getValue(LEVEL) == 0 && state.getValue(CHARGES) == 3) {
         SolutionComposition composition = level instanceof ServerLevel serverLevel
            ? sourceComposition(serverLevel, pos, state, 1000)
            : SolutionComposition.singleSolute("minecraft:water", "earth_xuanxue:spirit_qi", state.getValue(CONCENTRATION) * 250, 1000, 295);
         ItemStack picked = super.pickupBlock(entity, level, pos, state);
         if (!picked.isEmpty()) {
            EarthCoreApi.fluids().writeComposition(picked, composition);
            if (level instanceof ServerLevel serverLevelx) {
               WorldFluidMixtureData.get(serverLevelx).replaceCell(pos, FluidCellMixture.EMPTY);
               ArcanaChunkField.invalidateCache(serverLevelx, pos);
            }
         }

         return picked;
      } else {
         return ItemStack.EMPTY;
      }
   }

   @Override
   public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
      int conc = state.getValue(CONCENTRATION);
      int chance = Math.max(2, 7 - conc);
      if (state.getValue(LEVEL) == 0 && random.nextInt(chance) == 0) {
         double x = pos.getX() + 0.15 + random.nextDouble() * 0.7;
         double y = pos.getY() + 0.9;
         double z = pos.getZ() + 0.15 + random.nextDouble() * 0.7;
         level.addParticle(XuanhuanParticles.QI_MOTE.get(), x, y, z, 0.0, 0.025, 0.0);
      }
   }

   public static void onGlassBottleUse(RightClickItem event) {
      ItemStack stack = event.getItemStack();
      if (stack.is(Items.GLASS_BOTTLE)) {
         Player player = event.getEntity();
         Level level = event.getLevel();
         BlockHitResult hit = Item.getPlayerPOVHitResult(level, player, Fluid.SOURCE_ONLY);
         if (hit.getType() == Type.BLOCK) {
            BlockPos pos = hit.getBlockPos();
            BlockState state = level.getBlockState(pos);
            if (level.mayInteract(player, pos)) {
               InteractionHand hand = event.getHand();
               if (state.getBlock() instanceof SpiritSpringFluidBlock && state.getValue(LEVEL) == 0) {
                  if (!level.isClientSide()) {
                     int charges = state.getValue(CHARGES);
                     ServerLevel serverLevel = (ServerLevel)level;
                     SolutionComposition composition = sourceComposition(serverLevel, pos, state, 333);
                     FluidCellMixture remaining = sourceMixture(serverLevel, pos, state);
                     if (charges <= 1) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                     } else {
                        level.setBlock(pos, state.setValue(CHARGES, charges - 1), 3);
                     }

                     WorldFluidMixtureData data = WorldFluidMixtureData.get(serverLevel);
                     data.replaceCell(pos, remaining);
                     data.extractFraction(pos, 1.0 / charges);
                     ArcanaChunkField.invalidateCache(level, pos);
                     level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 1.12F);
                     ItemStack filled = new ItemStack(XuanhuanEarth.SPIRIT_SPRING_BOTTLE.get());
                     EarthCoreApi.fluids().writeComposition(filled, composition);
                     ItemStack result = ItemUtils.createFilledResult(stack, player, filled);
                     player.setItemInHand(hand, result);
                     serverLevel.sendParticles(XuanhuanParticles.QI_MOTE.get(), pos.getX() + 0.5, pos.getY() + 0.85, pos.getZ() + 0.5, 5, 0.2, 0.15, 0.2, 0.02);
                  }

                  event.setCanceled(true);
                  event.setCancellationResult(InteractionResult.SUCCESS);
               } else {
                  if (state.is(Blocks.WATER) && state.getFluidState().isSource() && level instanceof ServerLevel serverLevel) {
                     int qiPpm = EarthCoreApi.fluids().solutePpmAt(serverLevel, pos, "earth_xuanxue:spirit_qi");
                     if (qiPpm < 20000) {
                        return;
                     }

                     SolutionComposition extracted = EarthCoreApi.fluids().extractWorldSolutes(serverLevel, pos, 333);
                     ArcanaChunkField.invalidateCache(level, pos);
                     ItemStack filled = new ItemStack(XuanhuanEarth.SPIRIT_SPRING_BOTTLE.get());
                     EarthCoreApi.fluids().writeComposition(filled, extracted);
                     level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 1.12F);
                     ItemStack result = ItemUtils.createFilledResult(stack, player, filled);
                     player.setItemInHand(hand, result);
                     serverLevel.sendParticles(XuanhuanParticles.QI_MOTE.get(), pos.getX() + 0.5, pos.getY() + 0.85, pos.getZ() + 0.5, 5, 0.2, 0.15, 0.2, 0.02);
                     event.setCanceled(true);
                     event.setCancellationResult(InteractionResult.SUCCESS);
                  }
               }
            }
         }
      }
   }
}
