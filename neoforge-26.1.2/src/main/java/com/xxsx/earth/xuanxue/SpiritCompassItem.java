package com.xxsx.earth.xuanxue;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.api.v1.FluidMixtureApi;
import com.xxsx.earth.core.component.SolutionComposition;
import com.xxsx.earth.xuanxue.particle.XuanhuanParticles;
import java.util.Locale;
import java.util.StringJoiner;
import java.util.Map.Entry;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public class SpiritCompassItem extends Item {
   public static final TagKey<Structure> XUANXUE_LANDMARKS = TagKey.create(Registries.STRUCTURE, XuanhuanEarth.id("xuanxue_landmarks"));
   public static final TagKey<Structure> ASTRAL_ALTARS = TagKey.create(Registries.STRUCTURE, XuanhuanEarth.id("astral_altars"));

   public SpiritCompassItem(Properties properties) {
      super(properties);
   }

   @Override
   public InteractionResult use(Level level, Player player, InteractionHand hand) {
      if (player.isShiftKeyDown()) {
         return this.locateLandmarks(level, player, hand);
      } else {
         if (!level.isClientSide()) {
            BlockPos waterProbe = findFluidProbePos(level, player);
            if (waterProbe != null) {
               reportWaterReading(level, player, waterProbe);
            }

            ArcanaChunkField.Reading reading = Spirituality.reading(level, player.blockPosition());
            player.sendSystemMessage(
               Component.translatable("message.earth_xuanxue.compass.reading", Spirituality.gradeName(reading.value()), reading.value())
                  .withStyle(ChatFormatting.AQUA)
            );
            player.sendSystemMessage(
               Component.translatable("message.earth_xuanxue.compass.field", reading.mainSource(), ArcanaPower.format(reading.depletion()))
                  .withStyle(ChatFormatting.DARK_AQUA)
            );
            player.sendSystemMessage(
               Component.translatable(
                     "message.earth_xuanxue.arcana.status",
                     ArcanaPower.format(ArcanaPower.getCurrentMana(player)),
                     ArcanaPower.format(ArcanaPower.getMaxMana(player)),
                     ArcanaPower.format(ArcanaPower.getXuanhuanBonus(player)),
                     ArcanaPower.format(ArcanaPower.getMagicBonus(player))
                  )
                  .withStyle(ChatFormatting.LIGHT_PURPLE)
            );
            player.sendSystemMessage(Component.translatable("message.earth_xuanxue.compass.hint").withStyle(ChatFormatting.GRAY));
         }

         return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
      }
   }

   private InteractionResult locateLandmarks(Level level, Player player, InteractionHand hand) {
      if (level.isClientSide()) {
         return InteractionResult.SUCCESS;
      } else if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
         ItemStack stack = player.getItemInHand(hand);
         if (player.getCooldowns().isOnCooldown(stack)) {
            return InteractionResult.FAIL;
         } else {
            BlockPos origin = player.blockPosition();
            BlockPos landmark = serverLevel.findNearestMapStructure(XUANXUE_LANDMARKS, origin, 100, false);
            BlockPos altar = serverLevel.findNearestMapStructure(ASTRAL_ALTARS, origin, 100, false);
            if (landmark != null) {
               CompassBearingPolicy.BearingResult bearing = bearing(origin, landmark);
               serverPlayer.sendOverlayMessage(
                  Component.translatableWithFallback(
                        "message.earth_xuanxue.compass.landmark_found", "Nearest settlement: %s · %s blocks", direction(bearing), bearing.distanceBlocks()
                     )
                     .withStyle(ChatFormatting.GOLD)
               );
            } else {
               serverPlayer.sendOverlayMessage(
                  Component.translatableWithFallback("message.earth_xuanxue.compass.landmark_not_found", "No settlement found within 100 chunks.")
                     .withStyle(ChatFormatting.YELLOW)
               );
            }

            if (altar != null) {
               CompassBearingPolicy.BearingResult bearing = bearing(origin, altar);
               player.sendSystemMessage(
                  Component.translatableWithFallback(
                        "message.earth_xuanxue.compass.altar_found", "Astral Peak Altar: %s · %s blocks", direction(bearing), bearing.distanceBlocks()
                     )
                     .withStyle(ChatFormatting.GOLD)
               );
            } else {
               player.sendSystemMessage(
                  Component.translatableWithFallback(
                        "message.earth_xuanxue.compass.altar_not_found", "No Astral Peak Altar found within 100 chunks; explore farther and try again."
                     )
                     .withStyle(ChatFormatting.YELLOW)
               );
            }

            BlockPos nearest = landmark == null
               ? altar
               : (altar == null ? landmark : (horizontalDistanceSquared(origin, landmark) <= horizontalDistanceSquared(origin, altar) ? landmark : altar));
            boolean found = nearest != null;
            if (found) {
               CompassBearingPolicy.BearingResult bearing = bearing(origin, nearest);
               Vec3 start = player.position().add(0.0, 1.15, 0.0);

               for (int i = 1; i <= 16; i++) {
                  double length = i * 0.65;
                  double x = start.x + bearing.dxNorm() * length;
                  double z = start.z + bearing.dzNorm() * length;
                  serverLevel.sendParticles(ParticleTypes.END_ROD, x, start.y, z, 1, 0.02, 0.035, 0.02, 0.005);
                  serverLevel.sendParticles(XuanhuanParticles.QI_SPARK.get(), x, start.y + 0.08, z, 1, 0.03, 0.03, 0.03, 0.015);
               }

               serverLevel.playSound(null, origin, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9F, 1.3F);
            }

            player.getCooldowns().addCooldown(stack, found ? 100 : 40);
            return InteractionResult.SUCCESS_SERVER;
         }
      } else {
         return InteractionResult.PASS;
      }
   }

   private static CompassBearingPolicy.BearingResult bearing(BlockPos origin, BlockPos target) {
      return CompassBearingPolicy.resolveBearing(origin.getX(), origin.getZ(), target.getX(), target.getZ());
   }

   private static double horizontalDistanceSquared(BlockPos a, BlockPos b) {
      double dx = (double)a.getX() - b.getX();
      double dz = (double)a.getZ() - b.getZ();
      return dx * dx + dz * dz;
   }

   private static Component direction(CompassBearingPolicy.BearingResult bearing) {
      String key = bearing.directionKey();
      return Component.translatableWithFallback(key, key.substring(key.lastIndexOf(46) + 1).toUpperCase(Locale.ROOT));
   }

   private static BlockPos findFluidProbePos(Level level, Player player) {
      BlockHitResult hit = getPlayerPOVHitResult(level, player, Fluid.ANY);
      if (hit.getType() == Type.BLOCK) {
         BlockPos p = hit.getBlockPos();
         BlockState s = level.getBlockState(p);
         if (s.getBlock() instanceof SpiritSpringFluidBlock || s.getFluidState().is(FluidTags.WATER)) {
            return p;
         }
      }

      BlockPos feet = player.blockPosition();
      return !(level.getBlockState(feet).getBlock() instanceof SpiritSpringFluidBlock) && !level.getFluidState(feet).is(FluidTags.WATER) ? null : feet;
   }

   private static void reportWaterReading(Level level, Player player, BlockPos pos) {
      BlockState state = level.getBlockState(pos);
      if (state.getBlock() instanceof SpiritSpringFluidBlock) {
         int pct = state.getValue(SpiritSpringFluidBlock.CONCENTRATION) * 25;
         player.sendSystemMessage(
            Component.translatable("msg.earth_xuanxue.compass_fluid_reading", String.format("天地灵气 %d.0%%（独立灵泉源）", pct)).withStyle(ChatFormatting.AQUA)
         );
      } else {
         SolutionComposition comp = EarthCoreApi.fluids().sampleWorldFluid(level, pos);
         if (comp.solutePermille().isEmpty()) {
            player.sendSystemMessage(Component.translatable("msg.earth_xuanxue.compass_fluid_pure").withStyle(ChatFormatting.GRAY));
         } else {
            StringJoiner joiner = new StringJoiner(" · ");

            for (Entry<String, Integer> e : comp.solutePermille().entrySet()) {
               String name = FluidMixtureApi.soluteDisplayName(e.getKey()).getString();
               joiner.add(String.format("%s %.1f%%", name, e.getValue().intValue() / 10.0));
            }

            if (comp.temperatureK() >= 364) {
               joiner.add(String.format("%d°C（沸腾浓缩析晶中）", comp.temperatureK() - 273));
            } else if (comp.temperatureK() >= 325) {
               joiner.add(String.format("%d°C（受热温升）", comp.temperatureK() - 273));
            }

            player.sendSystemMessage(Component.translatable("msg.earth_xuanxue.compass_fluid_reading", joiner.toString()).withStyle(ChatFormatting.AQUA));
         }
      }
   }

   @Override
   public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
      lines.accept(Component.translatable("tooltip.earth_xuanxue.spirit_compass").withStyle(ChatFormatting.GOLD));
      lines.accept(Component.translatable("tooltip.earth_xuanxue.spirit_compass.use").withStyle(ChatFormatting.GRAY));
      lines.accept(
         Component.translatableWithFallback("tooltip.earth_xuanxue.spirit_compass.probe", "Right-click: local Spirit Field, mana and water solute readings.")
            .withStyle(ChatFormatting.GRAY)
      );
      lines.accept(
         Component.translatableWithFallback(
               "tooltip.earth_xuanxue.spirit_compass.locate",
               "Shift + right-click: locate BOTH the nearest settlement and Astral Peak Altar within 100 chunks."
            )
            .withStyle(ChatFormatting.GOLD)
      );
      lines.accept(
         Component.translatableWithFallback(
               "tooltip.earth_xuanxue.spirit_compass.bearing", "Shows eight-way direction and distance; starlight points toward the nearer destination."
            )
            .withStyle(ChatFormatting.DARK_AQUA)
      );
   }
}
