package com.xxsx.earth.xuanxue;

import net.minecraft.world.WorldlyContainer;
import org.jetbrains.annotations.Nullable;
import com.xxsx.earth.xuanxue.particle.XuanhuanParticles;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import com.xxsx.earth.xuanxue.entity.ContractableSpiritBeastEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.golem.AbstractGolem;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class XuanhuanMachineBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer {
   private static final int[] SLOTS_INPUT = { 0, 1 };
   private static final int[] SLOTS_OUTPUT = { 2, 3, 4 };

   @Override
   public int[] getSlotsForFace(Direction side) {
      return side == Direction.DOWN ? SLOTS_OUTPUT : SLOTS_INPUT;
   }

   @Override
   public boolean canPlaceItemThroughFace(int index, ItemStack stack, @Nullable Direction direction) {
      return direction != Direction.DOWN && index < 2 && this.canPlaceItem(index, stack);
   }

   @Override
   public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
      return direction == Direction.DOWN && index >= 2;
   }
   public static final int SLOT_PRIMARY = 0;
   public static final int SLOT_CATALYST = 1;
   public static final int INPUT_SLOT_COUNT = 2;
   public static final int SLOT_OUTPUT_START = 2;
   public static final int OUTPUT_SLOT_COUNT = 3;
   public static final int SLOT_COUNT = 5;
   public static final int DATA_COUNT = 13;
   private static final int INVENTORY_VERSION = 2;
   private final ContainerData data = new ContainerData() {
      {
         Objects.requireNonNull(XuanhuanMachineBlockEntity.this);
      }

      @Override
      public int get(int index) {
         return switch (index) {
            case 0 -> XuanhuanMachineBlockEntity.this.progress;
            case 1 -> XuanhuanMachineBlockEntity.this.machineProcessTime();
            case 2 -> XuanhuanMachineBlockEntity.this.redstoneMode.id;
            case 3 -> XuanhuanMachineBlockEntity.this.active ? 1 : 0;
            case 4 -> XuanhuanMachineBlockEntity.this.fieldValue;
            case 5 -> (int)Math.round(XuanhuanMachineBlockEntity.this.fieldDepletion);
            case 6 -> XuanhuanMachineBlockEntity.this.structureTier;
            case 7 -> XuanhuanMachineBlockEntity.this.processState.id;
            case 8 -> XuanhuanMachineBlockEntity.this.fireMode.id;
            case 9 -> XuanhuanMachineBlockEntity.this.temperature;
            case 10 -> XuanhuanMachineBlockEntity.this.arrayMode.id;
            case 11 -> XuanhuanMachineBlockEntity.this.energySourceMode;
            case 12 -> XuanhuanMachineBlockEntity.this.targetTempK;
            default -> 0;
         };
      }

      @Override
      public void set(int index, int value) {
         switch (index) {
            case 0:
               XuanhuanMachineBlockEntity.this.progress = Math.max(0, value);
            case 1:
            default:
               break;
            case 2:
               XuanhuanMachineBlockEntity.this.redstoneMode = XuanhuanMachineBlockEntity.RedstoneMode.byId(value);
               break;
            case 3:
               XuanhuanMachineBlockEntity.this.active = value != 0;
               break;
            case 4:
               XuanhuanMachineBlockEntity.this.fieldValue = Math.max(0, value);
               break;
            case 5:
               XuanhuanMachineBlockEntity.this.fieldDepletion = Math.max(0, value);
               break;
            case 6:
               XuanhuanMachineBlockEntity.this.structureTier = Math.max(0, value);
               break;
            case 7:
               XuanhuanMachineBlockEntity.this.processState = XuanhuanMachineBlockEntity.ProcessState.byId(value);
               break;
            case 8:
               XuanhuanMachineBlockEntity.this.fireMode = XuanhuanMachineBlockEntity.FireMode.byId(value);
               break;
            case 9:
               XuanhuanMachineBlockEntity.this.temperature = Math.max(300, Math.min(1200, value));
               break;
            case 10:
               XuanhuanMachineBlockEntity.this.arrayMode = XuanhuanMachineBlockEntity.ArrayMode.byId(value);
               break;
            case 11:
               XuanhuanMachineBlockEntity.this.energySourceMode = Math.max(0, Math.min(2, value));
               break;
            case 12:
               XuanhuanMachineBlockEntity.this.targetTempK = Math.max(0, value);
         }
      }

      @Override
      public int getCount() {
         return 13;
      }
   };
   private NonNullList<ItemStack> items = NonNullList.withSize(5, ItemStack.EMPTY);

   @Override
   public void setChanged() {
      super.setChanged();
      if (this.level != null && !this.level.isClientSide()) {
         this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
      }
   }

   @Override
   public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
      return this.saveWithoutMetadata(registries);
   }

   @org.jetbrains.annotations.Nullable
   @Override
   public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
      return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
   }
   private int progress;
   private XuanhuanMachineBlockEntity.RedstoneMode redstoneMode = XuanhuanMachineBlockEntity.RedstoneMode.ALWAYS;
   private boolean active;
   private int fieldValue;
   private double fieldDepletion;
   private int structureTier;
   private XuanhuanMachineBlockEntity.ProcessState processState = XuanhuanMachineBlockEntity.ProcessState.MISSING_INPUT;
   private String currentRecipeId = "";
   private XuanhuanMachineBlockEntity.FireMode fireMode = XuanhuanMachineBlockEntity.FireMode.MEDIUM;
   private int temperature = 300;
   private int targetTempK;
   private int energySourceMode;
   private XuanhuanMachineBlockEntity.ArrayMode arrayMode = XuanhuanMachineBlockEntity.ArrayMode.GATHER;
   private double storedAeu = 0.0;
   private int arrayRadius = 8;
   private int radiusBonus = 0;
   private boolean formalArrayActive;
   private boolean arrayAdvancementGranted;

   public XuanhuanMachineBlockEntity(BlockPos pos, BlockState state) {
      super(XuanhuanEarth.XUANHUAN_MACHINE_BLOCK_ENTITY.get(), pos, state);
   }

   public static int computeTemperature(int fieldVal, XuanhuanMachineBlockEntity.FireMode mode) {
      int clamped = Math.max(0, Math.min(100, fieldVal));
      double offset = clamped - 50.0;

      int raw = switch (mode) {
         case GENTLE -> (int)Math.floor(430.0 + offset * 0.8);
         case MEDIUM -> (int)Math.floor(630.0 + offset * 0.9);
         case FIERCE -> (int)Math.floor(870.0 + offset);
      };
      return Math.max(300, Math.min(1200, raw));
   }

   public static void serverTick(Level level, BlockPos pos, BlockState state, XuanhuanMachineBlockEntity machine) {
      boolean changed = machine.active;
      machine.active = false;
      int previousTemperature = machine.temperature;
      int previousTargetTempK = machine.targetTempK;
      int previousEnergySourceMode = machine.energySourceMode;
      ArcanaChunkField.Reading reading = Spirituality.reading(level, pos);
      machine.fieldValue = reading.value();
      machine.fieldDepletion = reading.depletion();
      int previousStructureTier = machine.structureTier;
      machine.structureTier = XuanhuanStructures.tierFor(machine.kind(), level, pos);
      machine.targetTempK = 0;
      if (machine.kind() == XuanhuanMachineBlock.Kind.ALCHEMY_FURNACE && (machine.temperature == 300 || level.getGameTime() % 20L == 0L)) {
         machine.temperature = computeTemperature(machine.fieldValue, machine.fireMode);
      }

      machine.targetTempK = 0;
      machine.energySourceMode = 0;
      if (machine.temperature != previousTemperature || previousTargetTempK != 0 || previousEnergySourceMode != 0) {
         changed = true;
      }

      if (!machine.redstoneMode.allows(level.hasNeighborSignal(pos))) {
         machine.formalArrayActive = false;
         machine.processState = XuanhuanMachineBlockEntity.ProcessState.REDSTONE_PAUSED;
         machine.finishTick(level, pos, state, changed);
      } else {
         boolean formalArray = machine.hasNearbyFormalArray(level, pos);
         ServerPlayer nearbyOwner = machine.findNearbyOwner(level);
         if (machine.kind() == XuanhuanMachineBlock.Kind.SPIRIT_ARRAY_CORE
            && machine.structureTier > 0
            && !machine.arrayAdvancementGranted
            && nearbyOwner != null) {
            XuanhuanAdvancements.grant(nearbyOwner, "form_spirit_array");
            machine.arrayAdvancementGranted = true;
         }

         machine.formalArrayActive = machine.kind() == XuanhuanMachineBlock.Kind.SPIRIT_ARRAY_CORE && machine.structureTier > 0;
         if (machine.structureTier != previousStructureTier) {
            changed = true;
         }

         if (machine.kind() == XuanhuanMachineBlock.Kind.SPIRIT_ARRAY_CORE && machine.structureTier > 0) {
            machine.tickArrayModeEffects(level, pos);
         }

         ItemStack primary = machine.items.get(0);
         ItemStack catalyst = machine.items.get(1);
         if (primary.isEmpty() || catalyst.isEmpty()) {
            machine.processState = XuanhuanMachineBlockEntity.ProcessState.MISSING_INPUT;
         }

         Optional<XuanhuanMachineBlock.Recipe> match = XuanhuanMachineBlock.findRecipe(machine.kind(), primary, catalyst);
         if (match.isEmpty()) {
            if (!primary.isEmpty() && !catalyst.isEmpty()) {
               machine.processState = XuanhuanMachineBlockEntity.ProcessState.INVALID_COMBINATION;
            }

            if (machine.progress != 0) {
               machine.progress = 0;
               changed = true;
            }

            machine.currentRecipeId = "";
            XuanhuanLoreIntegration.clearMachineFault(machine);
            machine.finishTick(level, pos, state, changed);
         } else {
            XuanhuanMachineBlock.Recipe recipe = match.get();
            if (!recipe.id().equals(machine.currentRecipeId)) {
               machine.progress = 0;
               machine.currentRecipeId = recipe.id();
               changed = true;
            }

            if (!recipe.outputs().isEmpty()
               && XuanhuanLoreIntegration.isMachineProductLockedAndMarkFault(machine, recipe.outputs().getFirst().item().get().asItem())) {
               machine.processState = XuanhuanMachineBlockEntity.ProcessState.LORE_LOCKED;
               machine.finishTick(level, pos, state, changed);
            } else {
               XuanhuanLoreIntegration.clearMachineFault(machine);
               int requiredField = machine.effectiveMinField(recipe);
               machine.targetTempK = recipe.targetTempK();
               if (machine.targetTempK != previousTargetTempK) {
                  changed = true;
               }

               double availableField = SpiritFieldLedger.availableField(reading.value(), reading.depletion());
               double requiredMana = machine.requiredPlayerMana(nearbyOwner, formalArray);
               boolean playerManaAvailable = nearbyOwner != null && requiredMana > 0.0 && ArcanaPower.canSpendMana(nearbyOwner, requiredMana);
               boolean talismanFieldChargeAvailable = machine.kind() != XuanhuanMachineBlock.Kind.TALISMAN_TABLE
                  || availableField >= SpiritFieldLedger.fieldCostOfAeu(24.0);
               boolean chunkEnergyAvailable = reading.value() >= requiredField && availableField >= requiredField && talismanFieldChargeAvailable;
               machine.energySourceMode = playerManaAvailable ? (formalArray ? 2 : 1) : (formalArray ? 2 : 0);
               if (machine.energySourceMode != previousEnergySourceMode) {
                  changed = true;
               }

               if (!playerManaAvailable && !chunkEnergyAvailable) {
                  machine.processState = XuanhuanMachineBlockEntity.ProcessState.FIELD_LOW;
                  machine.finishTick(level, pos, state, changed);
               } else if (!machine.canFitOutputs(recipe.outputStacks())) {
                  machine.processState = XuanhuanMachineBlockEntity.ProcessState.OUTPUT_FULL;
                  machine.finishTick(level, pos, state, changed);
               } else {
                  machine.active = true;
                  machine.processState = XuanhuanMachineBlockEntity.ProcessState.RUNNING;
                  machine.progress++;
                  changed = true;
                  machine.emitWorkingEffects(level, pos);
                  if (machine.progress >= machine.machineProcessTime()) {
                     if (machine.completeCraft(level, pos, reading, recipe, requiredField, formalArray)) {
                        machine.progress = 0;
                     } else {
                        machine.active = false;
                        machine.processState = XuanhuanMachineBlockEntity.ProcessState.FIELD_LOW;
                     }
                  }

                  machine.finishTick(level, pos, state, changed);
               }
            }
         }
      }
   }

   private boolean completeCraft(
      Level level, BlockPos pos, ArcanaChunkField.Reading reading, XuanhuanMachineBlock.Recipe recipe, int requiredField, boolean formalArray
   ) {
      ServerPlayer onlineOwner = this.findNearbyOwner(level);
      double availableField = SpiritFieldLedger.availableField(reading.value(), reading.depletion());
      double playerManaCost = this.requiredPlayerMana(onlineOwner, formalArray);
      boolean playerManaSpent = onlineOwner != null && playerManaCost > 0.0 && ArcanaPower.trySpendMana(onlineOwner, playerManaCost);
      boolean talismanFieldCostAvailable = this.kind() != XuanhuanMachineBlock.Kind.TALISMAN_TABLE || availableField >= SpiritFieldLedger.fieldCostOfAeu(24.0);
      if (playerManaSpent || reading.value() >= requiredField && !(availableField < requiredField) && talismanFieldCostAvailable) {
         double fieldDraw = recipe.fieldDraw() > 0.0
            ? recipe.fieldDraw()
            : (recipe.id().equals("spirit_stone_from_raw") ? 4.0 : requiredField / (this.structureTier > 0 ? 10.0 : 8.0));
         if (this.kind() == XuanhuanMachineBlock.Kind.SPIRIT_ARRAY_CORE && onlineOwner != null) {
            fieldDraw *= TechniqueBonusPolicy.arrayDepletionMultiplier(onlineOwner);
         }

         this.consumeInput(0, recipe.primary().count());
         this.consumeInput(1, recipe.catalyst().count());
         if (this.kind() == XuanhuanMachineBlock.Kind.ALCHEMY_FURNACE && recipe.targetTempK() > 0) {
            this.temperature = computeTemperature(this.fieldValue, this.fireMode);
            if (this.temperature < recipe.targetTempK() - 100) {
               this.insertOutputs(List.of(new ItemStack(XuanhuanEarth.FAILED_PILL.get(), 1)));
            } else if (this.temperature > recipe.targetTempK() + 150) {
               if (level instanceof ServerLevel serverLevel) {
                  AABB blast = new AABB(pos).inflate(3.5);

                  for (LivingEntity entity : serverLevel.getEntitiesOfClass(LivingEntity.class, blast)) {
                     if (entity instanceof AbstractVillager || entity instanceof AbstractGolem
                        || entity instanceof ContractableSpiritBeastEntity
                        || (entity instanceof TamableAnimal tame && tame.isTame())) {
                        continue;
                     }
                     entity.hurtServer(serverLevel, serverLevel.damageSources().magic(), 4.0F);
                  }

                  serverLevel.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.7F, 1.2F);
                  XuanhuanEffects.sparkBurst(serverLevel, Vec3.atCenterOf(pos).add(0.0, 0.8, 0.0), 16, 0.14);
               }

               this.insertOutputs(List.of(new ItemStack(XuanhuanEarth.PILL_RESIDUE.get(), 1)));
            } else {
               double rate = recipe.baseSuccessRate();
               if (onlineOwner != null && onlineOwner.hasEffect(XuanhuanEarth.AUSPICIOUS)) {
                  rate += 0.05;
               }

               if (hasNearbyAlchemyArray(level, pos)) {
                  rate += 0.1;
               }

               if (level.getRandom().nextDouble() < Math.min(1.0, rate)) {
                  List<ItemStack> produced = this.stampOutputs(level, pos, reading, recipe.outputStacks(), onlineOwner);
                  if (onlineOwner != null && level.getRandom().nextDouble() < TechniqueBonusPolicy.alchemyDoubleYieldChance(onlineOwner)) {
                     List<ItemStack> withBonus = copyStacks(produced);
                     ItemStack firstPill = withBonus.stream().filter(XuanhuanMachineBlockEntity::isPillStack).findFirst().orElse(null);
                     if (firstPill != null) {
                        firstPill.grow(1);
                        if (this.canFitOutputs(withBonus)) {
                           produced = withBonus;
                        }
                     }
                  }

                  this.insertOutputs(produced);
                  recordOutputs(onlineOwner, produced);
                  if (onlineOwner != null && produced.stream().anyMatch(XuanhuanMachineBlockEntity::isPillStack)) {
                     XuanhuanAdvancements.grant(onlineOwner, "brew_first_pill");
                  }

                  if (level.getRandom().nextDouble() < 0.25) {
                     ItemStack residue = new ItemStack(XuanhuanEarth.PILL_RESIDUE.get(), 1);
                     if (this.canFitOutputs(List.of(residue))) {
                        this.insertOutputs(List.of(residue));
                     }
                  }
               } else {
                  this.insertOutputs(List.of(new ItemStack(XuanhuanEarth.FAILED_PILL.get(), 1)));
               }
            }
         } else {
            List<ItemStack> producedx = this.stampOutputs(level, pos, reading, recipe.outputStacks(), onlineOwner);
            this.insertOutputs(producedx);
            recordOutputs(onlineOwner, producedx);
            if (this.kind() == XuanhuanMachineBlock.Kind.TALISMAN_TABLE && level instanceof ServerLevel serverLevel) {
               consumeBrushDurabilityIfApplicable(serverLevel, pos, onlineOwner);
               if (onlineOwner != null) {
                  XuanhuanAdvancements.grant(onlineOwner, "inscribe_talisman");
               }
            }
         }

         if (playerManaSpent) {
            double residualFraction = formalArray ? 0.0 : 0.2;
            if (this.kind() == XuanhuanMachineBlock.Kind.TALISMAN_TABLE) {
               if (residualFraction > 0.0) {
                  Spirituality.consumeField(level, pos, 24.0 * residualFraction);
               }
            } else {
               Spirituality.consumeFieldLevels(level, pos, Math.max(0.0, fieldDraw * residualFraction));
            }

            if (level instanceof ServerLevel serverLevelx && onlineOwner != null) {
               serverLevelx.sendParticles(
                  XuanhuanParticles.QI_MOTE.get(), onlineOwner.getX(), onlineOwner.getY() + 1.0, onlineOwner.getZ(), 6, 0.25, 0.35, 0.25, 0.015
               );
               onlineOwner.sendSystemMessage(Component.translatable("msg.earth_xuanxue.mana_steadies_craft").withStyle(ChatFormatting.AQUA));
            }
         } else if (this.kind() == XuanhuanMachineBlock.Kind.TALISMAN_TABLE) {
            Spirituality.consumeField(level, pos, 24.0);
         } else {
            Spirituality.consumeFieldLevels(level, pos, Math.max(1.0, fieldDraw));
         }

         this.emitCompletionEffects(level, pos);
         return true;
      } else {
         return false;
      }
   }

   private static List<ItemStack> copyStacks(List<ItemStack> stacks) {
      return stacks.stream().map(ItemStack::copy).toList();
   }

   private static boolean isPillStack(ItemStack stack) {
      return !stack.isEmpty()
         && (stack.has(XuanhuanEarth.PILL_COMPONENT.get()) || stack.getItem() instanceof XuanhuanPillItem || stack.getItem() instanceof QiRecoveryPillItem);
   }

   private ServerPlayer findOnlineOwner(Level level) {
      if (level instanceof ServerLevel serverLevel) {
         Optional<UUID> ownerId = XuanhuanLoreIntegration.machineOwner(this);
         return ownerId.<ServerPlayer>map(uuid -> serverLevel.getServer().getPlayerList().getPlayer(uuid)).orElse(null);
      } else {
         return null;
      }
   }

   private ServerPlayer findNearbyOwner(Level level) {
      ServerPlayer owner = this.findOnlineOwner(level);
      return owner != null && owner.level() == level && !(owner.distanceToSqr(Vec3.atCenterOf(this.worldPosition)) > 576.0) ? owner : null;
   }

   private double requiredPlayerMana(ServerPlayer owner, boolean formalArray) {
      if (owner == null) {
         return 0.0;
      } else {
         return switch (this.kind()) {
            case ALCHEMY_FURNACE -> 14.0 * (!formalArray && this.fieldValue < 50 ? 1.0 : 0.7);
            case TALISMAN_TABLE -> 18.0 * TechniqueBonusPolicy.talismanCraftFieldCostMultiplier(owner) * (formalArray ? 0.8 : 1.0);
            case SPIRIT_ARRAY_CORE -> 0.0;
         };
      }
   }

   private boolean hasNearbyFormalArray(Level level, BlockPos pos) {
      for (int dx = -8; dx <= 8; dx++) {
         for (int dz = -8; dz <= 8; dz++) {
            for (int dy = -4; dy <= 4; dy++) {
               BlockPos check = pos.offset(dx, dy, dz);
               if (level.isLoaded(check)
                  && level.getBlockEntity(check) instanceof XuanhuanMachineBlockEntity array
                  && array.kind() == XuanhuanMachineBlock.Kind.SPIRIT_ARRAY_CORE
                  && array.structureTier > 0
                  && array.redstoneMode.allows(level.hasNeighborSignal(check))) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   private static void recordOutputs(ServerPlayer owner, List<ItemStack> outputs) {
      if (owner != null) {
         for (ItemStack out : outputs) {
            XuanhuanLoreIntegration.recordMade(owner, out.getItem(), out.getCount());
         }
      }
   }

   private static void consumeBrushDurabilityIfApplicable(ServerLevel level, BlockPos pos, ServerPlayer owner) {
      if (owner == null || !owner.hasEffect(XuanhuanEarth.AUSPICIOUS)) {
         if (owner != null) {
            for (int i = 0; i < owner.getInventory().getContainerSize(); i++) {
               ItemStack s = owner.getInventory().getItem(i);
               if (s.is(XuanhuanEarth.TALISMAN_BRUSH.get())) {
                  s.hurtAndBreak(1, owner, EquipmentSlot.MAINHAND);
                  return;
               }
            }
         }

         for (Direction dir : Direction.values()) {
            if (level.getBlockEntity(pos.relative(dir)) instanceof Container adj) {
               for (int ix = 0; ix < adj.getContainerSize(); ix++) {
                  ItemStack s = adj.getItem(ix);
                  if (s.is(XuanhuanEarth.TALISMAN_BRUSH.get())) {
                     int nextDmg = s.getDamageValue() + 1;
                     if (nextDmg >= s.getMaxDamage()) {
                        adj.setItem(ix, ItemStack.EMPTY);
                     } else {
                        s.setDamageValue(nextDmg);
                     }

                     adj.setChanged();
                     return;
                  }
               }
            }
         }
      }
   }

   private static boolean hasNearbyAlchemyArray(Level level, BlockPos pos) {
      for (int dx = -8; dx <= 8; dx++) {
         for (int dz = -8; dz <= 8; dz++) {
            for (int dy = -3; dy <= 3; dy++) {
               BlockPos check = pos.offset(dx, dy, dz);
               if (level.isLoaded(check)
                  && level.getBlockEntity(check) instanceof XuanhuanMachineBlockEntity array
                  && array.kind() == XuanhuanMachineBlock.Kind.SPIRIT_ARRAY_CORE
                  && array.structureTier > 0
                  && array.redstoneMode.allows(level.hasNeighborSignal(check))
                  && array.arrayMode == XuanhuanMachineBlockEntity.ArrayMode.ALCHEMY
                  && array.storedAeu >= XuanhuanMachineBlockEntity.ArrayMode.ALCHEMY.aeuPerTick()) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   private void tickArrayModeEffects(Level level, BlockPos pos) {
      if (level instanceof ServerLevel serverLevel) {
         ServerPlayer owner = this.findNearbyOwner(level);
         double arraySpeed = owner == null ? 1.0 : TechniqueBonusPolicy.arraySpeedMultiplier(owner);
         if (this.arrayMode == XuanhuanMachineBlockEntity.ArrayMode.GATHER) {
            int effectiveRadius = Math.max(4, Math.min(18, this.arrayRadius + this.radiusBonus));
            if (level.getGameTime() % 20L == 0L) {
               ArcanaChunkField.restoreDepletion(level, pos, 0.45 * arraySpeed);
               AABB manaArea = new AABB(pos).inflate(effectiveRadius);

               for (ServerPlayer player : serverLevel.getEntitiesOfClass(ServerPlayer.class, manaArea)) {
                  if (!(player.distanceToSqr(Vec3.atCenterOf(pos)) > (double)effectiveRadius * effectiveRadius)) {
                     double before = ArcanaPower.getCurrentMana(player);
                     if (before < ArcanaPower.getMaxMana(player)) {
                        ArcanaPower.setCurrentMana(player, before + 1.8 * arraySpeed);
                     }

                     ArcanaPower.data(player).putLong("earth_arcana.spirit_array_aura_until", level.getGameTime() + 25L);
                  }
               }
            }

            if (level.getGameTime() % 40L == 0L) {
               Vec3 center = Vec3.atCenterOf(pos);
               serverLevel.sendParticles(XuanhuanParticles.QI_RING.get(), center.x, center.y + 0.15, center.z, 1, 0.0, 0.0, 0.0, 0.0);
               double[][] corners = new double[][]{{-0.7, -0.7}, {-0.7, 0.7}, {0.7, -0.7}, {0.7, 0.7}};

               for (double[] corner : corners) {
                  serverLevel.sendParticles(
                     XuanhuanParticles.QI_MOTE.get(), center.x + corner[0], center.y + 0.35, center.z + corner[1], 1, 0.03, 0.08, 0.03, 0.015
                  );
               }
            }
         } else {
            if (this.storedAeu < this.arrayMode.aeuPerTick()) {
               ItemStack primary = this.items.get(0);
               if (primary.is(XuanhuanEarth.SPIRIT_STONE_CORE.get()) || primary.is(XuanhuanEarth.SPIRIT_STONE.get())) {
                  SpiritStoneComponent comp = SpiritStoneComponent.read(primary);
                  double pull = Math.min(comp.chargeAeu(), 10.0);
                  if (pull > 0.0) {
                     primary.set(
                        XuanhuanEarth.SPIRIT_STONE_CHARGE.get(),
                        primary.is(XuanhuanEarth.SPIRIT_STONE_CORE.get())
                           ? comp.withCoreState(comp.chargeAeu() - pull, 480.0, pos)
                           : comp.withCharge(comp.chargeAeu() - pull)
                     );
                     this.storedAeu = Math.min(480.0, this.storedAeu + pull);
                     this.setChanged();
                  }
               }
            }

            if (!(this.storedAeu < this.arrayMode.aeuPerTick())) {
               this.storedAeu = Math.max(0.0, this.storedAeu - this.arrayMode.aeuPerTick());
               this.setChanged();
               int effectiveRadiusx = Math.max(4, Math.min(18, this.arrayRadius + this.radiusBonus));
               if (level.getGameTime() % 20L == 0L) {
                  switch (this.arrayMode) {
                     case GUARD:
                        AABB box = new AABB(pos).inflate(effectiveRadiusx);

                        for (LivingEntity entity : serverLevel.getEntitiesOfClass(LivingEntity.class, box, e -> e instanceof Enemy)) {
                           entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1, true, false, true));
                        }
                        break;
                     case SEAL:
                        AABB sealBox = new AABB(pos).inflate(Math.min(6, effectiveRadiusx));

                        for (LivingEntity entity : serverLevel.getEntitiesOfClass(LivingEntity.class, sealBox, e -> e instanceof Enemy)) {
                           entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 4, true, false, true));
                        }
                  }
               }
            }
         }
      }
   }

   public XuanhuanMachineBlock.Kind kind() {
      return this.getBlockState().getBlock() instanceof XuanhuanMachineBlock block ? block.kind() : XuanhuanMachineBlock.Kind.ALCHEMY_FURNACE;
   }

   public ContainerData data() {
      return this.data;
   }

   public void setRedstoneMode(XuanhuanMachineBlockEntity.RedstoneMode mode) {
      if (this.redstoneMode != mode) {
         this.redstoneMode = mode;
         this.setChanged();
      }
   }

   public XuanhuanMachineBlockEntity.FireMode fireMode() {
      return this.fireMode;
   }

   public void setFireMode(XuanhuanMachineBlockEntity.FireMode next) {
      if (this.fireMode != next) {
         this.fireMode = next;
         this.temperature = computeTemperature(this.fieldValue, this.fireMode);
         this.setChanged();
      }
   }

   public XuanhuanMachineBlockEntity.FireMode cycleFireMode() {
      XuanhuanMachineBlockEntity.FireMode next = this.fireMode.next();
      this.setFireMode(next);
      return next;
   }

   public int temperature() {
      return this.temperature;
   }

   public int targetTempK() {
      return this.targetTempK;
   }

   public int energySourceMode() {
      return this.energySourceMode;
   }

   public XuanhuanMachineBlockEntity.ArrayMode arrayMode() {
      return this.arrayMode;
   }

   public XuanhuanMachineBlockEntity.ArrayMode cycleArrayMode() {
      this.arrayMode = this.arrayMode.next();
      this.setChanged();
      return this.arrayMode;
   }

   public void setArrayRadius(int nextRadius) {
      this.arrayRadius = Math.max(4, Math.min(16, nextRadius));
      this.setChanged();
   }

   public void setRadiusBonus(int bonus) {
      this.radiusBonus = Math.max(0, Math.min(2, bonus));
      this.setChanged();
   }

   public void addStoredAeu(double delta) {
      if (Double.isFinite(delta) && delta > 0.0) {
         this.storedAeu = Math.max(0.0, Math.min(480.0, this.storedAeu + delta));
         this.setChanged();
      }
   }

   public double storedAeu() {
      return this.storedAeu;
   }

   public int arrayFieldBonus(boolean formal, boolean onAcupoint) {
      if (this.level != null
         && this.redstoneMode.allows(this.level.hasNeighborSignal(this.worldPosition))
         && (this.arrayMode == XuanhuanMachineBlockEntity.ArrayMode.GATHER || !(this.storedAeu < this.arrayMode.aeuPerTick()))) {
         if (!formal) {
            return 12;
         } else {
            int base = this.arrayMode.fieldBonus();
            if (this.arrayMode == XuanhuanMachineBlockEntity.ArrayMode.GATHER && onAcupoint) {
               base += 4;
            }

            return Math.min(36, base);
         }
      } else {
         return 0;
      }
   }

   @Override
   public int getContainerSize() {
      return 5;
   }

   @Override
   public boolean canPlaceItem(int slot, ItemStack stack) {
      return slot >= 0 && slot <= 1 && XuanhuanMachineBlock.acceptsInput(this.kind(), slot, stack);
   }

   @Override
   protected Component getDefaultName() {
      return Component.translatable(this.kind().displayNameKey());
   }

   @Override
   protected NonNullList<ItemStack> getItems() {
      return this.items;
   }

   @Override
   protected void setItems(NonNullList<ItemStack> items) {
      this.items = items;
   }

   @Override
   protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
      return new XuanhuanMachineMenu(containerId, inventory, this, this.data);
   }

   @Override
   protected void loadAdditional(ValueInput input) {
      super.loadAdditional(input);
      this.items = NonNullList.withSize(5, ItemStack.EMPTY);
      ContainerHelper.loadAllItems(input, this.items);
      if (input.getIntOr("InventoryVersion", 0) < 2) {
         ItemStack oldOutput0 = this.items.get(1);
         ItemStack oldOutput1 = this.items.get(2);
         ItemStack oldOutput2 = this.items.get(3);
         this.items.set(1, ItemStack.EMPTY);
         this.items.set(2, oldOutput0);
         this.items.set(3, oldOutput1);
         this.items.set(4, oldOutput2);
      }

      this.progress = input.getIntOr("Progress", 0);
      this.redstoneMode = XuanhuanMachineBlockEntity.RedstoneMode.byId(input.getIntOr("RedstoneMode", 0));
      this.fireMode = XuanhuanMachineBlockEntity.FireMode.byId(input.getIntOr("FireMode", XuanhuanMachineBlockEntity.FireMode.MEDIUM.id));
      this.temperature = Math.max(300, Math.min(1200, input.getIntOr("Temperature", 300)));
      this.targetTempK = Math.max(0, input.getIntOr("TargetTempK", 0));
      this.energySourceMode = Math.max(0, Math.min(2, input.getIntOr("EnergySourceMode", 0)));
      this.arrayMode = XuanhuanMachineBlockEntity.ArrayMode.byId(input.getIntOr("ArrayMode", XuanhuanMachineBlockEntity.ArrayMode.GATHER.id));
      this.storedAeu = Math.max(0.0, Math.min(480.0, input.getDoubleOr("StoredAeu", 0.0)));
      this.arrayRadius = Math.max(4, Math.min(16, input.getIntOr("ArrayRadius", 8)));
      this.radiusBonus = Math.max(0, Math.min(2, input.getIntOr("RadiusBonus", 0)));
   }

   @Override
   protected void saveAdditional(ValueOutput output) {
      super.saveAdditional(output);
      ContainerHelper.saveAllItems(output, this.items);
      output.putInt("Progress", this.progress);
      output.putInt("RedstoneMode", this.redstoneMode.id);
      output.putInt("FireMode", this.fireMode.id);
      output.putInt("Temperature", this.temperature);
      output.putInt("TargetTempK", this.targetTempK);
      output.putInt("EnergySourceMode", this.energySourceMode);
      output.putInt("ArrayMode", this.arrayMode.id);
      output.putDouble("StoredAeu", this.storedAeu);
      output.putInt("ArrayRadius", this.arrayRadius);
      output.putInt("RadiusBonus", this.radiusBonus);
      output.putInt("InventoryVersion", 2);
   }

   private boolean canFitOutputs(List<ItemStack> outputs) {
      NonNullList<ItemStack> simulated = NonNullList.withSize(3, ItemStack.EMPTY);

      for (int i = 0; i < 3; i++) {
         simulated.set(i, this.items.get(2 + i).copy());
      }

      for (ItemStack output : outputs) {
         if (!fitInto(simulated, output.copy(), 0, simulated.size())) {
            return false;
         }
      }

      return true;
   }

   private void insertOutputs(List<ItemStack> outputs) {
      for (ItemStack output : outputs) {
         fitInto(this.items, output.copy(), 2, 5);
      }
   }

   private List<ItemStack> stampOutputs(Level level, BlockPos pos, ArcanaChunkField.Reading reading, List<ItemStack> outputs, ServerPlayer owner) {
      List<ItemStack> stamped = new ArrayList<>(outputs.size());

      for (ItemStack output : outputs) {
         ItemStack copy = output.copy();
         if (copy.is(XuanhuanEarth.BASIC_TALISMAN.get())
            || copy.is(XuanhuanEarth.FIRE_TALISMAN.get())
            || copy.is(XuanhuanEarth.WIND_TALISMAN.get())
            || copy.is(XuanhuanEarth.SEAL_TALISMAN.get())) {
            int field = Math.max(0, Math.min(100, reading.value()));
            double fieldBonus = field < 50 ? 0.0 : 0.15 + (field - 50) / 50.0 * 0.2;
            double artBonus = owner == null ? 0.0 : TechniqueBonusPolicy.talismanExtraChargeBonus(owner);
            double initialCharge = 15.600000000000001 + 24.0 * fieldBonus + artBonus;
            copy.set(XuanhuanEarth.TALISMAN_CHARGE.get(), new TalismanComponent(initialCharge, 1));
         } else if (copy.is(XuanhuanEarth.SPIRIT_STONE.get())) {
            String sig = SpiritStoneComponent.computeSignature(level, pos, reading.mainSourceKey());
            copy.set(XuanhuanEarth.SPIRIT_STONE_CHARGE.get(), SpiritStoneComponent.EMPTY.withStoneState(40.0, 120.0, 1.0, sig));
         } else if (copy.is(XuanhuanEarth.JADE_SLIP.get())) {
            copy.set(XuanhuanEarth.JADE_COMPONENT.get(), JadeComponent.EMPTY.withCharge(24.0, 1.0));
         } else if ((copy.has(XuanhuanEarth.PILL_COMPONENT.get()) || copy.getItem() instanceof XuanhuanPillItem || copy.getItem() instanceof QiRecoveryPillItem)
            && !copy.is(XuanhuanEarth.FAILED_PILL.get())) {
            String slug = BuiltInRegistries.ITEM.getKey(copy.getItem()).getPath();
            double quality = Math.max(0.45, Math.min(0.96, 0.45 + reading.value() / 200.0));
            int alchemyLevel = owner == null ? 0 : ArcanaPower.getFocusLevel(owner, CultivationFocus.ALCHEMY_ART);
            if (alchemyLevel > 0 && this.targetTempK > 0 && Math.abs(this.temperature - this.targetTempK) <= 60) {
               quality = Math.min(1.0, quality + 0.08 + Math.min(10, alchemyLevel) * 0.012);
            }

            PillComponent raw = PillComponent.fromQuality(slug, quality, Long.toHexString(level.getGameTime()));
            PillComponent.PillGrade capped = XuanhuanLoreIntegration.capMachinePillGrade(this, copy.getItem(), raw.grade());
            if (owner != null && level.getRandom().nextDouble() < TechniqueBonusPolicy.alchemyGradeUpgradeChance(owner)) {
               capped = upgradePillGrade(capped);
               capped = XuanhuanLoreIntegration.capMachinePillGrade(this, copy.getItem(), capped);
            }

            copy.set(XuanhuanEarth.PILL_COMPONENT.get(), raw.withGrade(capped));
         }

         stamped.add(copy);
      }

      return stamped;
   }

   private static PillComponent.PillGrade upgradePillGrade(PillComponent.PillGrade grade) {
      int next = Math.min(PillComponent.PillGrade.HEIRLOOM.ordinal(), grade.ordinal() + 1);
      return PillComponent.PillGrade.values()[next];
   }

   private static boolean fitInto(NonNullList<ItemStack> stacks, ItemStack output, int start, int end) {
      for (int i = start; i < end && !output.isEmpty(); i++) {
         ItemStack existing = stacks.get(i);
         if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, output)) {
            int move = Math.min(output.getCount(), existing.getMaxStackSize() - existing.getCount());
            if (move > 0) {
               existing.grow(move);
               output.shrink(move);
            }
         }
      }

      for (int ix = start; ix < end && !output.isEmpty(); ix++) {
         if (stacks.get(ix).isEmpty()) {
            int move = Math.min(output.getCount(), output.getMaxStackSize());
            stacks.set(ix, output.copyWithCount(move));
            output.shrink(move);
         }
      }

      return output.isEmpty();
   }

   private void finishTick(Level level, BlockPos pos, BlockState state, boolean changed) {
      BlockState nextState = state;
      if (state.hasProperty(XuanhuanMachineBlock.ACTIVE) && state.getValue(XuanhuanMachineBlock.ACTIVE) != this.active) {
         nextState = state.setValue(XuanhuanMachineBlock.ACTIVE, this.active);
      }

      boolean formed = this.structureTier > 0;
      if (state.hasProperty(XuanhuanMachineBlock.FORMED) && state.getValue(XuanhuanMachineBlock.FORMED) != formed) {
         nextState = nextState.setValue(XuanhuanMachineBlock.FORMED, formed);
      }

      if (nextState != state) {
         level.setBlock(pos, nextState, 2);
         changed = true;
      }

      if (changed) {
         this.setChanged();
      }
   }

   private int machineProcessTime() {
      int base = XuanhuanMachineBlock.findRecipe(this.kind(), this.items.get(0), this.items.get(1)).map(XuanhuanMachineBlock.Recipe::processTicks).orElse(100);
      int structured = this.structureTier > 0 ? Math.max(40, base * 3 / 4) : base;
      ServerPlayer owner = this.level == null ? null : this.findNearbyOwner(this.level);

      double multiplier = switch (this.kind()) {
         case ALCHEMY_FURNACE -> owner == null ? 1.0 : TechniqueBonusPolicy.alchemySpeedMultiplier(owner);
         case TALISMAN_TABLE -> 1.0;
         case SPIRIT_ARRAY_CORE -> owner == null ? 1.0 : TechniqueBonusPolicy.arraySpeedMultiplier(owner);
      };
      return Math.max(20, (int)Math.ceil(structured / multiplier));
   }

   private int effectiveMinField(XuanhuanMachineBlock.Recipe recipe) {
      return effectiveMinField(this.kind(), recipe.minField(), this.structureTier);
   }

   public static int effectiveMinField(XuanhuanMachineBlock.Kind kind, int base, int structureTier) {
      return kind == XuanhuanMachineBlock.Kind.SPIRIT_ARRAY_CORE && structureTier > 0 ? Math.max(1, base - 12) : base;
   }

   private void consumeInput(int slot, int count) {
      ItemStack stack = this.items.get(slot);
      if (stack.is(Items.MILK_BUCKET) && count == 1 && stack.getCount() == 1) {
         this.items.set(slot, new ItemStack(Items.BUCKET));
      } else {
         stack.shrink(count);
         if (stack.isEmpty()) {
            this.items.set(slot, ItemStack.EMPTY);
         }
      }
   }

   private void emitWorkingEffects(Level level, BlockPos pos) {
      if (level instanceof ServerLevel serverLevel && level.getGameTime() % 12L == 0L) {
         Vec3 center = Vec3.atCenterOf(pos);
         switch (this.kind()) {
            case ALCHEMY_FURNACE:
               XuanhuanEffects.smokePlume(serverLevel, center.add(0.0, 1.02, 0.0), true, 1);
               break;
            case TALISMAN_TABLE:
               serverLevel.sendParticles(XuanhuanParticles.QI_MOTE.get(), center.x, center.y + 1.02, center.z, 1, 0.2, 0.08, 0.2, 0.005);
               if (level.getGameTime() % 36L == 0L) {
                  XuanhuanEffects.runeCluster(serverLevel, center, 1, 0.6, false);
               }
               break;
            case SPIRIT_ARRAY_CORE:
               XuanhuanEffects.qiRise(serverLevel, center, 0.55, 2, 0.012);
               if (level.getGameTime() % 48L == 0L) {
                  XuanhuanEffects.groundRing(serverLevel, center, 1.0F);
               }
         }
      }
   }

   private void emitCompletionEffects(Level level, BlockPos pos) {
      if (level instanceof ServerLevel serverLevel) {
         switch (this.kind()) {
            case ALCHEMY_FURNACE:
               XuanhuanEffects.smokePlume(serverLevel, Vec3.atCenterOf(pos).add(0.0, 1.05, 0.0), true, 8);
               serverLevel.sendParticles(XuanhuanParticles.EMBER_SPARK.get(), pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 6, 0.28, 0.18, 0.28, 0.02);
               serverLevel.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.7F, 0.85F);
               break;
            case TALISMAN_TABLE:
               XuanhuanEffects.talismanActivation(serverLevel, Vec3.atCenterOf(pos));
               serverLevel.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 0.7F, 1.15F);
               break;
            case SPIRIT_ARRAY_CORE:
               Vec3 center = Vec3.atCenterOf(pos);
               XuanhuanEffects.groundRing(serverLevel, center, 1.6F);
               XuanhuanEffects.qiRise(serverLevel, center, 0.85, 12, 0.03);
               XuanhuanEffects.sparkBurst(serverLevel, center.add(0.0, 0.8, 0.0), 10, 0.08);
               serverLevel.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.8F, 1.1F);
         }
      }
   }

   public static enum ArrayMode {
      GATHER(0, "gather", 28, 0.05),
      CHARGE(1, "charge", 18, 0.1),
      GUARD(2, "guard", 12, 0.08),
      ALCHEMY(3, "alchemy", 10, 0.06),
      SEAL(4, "seal", 6, 0.12);

      final int id;
      private final String modeId;
      private final int fieldBonus;
      private final double aeuPerTick;

      private ArrayMode(int id, String modeId, int fieldBonus, double aeuPerTick) {
         this.id = id;
         this.modeId = modeId;
         this.fieldBonus = fieldBonus;
         this.aeuPerTick = aeuPerTick;
      }

      public int fieldBonus() {
         return this.fieldBonus;
      }

      public double aeuPerTick() {
         return this.aeuPerTick;
      }

      public String labelKey() {
         return "array_mode.earth_xuanxue." + this.modeId;
      }

      public XuanhuanMachineBlockEntity.ArrayMode next() {
         return values()[(this.ordinal() + 1) % values().length];
      }

      public static XuanhuanMachineBlockEntity.ArrayMode byId(int id) {
         for (XuanhuanMachineBlockEntity.ArrayMode m : values()) {
            if (m.id == id) {
               return m;
            }
         }

         return GATHER;
      }
   }

   public static enum FireMode {
      GENTLE(0, "gentle", 0.7),
      MEDIUM(1, "medium", 0.85),
      FIERCE(2, "fierce", 1.0);

      final int id;
      private final String nameId;
      private final double factor;

      private FireMode(int id, String nameId, double factor) {
         this.id = id;
         this.nameId = nameId;
         this.factor = factor;
      }

      public double factor() {
         return this.factor;
      }

      public String labelKey() {
         return "fire_mode.earth_xuanxue." + this.nameId;
      }

      public XuanhuanMachineBlockEntity.FireMode next() {
         return values()[(this.ordinal() + 1) % values().length];
      }

      public static XuanhuanMachineBlockEntity.FireMode byId(int id) {
         for (XuanhuanMachineBlockEntity.FireMode m : values()) {
            if (m.id == id) {
               return m;
            }
         }

         return MEDIUM;
      }
   }

   public static enum ProcessState {
      MISSING_INPUT(0),
      INVALID_COMBINATION(1),
      FIELD_LOW(2),
      OUTPUT_FULL(3),
      REDSTONE_PAUSED(4),
      RUNNING(5),
      LORE_LOCKED(6);

      private final int id;

      private ProcessState(int id) {
         this.id = id;
      }

      public static XuanhuanMachineBlockEntity.ProcessState byId(int id) {
         for (XuanhuanMachineBlockEntity.ProcessState state : values()) {
            if (state.id == id) {
               return state;
            }
         }

         return MISSING_INPUT;
      }
   }

   public static enum RedstoneMode {
      ALWAYS(0, "screen.earth_xuanxue.redstone.always", "screen.earth_xuanxue.redstone.always.desc"),
      REQUIRE_SIGNAL(1, "screen.earth_xuanxue.redstone.require_signal", "screen.earth_xuanxue.redstone.require_signal.desc"),
      REQUIRE_NO_SIGNAL(2, "screen.earth_xuanxue.redstone.require_no_signal", "screen.earth_xuanxue.redstone.require_no_signal.desc");

      final int id;
      private final String labelKey;
      private final String descriptionKey;

      private RedstoneMode(int id, String labelKey, String descriptionKey) {
         this.id = id;
         this.labelKey = labelKey;
         this.descriptionKey = descriptionKey;
      }

      public static XuanhuanMachineBlockEntity.RedstoneMode byId(int id) {
         for (XuanhuanMachineBlockEntity.RedstoneMode mode : values()) {
            if (mode.id == id) {
               return mode;
            }
         }

         return ALWAYS;
      }

      public boolean allows(boolean powered) {
         return switch (this) {
            case ALWAYS -> true;
            case REQUIRE_SIGNAL -> powered;
            case REQUIRE_NO_SIGNAL -> !powered;
         };
      }

      public String labelKey() {
         return this.labelKey;
      }

      public String descriptionKey() {
         return this.descriptionKey;
      }
   }
}
