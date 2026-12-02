package com.xxsx.earth.xuanxue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.Holder.Reference;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.TagLoader.LoadResult;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.event.TagsUpdatedEvent.ServerDataLoad;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.BaseFlowingFluid.Properties;

public abstract class SpiritSpringFluid extends BaseFlowingFluid {
   protected SpiritSpringFluid(Properties properties) {
      super(properties);
   }

   public static FluidType.Properties fluidTypeProperties() {
      return FluidType.Properties.create()
         .descriptionId("block.earth_xuanxue.spirit_spring")
         .canConvertToSource(false)
         .isWaterLike(true)
         .canSwim(true)
         .motionScale(0.014)
         .fallDistanceModifier(0.0F)
         .canDrown(false)
         .canPushEntity(true)
         .canExtinguish(true)
         .supportsBoating(true)
         .canHydrate(true)
         .lightLevel(6)
         .density(950)
         .viscosity(900)
         .temperature(295)
         .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
         .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
         .sound(SoundActions.FLUID_VAPORIZE, SoundEvents.FIRE_EXTINGUISH);
   }

   public static Properties fluidProperties() {
      return new Properties(XuanhuanEarth.SPIRIT_SPRING_FLUID_TYPE, XuanhuanEarth.SPIRIT_SPRING_FLUID, XuanhuanEarth.SPIRIT_SPRING_FLOWING)
         .slopeFindDistance(3)
         .levelDecreasePerBlock(2)
         .tickRate(6)
         .explosionResistance(100.0F)
         .bucket(XuanhuanEarth.SPIRIT_SPRING_BUCKET)
         .block(XuanhuanEarth.SPIRIT_SPRING_BLOCK);
   }

   @Override
   protected boolean canConvertToSource(ServerLevel level) {
      return false;
   }

   @Override
   public boolean canConvertToSource(FluidState state, ServerLevel level, BlockPos pos) {
      return false;
   }

   public static void onFluidTagsLoaded(ServerDataLoad event) {
      Registry<Fluid> registry = event.getRegistries().lookupOrThrow(Registries.FLUID);
      Map<TagKey<Fluid>, List<Holder<Fluid>>> tags = new LinkedHashMap<>();
      registry.getTags().forEach(tag -> tags.put(tag.key(), new ArrayList<>(tag.contents())));
      List<Holder<Fluid>> water = tags.computeIfAbsent(FluidTags.WATER, ignored -> new ArrayList<>());

      for (Fluid fluid : new Fluid[]{XuanhuanEarth.SPIRIT_SPRING_FLUID.get(), XuanhuanEarth.SPIRIT_SPRING_FLOWING.get()}) {
         Reference<Fluid> holder = fluid.builtInRegistryHolder();
         if (!water.contains(holder)) {
            water.add(holder);
         }
      }

      registry.prepareTagReload(new LoadResult<>(Registries.FLUID, tags)).apply();
   }

   @Override
   protected int getDropOff(LevelReader level) {
      return 2;
   }

   public static final class Flowing extends SpiritSpringFluid {
      public Flowing(Properties properties) {
         super(properties);
      }

      @Override
      protected void createFluidStateDefinition(Builder<Fluid, FluidState> builder) {
         super.createFluidStateDefinition(builder);
         builder.add(LEVEL);
      }

      @Override
      public int getAmount(FluidState state) {
         return state.getValue(LEVEL);
      }

      @Override
      public boolean isSource(FluidState state) {
         return false;
      }
   }

   public static final class Source extends SpiritSpringFluid {
      public Source(Properties properties) {
         super(properties);
      }

      @Override
      public int getAmount(FluidState state) {
         return 8;
      }

      @Override
      public boolean isSource(FluidState state) {
         return true;
      }
   }
}
