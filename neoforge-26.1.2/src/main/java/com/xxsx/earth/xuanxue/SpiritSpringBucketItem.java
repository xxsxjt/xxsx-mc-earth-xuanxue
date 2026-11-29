package com.xxsx.earth.xuanxue;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.component.SolutionComposition;
import com.xxsx.earth.xuanxue.particle.XuanhuanParticles;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Bucket of Spirit Spring fluid integrated with Earth Core's 3D world fluid mixture engine:
 * - Pouring into ordinary water (ocean, river, pond) injects exact solute mass directly into
 *   EarthCoreApi.fluids() so concentration diffuses smoothly block-by-block in 3D without
 *   overwriting vanilla water or freezing into dead blocks.
 * - Pouring onto dry land/air places the standalone glowing SpiritSpringFluidBlock.
 */
public final class SpiritSpringBucketItem extends BucketItem {
    public SpiritSpringBucketItem(Fluid content, Properties properties) {
        super(content, properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY);
        if (hit.getType() == HitResult.Type.BLOCK) {
            BlockPos hitPos = hit.getBlockPos();
            BlockPos adjPos = hitPos.relative(hit.getDirection());
            BlockPos waterTarget = findMiscibleWaterTarget(level, hitPos, adjPos);
            if (waterTarget != null && level.mayInteract(player, waterTarget)) {
                if (level instanceof ServerLevel serverLevel) {
                    SolutionComposition comp = readBucketComposition(stack);
                    EarthCoreApi.fluids().injectSolution(serverLevel, waterTarget, comp);
                    level.playSound(null, waterTarget, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.1F);
                    serverLevel.sendParticles(
                            XuanhuanParticles.QI_MOTE.get(),
                            waterTarget.getX() + 0.5D,
                            waterTarget.getY() + 0.92D,
                            waterTarget.getZ() + 0.5D,
                            14,
                            0.35D,
                            0.18D,
                            0.35D,
                            0.025D
                    );
                    double pct = comp.percentOf(SpiritSpringFluidBlock.SOLUTE_SPIRIT_QI);
                    if (player instanceof ServerPlayer sp) {
                        sp.sendSystemMessage(Component.translatable(
                                "msg.earth_xuanxue.spirit_spring_injected_water",
                                String.format("%.1f", pct)
                        ).withStyle(ChatFormatting.AQUA), true);
                    }
                    ItemStack emptyResult = getEmptySuccessItem(stack, player);
                    player.setItemInHand(hand, emptyResult);
                }
                return InteractionResult.SUCCESS;
            }
        }
        return super.use(level, player, hand);
    }

    @Nullable
    private static BlockPos findMiscibleWaterTarget(Level level, BlockPos hitPos, BlockPos adjPos) {
        BlockState hitState = level.getBlockState(hitPos);
        if (!(hitState.getBlock() instanceof SpiritSpringFluidBlock)
                && hitState.getFluidState().is(FluidTags.WATER)) {
            return hitPos;
        }
        BlockState adjState = level.getBlockState(adjPos);
        if (!(adjState.getBlock() instanceof SpiritSpringFluidBlock)
                && adjState.getFluidState().is(FluidTags.WATER)) {
            return adjPos;
        }
        return null;
    }

    public static SolutionComposition readBucketComposition(ItemStack stack) {
        return EarthCoreApi.fluids().readComposition(stack).orElseGet(() ->
                SolutionComposition.singleSolute(
                        "minecraft:water",
                        SpiritSpringFluidBlock.SOLUTE_SPIRIT_QI,
                        1000,
                        1000,
                        295
                ));
    }

    @Override
    public void checkExtraContent(@Nullable LivingEntity entity, Level level, ItemStack stack, BlockPos pos) {
        super.checkExtraContent(entity, level, stack, pos);
        if (level.isClientSide()) {
            return;
        }
        BlockState placed = level.getBlockState(pos);
        if (placed.getBlock() instanceof SpiritSpringFluidBlock) {
            SolutionComposition comp = readBucketComposition(stack);
            int conc = SpiritSpringFluidBlock.concentrationFromPermille(
                    comp.concentrationOf(SpiritSpringFluidBlock.SOLUTE_SPIRIT_QI));
            if (placed.getValue(SpiritSpringFluidBlock.CONCENTRATION) != conc) {
                level.setBlock(pos, placed.setValue(SpiritSpringFluidBlock.CONCENTRATION, conc), Block.UPDATE_ALL);
            }
            level.scheduleTick(pos, placed.getBlock(), 8);
        }
    }

    public static ItemStack withConcentration(int concentration) {
        int clamped = Math.max(1, Math.min(SpiritSpringFluidBlock.MAX_CONCENTRATION, concentration));
        return withPermille(clamped * 250);
    }

    public static ItemStack withPermille(int permille) {
        ItemStack stack = new ItemStack(XuanhuanEarth.SPIRIT_SPRING_BUCKET.get());
        int clamped = Math.max(10, Math.min(1000, permille));
        EarthCoreApi.fluids().writeComposition(stack, SolutionComposition.singleSolute(
                "minecraft:water",
                SpiritSpringFluidBlock.SOLUTE_SPIRIT_QI,
                clamped,
                1000,
                295
        ));
        return stack;
    }
}
