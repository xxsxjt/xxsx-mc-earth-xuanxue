package com.xxsx.earth.xuanxue;

import com.xxsx.earth.xuanxue.particle.XuanhuanParticles;
import java.util.Iterator;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class MeditationCushionBlock extends Block {
   public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
   public static final BooleanProperty OCCUPIED = BooleanProperty.create("occupied");
   private static final VoxelShape SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 3.0, 15.0);

   public MeditationCushionBlock(Properties properties) {
      super(properties);
      this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OCCUPIED, false));
   }

   @Override
   protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
      return SHAPE;
   }

   @Override
   protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
      return SHAPE;
   }

   @Override
   protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
      return this.sit(state, level, pos, player);
   }

   @Override
   protected InteractionResult useItemOn(
      ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult
   ) {
      return this.sit(state, level, pos, player);
   }

   @Override
   public BlockState getStateForPlacement(BlockPlaceContext context) {
      return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
   }

   @Override
   protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
      builder.add(FACING, OCCUPIED);
   }

   private InteractionResult sit(BlockState state, Level level, BlockPos pos, Player player) {
      if (level.isClientSide()) {
         return InteractionResult.SUCCESS;
      } else if (!(level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer)) {
         return InteractionResult.SUCCESS_SERVER;
      } else if (!XuanhuanLoreIntegration.knowsCirculation(serverPlayer)) {
         serverPlayer.sendSystemMessage(Component.translatable("lore.earth_lore.fail.lore_locked").withStyle(ChatFormatting.RED));
         return InteractionResult.SUCCESS_SERVER;
      } else if (ArcanaPower.getCultivationLevel(serverPlayer) <= 0) {
         serverPlayer.sendSystemMessage(Component.translatable("message.earth_xuanxue.practice.requires_qi_guiding").withStyle(ChatFormatting.RED));
         return InteractionResult.SUCCESS_SERVER;
      } else {
         MeditationSeatEntity seat = findSeat(serverLevel, pos);
         if (seat != null && seat.isVehicle()) {
            if (seat.getFirstPassenger() == serverPlayer) {
               CultivationNetwork.sync(serverPlayer, pos, true);
               return InteractionResult.SUCCESS_SERVER;
            } else {
               serverPlayer.sendSystemMessage(Component.translatable("message.earth_xuanxue.meditation_cushion.occupied").withStyle(ChatFormatting.YELLOW));
               return InteractionResult.SUCCESS_SERVER;
            }
         } else {
            if (serverPlayer.isPassenger()) {
               serverPlayer.stopRiding();
            }

            boolean created = false;
            if (seat == null) {
               seat = new MeditationSeatEntity(XuanhuanEarth.MEDITATION_SEAT.get(), serverLevel);
               seat.bindTo(pos);
               if (!serverLevel.addFreshEntity(seat)) {
                  return InteractionResult.SUCCESS_SERVER;
               }

               created = true;
            }

            if (!serverPlayer.startRiding(seat, true, true)) {
               if (created) {
                  seat.discard();
               }

               return InteractionResult.SUCCESS_SERVER;
            } else {
               if (!state.getValue(OCCUPIED)) {
                  serverLevel.setBlock(pos, state.setValue(OCCUPIED, true), 2);
               }

               Direction facing = state.getValue(FACING);
               serverPlayer.setYRot(facing.toYRot());
               serverPlayer.setYHeadRot(facing.toYRot());
               serverPlayer.setYBodyRot(facing.toYRot());
               serverLevel.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 0.55F, 1.15F);
               serverPlayer.sendSystemMessage(Component.translatable("message.earth_xuanxue.meditation_cushion.sit").withStyle(ChatFormatting.GREEN));
               performSeatedMeditation(serverLevel, pos, serverPlayer, false);
               CultivationNetwork.sync(serverPlayer, pos, true);
               return InteractionResult.SUCCESS_SERVER;
            }
         }
      }
   }

   private static MeditationSeatEntity findSeat(ServerLevel level, BlockPos pos) {
      AABB box = new AABB(pos).inflate(0.25);
      Iterator var3 = level.getEntities(EntityTypeTest.forClass(MeditationSeatEntity.class), box, seat -> seat.isBoundTo(pos)).iterator();
      return var3.hasNext() ? (MeditationSeatEntity)var3.next() : null;
   }

   @Override
   public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
      double cx = pos.getX() + 0.5;
      double cy = pos.getY() + 0.28;
      double cz = pos.getZ() + 0.5;
      boolean occ = state.getValue(OCCUPIED);
      if (occ || random.nextInt(3) == 0) {
         double ang = level.getGameTime() * 0.16 + random.nextDouble() * Math.PI * 2.0;
         double r = occ ? 0.65 : 0.42;
         level.addParticle(
            XuanhuanParticles.QI_SPARK.get(),
            cx + Math.cos(ang) * r,
            cy + random.nextDouble() * 0.45,
            cz + Math.sin(ang) * r,
            -Math.cos(ang) * 0.015,
            0.025,
            -Math.sin(ang) * 0.015
         );
         if (occ && random.nextInt(3) == 0) {
            level.addParticle(XuanhuanParticles.QI_RING.get(), cx, cy + 0.12, cz, 0.0, 0.0, 0.0);
         }
      }
   }

   public static boolean performSeatedMeditation(ServerLevel level, BlockPos pos, ServerPlayer serverPlayer, boolean quietCooldown) {
      return CultivationPractice.perform(level, pos, serverPlayer, CultivationPractice.Support.CUSHION, quietCooldown);
   }
}
