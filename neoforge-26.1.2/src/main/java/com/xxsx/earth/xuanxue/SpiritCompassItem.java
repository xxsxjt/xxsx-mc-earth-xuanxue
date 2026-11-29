package com.xxsx.earth.xuanxue;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.api.v1.FluidMixtureApi;
import com.xxsx.earth.core.component.SolutionComposition;
import java.util.Map;
import java.util.StringJoiner;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.function.Consumer;

public class SpiritCompassItem extends Item {
    public SpiritCompassItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide()) {
            // Check if player is aiming at or standing in water/spirit spring to read live solute concentrations
            BlockPos waterProbe = findFluidProbePos(level, player);
            if (waterProbe != null) {
                reportWaterReading(level, player, waterProbe);
            }

            ArcanaChunkField.Reading reading = Spirituality.reading(level, player.blockPosition());
            player.sendSystemMessage(Component.translatable(
                    "message.earth_xuanxue.compass.reading",
                    Spirituality.gradeName(reading.value()),
                    reading.value()).withStyle(ChatFormatting.AQUA));
            player.sendSystemMessage(Component.translatable("message.earth_xuanxue.compass.field",
                    reading.mainSource(),
                    ArcanaPower.format(reading.depletion())).withStyle(ChatFormatting.DARK_AQUA));
            player.sendSystemMessage(Component.translatable("message.earth_xuanxue.arcana.status",
                    ArcanaPower.format(ArcanaPower.getCurrentMana(player)),
                    ArcanaPower.format(ArcanaPower.getMaxMana(player)),
                    ArcanaPower.format(ArcanaPower.getXuanhuanBonus(player)),
                    ArcanaPower.format(ArcanaPower.getMagicBonus(player))).withStyle(ChatFormatting.LIGHT_PURPLE));
            player.sendSystemMessage(Component.translatable("message.earth_xuanxue.compass.hint")
                    .withStyle(ChatFormatting.GRAY));
        }
        return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
    }

    private static BlockPos findFluidProbePos(Level level, Player player) {
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY);
        if (hit.getType() == HitResult.Type.BLOCK) {
            BlockPos p = hit.getBlockPos();
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof SpiritSpringFluidBlock || s.getFluidState().is(FluidTags.WATER)) {
                return p;
            }
        }
        BlockPos feet = player.blockPosition();
        if (level.getBlockState(feet).getBlock() instanceof SpiritSpringFluidBlock
                || level.getFluidState(feet).is(FluidTags.WATER)) {
            return feet;
        }
        return null;
    }

    private static void reportWaterReading(Level level, Player player, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof SpiritSpringFluidBlock) {
            int pct = state.getValue(SpiritSpringFluidBlock.CONCENTRATION) * 25;
            player.sendSystemMessage(Component.translatable(
                    "msg.earth_xuanxue.compass_fluid_reading",
                    String.format("天地灵气 %d.0%%（独立灵泉源）", pct)
            ).withStyle(ChatFormatting.AQUA));
            return;
        }
        SolutionComposition comp = EarthCoreApi.fluids().sampleWorldFluid(level, pos);
        if (comp.solutePermille().isEmpty()) {
            player.sendSystemMessage(Component.translatable("msg.earth_xuanxue.compass_fluid_pure")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        StringJoiner joiner = new StringJoiner(" · ");
        for (Map.Entry<String, Integer> e : comp.solutePermille().entrySet()) {
            String name = FluidMixtureApi.soluteDisplayName(e.getKey()).getString();
            joiner.add(String.format("%s %.1f%%", name, e.getValue() / 10.0D));
        }
        if (comp.temperatureK() >= 364) {
            joiner.add(String.format("%d°C（沸腾浓缩析晶中）", comp.temperatureK() - 273));
        } else if (comp.temperatureK() >= 325) {
            joiner.add(String.format("%d°C（受热温升）", comp.temperatureK() - 273));
        }
        player.sendSystemMessage(Component.translatable(
                "msg.earth_xuanxue.compass_fluid_reading",
                joiner.toString()
        ).withStyle(ChatFormatting.AQUA));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.translatable("tooltip.earth_xuanxue.spirit_compass").withStyle(ChatFormatting.GOLD));
        lines.accept(Component.translatable("tooltip.earth_xuanxue.spirit_compass.use").withStyle(ChatFormatting.GRAY));
    }
}
