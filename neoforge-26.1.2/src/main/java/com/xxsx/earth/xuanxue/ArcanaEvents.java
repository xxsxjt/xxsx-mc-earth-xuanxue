package com.xxsx.earth.xuanxue;

import com.xxsx.earth.xuanxue.entity.ContractableSpiritBeastEntity;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.AnimalTameEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract;
import net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;

@EventBusSubscriber(modid = "earth_xuanxue")
public final class ArcanaEvents {
   private static final String ARCANA_PREFIX = "earth_arcana.";
   private static final String PENDING_BEAST_CONTRACT = "earth_arcana.pending_beast_contract";
   private static final String PENDING_BEAST_CONTRACT_AFTER = "earth_arcana.pending_beast_contract_after";

   private ArcanaEvents() {
   }

   @SubscribeEvent
   public static void onPlayerLoggedIn(PlayerLoggedInEvent event) {
      if (event.getEntity() instanceof ServerPlayer player) {
         CultivationNetwork.sync(player, player.blockPosition(), false);
      }
   }

   @SubscribeEvent
   public static void onPlayerRespawn(PlayerRespawnEvent event) {
      if (event.getEntity() instanceof ServerPlayer player) {
         CultivationNetwork.sync(player, player.blockPosition(), false);
      }
   }

   @SubscribeEvent
   public static void onPlayerChangedDimension(PlayerChangedDimensionEvent event) {
      if (event.getEntity() instanceof ServerPlayer player) {
         CultivationNetwork.sync(player, player.blockPosition(), false);
      }
   }

   @SubscribeEvent
   public static void onPlayerLoggedOut(PlayerLoggedOutEvent event) {
      if (event.getEntity() instanceof ServerPlayer player) {
         CultivationNetwork.forget(player);
      }
   }

   @SubscribeEvent(priority = EventPriority.LOWEST)
   public static void onCultivationStatusTick(Post event) {
      if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 10 == 0) {
         CultivationNetwork.syncIfChanged(player);
      }
   }

   public static void onQiGuidingLearned(ServerPlayer player) {
      XuanhuanAdvancements.grant(player, "qi_initiation");
   }

   public static void onBlockBreak(BreakBlockEvent event) {
      if (event.getLevel() instanceof ServerLevel level) {
         BlockPos var6 = event.getPos();
         BlockState state = event.getState();
         invalidateFieldCache(level, var6, state);
         if (!state.is(Blocks.FERN) && !state.is(Blocks.LARGE_FERN) && !state.is(Blocks.SHORT_GRASS) && !state.is(Blocks.TALL_GRASS)) {
            if (state.is(BlockTags.REDSTONE_ORES) && level.getRandom().nextFloat() < 0.25F) {
               Block.popResource(level, var6, new ItemStack(XuanhuanEarth.CINNABAR_SPIRIT_INK.get()));
            } else if (state.is(BlockTags.EMERALD_ORES) && level.getRandom().nextFloat() < 0.35F) {
               Block.popResource(level, var6, new ItemStack(XuanhuanEarth.SPIRIT_CRYSTAL_SHARD.get()));
            }
         } else {
            boolean onSpiritSoil = level.getBlockState(var6.below()).is(XuanhuanEarth.SPIRIT_SOIL.get());
            int field = Spirituality.measure(level, var6);
            if (onSpiritSoil || field >= 40 && level.getRandom().nextFloat() < 0.14F) {
               Block.popResource(
                  level,
                  var6,
                  new ItemStack(onSpiritSoil && level.getRandom().nextBoolean() ? XuanhuanEarth.SPIRIT_HERB.get() : XuanhuanEarth.SPIRIT_GRASS.get())
               );
            }
         }
      }
   }

   @SubscribeEvent
   public static void onFieldBlockPlace(EntityPlaceEvent event) {
      if (event.getLevel() instanceof ServerLevel level) {
         invalidateFieldCache(level, event.getPos(), event.getPlacedBlock());
      }
   }

   private static void invalidateFieldCache(ServerLevel level, BlockPos pos, BlockState state) {
      if (state.is(XuanhuanEarth.SPIRIT_VEIN_NODE.get())
         || state.is(XuanhuanEarth.SPIRIT_SPRING_STONE.get())
         || state.is(XuanhuanEarth.SPIRIT_SOIL.get())
         || state.is(XuanhuanEarth.SPIRIT_ARRAY_CORE.get())
         || state.is(XuanhuanEarth.SPIRIT_HERB_PLANT.get())
         || state.is(XuanhuanEarth.MEDITATION_CUSHION.get())
         || state.is(XuanhuanEarth.SPIRIT_STONE_ORE.get())
         || state.is(XuanhuanEarth.DEEPSLATE_SPIRIT_STONE_ORE.get())) {
         ArcanaChunkField.invalidateCache(level, pos);
      }
   }

   @SubscribeEvent
   public static void onSwordTechniqueDamage(LivingIncomingDamageEvent event) {
      if (!event.getEntity().level().isClientSide()
         && event.getSource().getEntity() instanceof ServerPlayer attacker
         && event.getSource().getDirectEntity() == attacker
         && event.getSource().is(DamageTypeTags.IS_PLAYER_ATTACK)
         && attacker != event.getEntity()
         && TechniqueBonusPolicy.isSwordOrHalberd(attacker.getMainHandItem())) {
         double multiplier = TechniqueBonusPolicy.weaponDamageMultiplier(attacker);
         if (multiplier > 1.0) {
            event.setAmount((float)(event.getAmount() * multiplier));
         }

         double manaGain = TechniqueBonusPolicy.weaponCritManaGain(attacker);
         if (manaGain > 0.0) {
            ArcanaPower.setCurrentMana(attacker, ArcanaPower.getCurrentMana(attacker) + manaGain);
         }
      }
   }

   @SubscribeEvent
   public static void onSpiritBeastContractAttempt(AnimalTameEvent event) {
      if (event.getAnimal() instanceof ContractableSpiritBeastEntity beast && event.getTamer() instanceof ServerPlayer player) {
         markPendingBeastContract(player, beast.getUUID());
      }
   }

   @SubscribeEvent
   public static void onContractInteraction(EntityInteract event) {
      if (event.getEntity() instanceof ServerPlayer player
         && event.getTarget() instanceof ContractableSpiritBeastEntity beast
         && event.getItemStack().is(XuanhuanEarth.SPIRIT_BEAST_SEAL.get())) {
         markPendingBeastContract(player, beast.getUUID());
      }
   }

   private static void markPendingBeastContract(ServerPlayer player, UUID beastId) {
      CompoundTag data = ArcanaPower.data(player);
      data.putString("earth_arcana.pending_beast_contract", beastId.toString());
      data.putLong("earth_arcana.pending_beast_contract_after", player.level().getGameTime() + 1L);
   }

   @SubscribeEvent
   public static void onPendingBeastContractTick(Post event) {
      if (event.getEntity() instanceof ServerPlayer player) {
         CompoundTag data = ArcanaPower.data(player);
         String pending = data.getStringOr("earth_arcana.pending_beast_contract", "");
         if (!pending.isBlank() && player.level().getGameTime() >= data.getLongOr("earth_arcana.pending_beast_contract_after", 0L)) {
            data.remove("earth_arcana.pending_beast_contract");
            data.remove("earth_arcana.pending_beast_contract_after");

            try {
               if (player.level().getEntity(UUID.fromString(pending)) instanceof ContractableSpiritBeastEntity beast && beast.isOwnedBy(player)) {
                  XuanhuanAdvancements.grant(player, "contract_spirit_beast");
               }
            } catch (IllegalArgumentException var6) {
            }
         }
      }
   }

   public static void onPlayerClone(Clone event) {
      CompoundTag source = event.getOriginal().getPersistentData();
      CompoundTag target = event.getEntity().getPersistentData();
      ArcanaPower.migrateLegacyData(source);
      ArcanaPower.migrateLegacyData(target);

      for (String key : source.keySet()) {
         if (key.startsWith("earth_arcana.")) {
            Tag value = source.get(key);
            if (value != null) {
               target.put(key, value.copy());
            }
         }
      }
   }
}
