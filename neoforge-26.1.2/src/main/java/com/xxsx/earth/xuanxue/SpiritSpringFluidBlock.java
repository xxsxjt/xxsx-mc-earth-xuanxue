package com.xxsx.earth.xuanxue;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.api.v1.FluidMixtureApi;
import com.xxsx.earth.core.component.SolutionComposition;
import com.xxsx.earth.core.fluid.FluidCellMixture;
import com.xxsx.earth.core.matter.ItemSubstanceRegistry;
import com.xxsx.earth.core.matter.MatterMixture;
import com.xxsx.earth.core.matter.MiscibilityGroup;
import com.xxsx.earth.core.matter.SubstanceRegistry;
import java.util.Map;
import com.xxsx.earth.core.matter.SubstancePhase;
import com.xxsx.earth.core.matter.SubstanceSpec;
import com.xxsx.earth.xuanxue.particle.XuanhuanParticles;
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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Standalone high-concentration Spirit Spring fluid block seamlessly bridged to Earth Core's
 * 3D world fluid mixture field:
 * - Finite bottle charges (3 glass bottles = 1 full source = 1 bucket; never infinite water).
 * - When adjacent to minecraft:water (e.g. poured on a beach and touching sea/river), transfers
 *   spirit_qi solute directly into EarthCoreApi.fluids() without overwriting vanilla water;
 *   once diluted to <= 25%, converts back to vanilla water carrying all remaining solute so 3D
 *   diffusion continues cleanly with zero stuck dead blocks.
 * - Registers a SoluteImmersionHook on earth_core so swimming in diffused ordinary seawater/ponds
 *   applies continuous concentration-scaled SPIRIT_SPRING_NOURISH or QI_OVERLOAD.
 */
public class SpiritSpringFluidBlock extends LiquidBlock {
    public static final String SOLUTE_SPIRIT_QI = "earth_xuanxue:spirit_qi";
    public static final int MAX_BOTTLE_CHARGES = 3;
    public static final int MAX_CONCENTRATION = 4;
    public static final int MIN_DIFFUSED_IMMERSION_PPM = 10_000; // 1.0%
    public static final int MIN_BOTTLE_PICKUP_PPM = 20_000;      // 2.0%
    public static final IntegerProperty CHARGES = IntegerProperty.create("charges", 1, MAX_BOTTLE_CHARGES);
    public static final IntegerProperty CONCENTRATION = IntegerProperty.create("concentration", 1, MAX_CONCENTRATION);

    private static volatile boolean coreBridgeRegistered = false;

    public SpiritSpringFluidBlock(FlowingFluid fluid, Properties properties) {
        super(fluid, properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(LEVEL, 0)
                .setValue(CHARGES, MAX_BOTTLE_CHARGES)
                .setValue(CONCENTRATION, MAX_CONCENTRATION));
    }

    /**
     * Registers Spirit Qi in Earth Core's SubstanceRegistry and attaches the world-water
     * immersion hook so diffused seawater/pond water applies continuous Qi effects.
     */
    public static void registerCoreFluidIntegration() {
        if (coreBridgeRegistered) {
            return;
        }
        coreBridgeRegistered = true;
        EarthCoreApi.substances().register(new SubstanceSpec(
                SOLUTE_SPIRIT_QI,
                "solute.earth_xuanxue.spirit_qi",
                SubstancePhase.SOLUTE,
                MiscibilityGroup.AQUEOUS,
                980.0D,
                270.0D,
                385.0D,
                0.0D,
                1.25D,
                0.95D,
                2.50D,
                1000,
                0.30D,
                0x3CE8D4
        ));
        // Register Xuanxue solid-liquid dissolution, thermal precipitation, and forgeable spirit-iron blanks
        ItemSubstanceRegistry items = EarthCoreApi.itemSubstances();
        items.register(new ItemSubstanceRegistry.ItemSubstanceProfile(
                "earth_xuanxue:spirit_stone_raw",
                MatterMixture.single(SOLUTE_SPIRIT_QI, SubstancePhase.SOLID, 80_000L, 293),
                SOLUTE_SPIRIT_QI, 80_000, true, 35, false));
        items.register(new ItemSubstanceRegistry.ItemSubstanceProfile(
                "earth_xuanxue:spirit_stone_core",
                MatterMixture.single(SOLUTE_SPIRIT_QI, SubstancePhase.SOLID, 240_000L, 293),
                SOLUTE_SPIRIT_QI, 240_000, true, 90, false));
        items.register(new ItemSubstanceRegistry.ItemSubstanceProfile(
                "earth_xuanxue:spirit_herb",
                MatterMixture.single(SOLUTE_SPIRIT_QI, SubstancePhase.SOLID, 35_000L, 293),
                SOLUTE_SPIRIT_QI, 35_000, false, 0, false));
        MatterMixture spiritIronMix = new MatterMixture(
                SubstancePhase.SOLID,
                Map.of("earth_core:iron", 860_000L, SOLUTE_SPIRIT_QI, 140_000L),
                293);
        items.register(new ItemSubstanceRegistry.ItemSubstanceProfile(
                "earth_xuanxue:spirit_iron_blank",
                spiritIronMix, null, 0, true, 120, true));
        items.register(new ItemSubstanceRegistry.ItemSubstanceProfile(
                "earth_xuanxue:spirit_iron_ingot",
                spiritIronMix, null, 0, true, 120, true));
        items.registerPrecipitate(SOLUTE_SPIRIT_QI, "earth_xuanxue:spirit_stone_raw");

        EarthCoreApi.fluids().registerImmersionHook((serverLevel, player, pos, sparseCell, effective) -> {
            int qiPpm = sparseCell.ppmOf(SOLUTE_SPIRIT_QI)
                    + (int) Math.round(sparseCell.ppmOf(SubstanceRegistry.RESONANT_FLUX) * 1.25D);
            if (qiPpm < MIN_DIFFUSED_IMMERSION_PPM) {
                return;
            }
            int permille = Math.max(10, Math.min(1000, (int) Math.round(qiPpm / 1000.0D)));
            applyImmersionEffect(player, permille);
        });
    }

    public static int concentrationFromPermille(int permille) {
        return Math.max(1, Math.min(MAX_CONCENTRATION, Math.round(Math.max(250, permille) / 250.0F)));
    }

    public static int requiredRealmForPermille(int permille) {
        int clamped = Math.max(0, Math.min(1000, permille));
        if (clamped < 250) {
            return 1;
        }
        if (clamped < 550) {
            return 1;
        }
        if (clamped < 800) {
            return 2;
        }
        return 3;
    }

    public static int requiredRealmForConcentration(int concentration) {
        return requiredRealmForPermille(Math.max(1, Math.min(MAX_CONCENTRATION, concentration)) * 250);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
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
        if (!level.isClientSide() && state.getValue(LEVEL) == 0) {
            level.scheduleTick(pos, this, 10);
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock,
                                   @Nullable Orientation orientation, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, orientation, movedByPiston);
        if (!level.isClientSide() && state.getValue(LEVEL) == 0) {
            level.scheduleTick(pos, this, 10);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        super.tick(state, level, pos, random);
        tryDiffuseWithNeighbors(state, level, pos);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        super.randomTick(state, level, pos, random);
        tryDiffuseWithNeighbors(state, level, pos);
    }

    private void tryDiffuseWithNeighbors(BlockState state, ServerLevel level, BlockPos pos) {
        if (state.getValue(LEVEL) != 0) {
            return;
        }
        int myConc = state.getValue(CONCENTRATION);
        // Check all 6 directions for adjacent vanilla water or other Spirit Spring source blocks
        for (Direction dir : Direction.values()) {
            BlockPos nPos = pos.relative(dir);
            BlockState nState = level.getBlockState(nPos);
            if (!(nState.getBlock() instanceof SpiritSpringFluidBlock)
                    && nState.getFluidState().is(FluidTags.WATER)) {
                // Transfer 250,000 ppm (25%) directly into Earth Core's 3D world fluid field on the water block
                int transferPpm = 250_000;
                int remainingConc = myConc - 1;
                EarthCoreApi.fluids().injectSolute(level, nPos, SOLUTE_SPIRIT_QI, transferPpm, 295);

                if (remainingConc <= 1) {
                    // Seamlessly hand off remaining solute to vanilla water so 3D diffusion continues cleanly
                    int remainingPpm = Math.max(0, remainingConc) * 250_000;
                    level.setBlock(pos, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
                    if (remainingPpm > 0) {
                        EarthCoreApi.fluids().injectSolute(level, pos, SOLUTE_SPIRIT_QI, remainingPpm, 295);
                    }
                } else {
                    level.setBlock(pos, state.setValue(CONCENTRATION, remainingConc), Block.UPDATE_ALL);
                    level.scheduleTick(pos, this, 12);
                }
                level.sendParticles(XuanhuanParticles.QI_MOTE.get(),
                        (pos.getX() + nPos.getX()) * 0.5D + 0.5D, pos.getY() + 0.85D,
                        (pos.getZ() + nPos.getZ()) * 0.5D + 0.5D,
                        5, 0.2D, 0.1D, 0.2D, 0.015D);
                return;
            } else if (nState.getBlock() instanceof SpiritSpringFluidBlock && nState.getValue(LEVEL) == 0) {
                int nConc = nState.getValue(CONCENTRATION);
                FluidMixtureApi.DiffusionStep step = EarthCoreApi.fluids().diffuseStep(myConc, nConc, MAX_CONCENTRATION);
                if (step.changed() && step.nextA() >= 1 && step.nextB() >= 1) {
                    level.setBlock(pos, state.setValue(CONCENTRATION, step.nextA()), Block.UPDATE_ALL);
                    level.setBlock(nPos, nState.setValue(CONCENTRATION, step.nextB()), Block.UPDATE_ALL);
                    level.scheduleTick(pos, this, 14);
                    level.scheduleTick(nPos, this, 14);
                    return;
                }
            }
        }
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity,
                                InsideBlockEffectApplier effectApplier, boolean intersects) {
        super.entityInside(state, level, pos, entity, effectApplier, intersects);
        if (level.isClientSide() || !(entity instanceof Player player)) {
            return;
        }
        if (player.tickCount % 15 != 0) {
            return;
        }
        int conc = state.getValue(CONCENTRATION);
        applyImmersionEffect(player, conc * 250);
    }

    public static void applyImmersionEffect(Player player, int permille) {
        int clamped = Math.max(10, Math.min(1000, permille));
        String pctText = String.format("%.1f", clamped / 10.0D);
        int ampNourish = Math.max(0, Math.min(3, (clamped - 1) / 250));

        if (player.isCreative() || player.isSpectator()) {
            player.addEffect(new MobEffectInstance(
                    XuanhuanEarth.SPIRIT_SPRING_NOURISH, 80, ampNourish, true, false, true));
            return;
        }
        int realm = ArcanaPower.getRealm(player);
        int cultLevel = ArcanaPower.getCultivationLevel(player);
        int effectiveStage = Math.max(realm, cultLevel >= 1 ? 1 : 0);
        int required = requiredRealmForPermille(clamped);

        if (effectiveStage <= 0) {
            if (clamped < 100) {
                // Very dilute (< 10%) trace spiritual water: gentle tingling without harsh overload
                return;
            }
            int amp = Math.max(0, Math.min(3, clamped / 280));
            player.addEffect(new MobEffectInstance(XuanhuanEarth.QI_OVERLOAD, 100, amp, false, true, true));
            if (player.tickCount % 60 == 0 && player instanceof ServerPlayer sp) {
                sp.sendSystemMessage(Component.translatable(
                        "msg.earth_xuanxue.spirit_spring_mortal_overload", pctText
                ).withStyle(ChatFormatting.RED), true);
            }
        } else if (effectiveStage < required) {
            int amp = Math.max(0, required - effectiveStage);
            player.addEffect(new MobEffectInstance(XuanhuanEarth.QI_OVERLOAD, 100, amp, false, true, true));
            if (player.tickCount % 60 == 0 && player instanceof ServerPlayer sp) {
                sp.sendSystemMessage(Component.translatable(
                        "msg.earth_xuanxue.spirit_spring_too_concentrated", pctText, required
                ).withStyle(ChatFormatting.LIGHT_PURPLE), true);
            }
        } else {
            player.removeEffect(XuanhuanEarth.QI_OVERLOAD);
            player.addEffect(new MobEffectInstance(
                    XuanhuanEarth.SPIRIT_SPRING_NOURISH, 90, ampNourish, true, false, true));
            if (player.tickCount % 75 == 0 && player instanceof ServerPlayer sp) {
                sp.sendSystemMessage(Component.translatable(
                        "msg.earth_xuanxue.spirit_spring_nourish", pctText
                ).withStyle(ChatFormatting.AQUA), true);
            }
        }
    }

    @Override
    public ItemStack pickupBlock(@Nullable LivingEntity entity, LevelAccessor level, BlockPos pos, BlockState state) {
        if (state.getValue(LEVEL) == 0 && state.getValue(CHARGES) == MAX_BOTTLE_CHARGES) {
            int conc = state.getValue(CONCENTRATION);
            ItemStack picked = super.pickupBlock(entity, level, pos, state);
            if (!picked.isEmpty()) {
                EarthCoreApi.fluids().writeComposition(picked, SolutionComposition.singleSolute(
                        "minecraft:water", SOLUTE_SPIRIT_QI, conc * 250, 1000, 295));
            }
            return picked;
        }
        return ItemStack.EMPTY;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        int conc = state.getValue(CONCENTRATION);
        int chance = Math.max(2, 7 - conc);
        if (state.getValue(LEVEL) == 0 && random.nextInt(chance) == 0) {
            double x = pos.getX() + 0.15D + random.nextDouble() * 0.7D;
            double y = pos.getY() + 0.9D;
            double z = pos.getZ() + 0.15D + random.nextDouble() * 0.7D;
            level.addParticle(XuanhuanParticles.QI_MOTE.get(), x, y, z, 0.0D, 0.025D, 0.0D);
        }
    }

    public static void onGlassBottleUse(PlayerInteractEvent.RightClickItem event) {
        ItemStack stack = event.getItemStack();
        if (!stack.is(Items.GLASS_BOTTLE)) {
            return;
        }
        Player player = event.getEntity();
        Level level = event.getLevel();
        BlockHitResult hit = Item.getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (!level.mayInteract(player, pos)) {
            return;
        }
        InteractionHand hand = event.getHand();

        // Case 1: Standalone SpiritSpringFluidBlock source
        if (state.getBlock() instanceof SpiritSpringFluidBlock && state.getValue(LEVEL) == 0) {
            if (!level.isClientSide()) {
                int charges = state.getValue(CHARGES);
                int conc = state.getValue(CONCENTRATION);
                if (charges <= 1) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                } else {
                    level.setBlock(pos, state.setValue(CHARGES, charges - 1), Block.UPDATE_ALL);
                }
                level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 1.12F);
                ItemStack filled = new ItemStack(XuanhuanEarth.SPIRIT_SPRING_BOTTLE.get());
                EarthCoreApi.fluids().writeComposition(filled, SolutionComposition.singleSolute(
                        "minecraft:water", SOLUTE_SPIRIT_QI, conc * 250, 333, 295));
                ItemStack result = ItemUtils.createFilledResult(stack, player, filled);
                player.setItemInHand(hand, result);
                if (level instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(XuanhuanParticles.QI_MOTE.get(),
                            pos.getX() + 0.5D, pos.getY() + 0.85D, pos.getZ() + 0.5D, 5, 0.2D, 0.15D, 0.2D, 0.02D);
                }
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }

        // Case 2: Ordinary water block containing diffused Spirit Qi (>= 2.0%) from Earth Core fluid field
        if (state.is(Blocks.WATER) && state.getFluidState().isSource()) {
            if (level instanceof ServerLevel serverLevel) {
                int qiPpm = EarthCoreApi.fluids().solutePpmAt(serverLevel, pos, SOLUTE_SPIRIT_QI);
                if (qiPpm < MIN_BOTTLE_PICKUP_PPM) {
                    return; // Let earth_core or vanilla handle weak trace water
                }
                SolutionComposition extracted = EarthCoreApi.fluids().extractWorldSolutes(serverLevel, pos, 333);
                ItemStack filled = new ItemStack(XuanhuanEarth.SPIRIT_SPRING_BOTTLE.get());
                EarthCoreApi.fluids().writeComposition(filled, extracted);
                level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 1.12F);
                ItemStack result = ItemUtils.createFilledResult(stack, player, filled);
                player.setItemInHand(hand, result);
                serverLevel.sendParticles(XuanhuanParticles.QI_MOTE.get(),
                        pos.getX() + 0.5D, pos.getY() + 0.85D, pos.getZ() + 0.5D, 5, 0.2D, 0.15D, 0.2D, 0.02D);
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
            }
        }
    }
}
