package com.xxsx.earth.xuanxue;

import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.anti_ad.mc.ipn.api.IPNPlayerSideOnly;

@IPNPlayerSideOnly
public class XuanhuanMachineMenu extends AbstractContainerMenu {
   public static final int BUTTON_REDSTONE_ALWAYS = 0;
   public static final int BUTTON_REDSTONE_REQUIRE_SIGNAL = 1;
   public static final int BUTTON_REDSTONE_REQUIRE_NO_SIGNAL = 2;
   public static final int BUTTON_CYCLE_FIRE = 3;
   public static final int BUTTON_CYCLE_ARRAY_MODE = 4;
   private static final int PLAYER_INV_START = 5;
   private static final int PLAYER_INV_END = 32;
   private static final int HOTBAR_END = 41;
   private final Container container;
   private final ContainerData data;
   private final BlockPos pos;
   private final XuanhuanMachineBlock.Kind kind;

   public XuanhuanMachineMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
      this(containerId, inventory, buf.readBlockPos());
   }

   private XuanhuanMachineMenu(int containerId, Inventory inventory, BlockPos pos) {
      this(containerId, inventory, new SimpleContainer(5), new SimpleContainerData(13), pos, kindFromClientLevel(inventory, pos));
   }

   public XuanhuanMachineMenu(int containerId, Inventory inventory, XuanhuanMachineBlockEntity machine, ContainerData data) {
      this(containerId, inventory, machine, data, machine.getBlockPos(), machine.kind());
   }

   private XuanhuanMachineMenu(int containerId, Inventory inventory, Container container, ContainerData data, BlockPos pos, XuanhuanMachineBlock.Kind kind) {
      super(XuanhuanEarth.XUANHUAN_MACHINE_MENU.get(), containerId);
      checkContainerSize(container, 5);
      checkContainerDataCount(data, 13);
      this.container = container;
      this.data = data;
      this.pos = pos;
      this.kind = kind;
      this.container.startOpen(inventory.player);
      XuanhuanMachineMenu.MachineLayout layout = layoutFor(kind);
      this.addSlot(new Slot(container, 0, layout.primaryX, layout.primaryY) {
         {
            Objects.requireNonNull(XuanhuanMachineMenu.this);
         }

         @Override
         public boolean mayPlace(ItemStack stack) {
            return XuanhuanMachineBlock.acceptsInput(XuanhuanMachineMenu.this.kind, 0, stack);
         }
      });
      this.addSlot(new Slot(container, 1, layout.catalystX, layout.catalystY) {
         {
            Objects.requireNonNull(XuanhuanMachineMenu.this);
         }

         @Override
         public boolean mayPlace(ItemStack stack) {
            return XuanhuanMachineBlock.acceptsInput(XuanhuanMachineMenu.this.kind, 1, stack);
         }
      });
      this.addSlot(new XuanhuanMachineMenu.OutputSlot(container, 2, layout.output0X, layout.output0Y));
      this.addSlot(new XuanhuanMachineMenu.OutputSlot(container, 3, layout.output1X, layout.output1Y));
      this.addSlot(new XuanhuanMachineMenu.OutputSlot(container, 4, layout.output2X, layout.output2Y));
      this.addStandardInventorySlots(inventory, 8, 84);
      this.addDataSlots(data);
   }

   @Override
   public boolean clickMenuButton(Player player, int id) {
      if (this.container instanceof XuanhuanMachineBlockEntity machine) {
         if (id >= 0 && id <= 2) {
            machine.setRedstoneMode(XuanhuanMachineBlockEntity.RedstoneMode.byId(id));
            return true;
         }

         if (id == 3 && machine.kind() == XuanhuanMachineBlock.Kind.ALCHEMY_FURNACE) {
            machine.cycleFireMode();
            return true;
         }

         if (id == 4
            && machine.kind() == XuanhuanMachineBlock.Kind.SPIRIT_ARRAY_CORE
            && (!(player instanceof ServerPlayer serverPlayer) || XuanhuanLoreIntegration.knowsArrayFunctions(serverPlayer))) {
            machine.cycleArrayMode();
            return true;
         }
      }

      return super.clickMenuButton(player, id);
   }

   @Override
   public ItemStack quickMoveStack(Player player, int index) {
      Slot slot = this.slots.get(index);
      if (slot != null && slot.hasItem()) {
         ItemStack stack = slot.getItem();
         ItemStack moved = stack.copy();
         boolean outputSlot = index >= 2 && index < 5;
         if (index < 5) {
            if (!this.moveItemStackTo(stack, 5, 41, true)) {
               return ItemStack.EMPTY;
            }
         } else if (XuanhuanMachineBlock.acceptsInput(this.kind, 0, stack)) {
            boolean movedInput = this.moveItemStackTo(stack, 0, 1, false);
            if (!movedInput && XuanhuanMachineBlock.acceptsInput(this.kind, 1, stack)) {
               movedInput = this.moveItemStackTo(stack, 1, 2, false);
            }

            if (!movedInput) {
               return ItemStack.EMPTY;
            }
         } else if (XuanhuanMachineBlock.acceptsInput(this.kind, 1, stack)) {
            if (!this.moveItemStackTo(stack, 1, 2, false)) {
               return ItemStack.EMPTY;
            }
         } else if (index < 32) {
            if (!this.moveItemStackTo(stack, 32, 41, false)) {
               return ItemStack.EMPTY;
            }
         } else if (!this.moveItemStackTo(stack, 5, 32, false)) {
            return ItemStack.EMPTY;
         }

         if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
         } else {
            slot.setChanged();
         }

         if (outputSlot && player instanceof ServerPlayer serverPlayer) {
            XuanhuanJourney.complete(serverPlayer, XuanhuanJourney.Milestone.FACILITY_OUTPUT);
         }

         return moved;
      } else {
         return ItemStack.EMPTY;
      }
   }

   @Override
   public boolean stillValid(Player player) {
      return this.container.stillValid(player);
   }

   @Override
   public void removed(Player player) {
      super.removed(player);
      this.container.stopOpen(player);
   }

   public XuanhuanMachineBlock.Kind kind() {
      return this.kind;
   }

   public BlockPos pos() {
      return this.pos;
   }

   public int progress() {
      return this.data.get(0);
   }

   public int maxProgress() {
      return Math.max(1, this.data.get(1));
   }

   public XuanhuanMachineBlockEntity.RedstoneMode redstoneMode() {
      return XuanhuanMachineBlockEntity.RedstoneMode.byId(this.data.get(2));
   }

   public boolean active() {
      return this.data.get(3) != 0;
   }

   public int fieldValue() {
      return this.data.get(4);
   }

   public int fieldDepletion() {
      return this.data.get(5);
   }

   public int structureTier() {
      return this.data.get(6);
   }

   public XuanhuanMachineBlockEntity.ProcessState processState() {
      return XuanhuanMachineBlockEntity.ProcessState.byId(this.data.get(7));
   }

   public XuanhuanMachineBlockEntity.FireMode fireMode() {
      return XuanhuanMachineBlockEntity.FireMode.byId(this.data.get(8));
   }

   public int temperature() {
      return Math.max(300, this.data.get(9));
   }

   public int energySourceMode() {
      return Math.max(0, Math.min(2, this.data.get(11)));
   }

   public int targetTempK() {
      return Math.max(0, this.data.get(12));
   }

   public XuanhuanMachineBlockEntity.ArrayMode arrayMode() {
      return XuanhuanMachineBlockEntity.ArrayMode.byId(this.data.get(10));
   }

   public static XuanhuanMachineMenu.MachineLayout layoutFor(XuanhuanMachineBlock.Kind kind) {
      return switch (kind) {
         case ALCHEMY_FURNACE -> new XuanhuanMachineMenu.MachineLayout(42, 25, 42, 47, 116, 25, 138, 25, 127, 47);
         case TALISMAN_TABLE -> new XuanhuanMachineMenu.MachineLayout(35, 36, 59, 36, 120, 36, 142, 36, 131, 57);
         case SPIRIT_ARRAY_CORE -> new XuanhuanMachineMenu.MachineLayout(29, 36, 53, 36, 114, 25, 136, 25, 125, 47);
      };
   }

   private static XuanhuanMachineBlock.Kind kindFromClientLevel(Inventory inventory, BlockPos pos) {
      return inventory.player.level().getBlockState(pos).getBlock() instanceof XuanhuanMachineBlock block
         ? block.kind()
         : XuanhuanMachineBlock.Kind.ALCHEMY_FURNACE;
   }

   public record MachineLayout(
      int primaryX, int primaryY, int catalystX, int catalystY, int output0X, int output0Y, int output1X, int output1Y, int output2X, int output2Y
   ) {
   }

   private static class OutputSlot extends Slot {
      OutputSlot(Container container, int slot, int x, int y) {
         super(container, slot, x, y);
      }

      @Override
      public boolean mayPlace(ItemStack stack) {
         return false;
      }

      @Override
      public void onTake(Player player, ItemStack carried) {
         super.onTake(player, carried);
         if (!carried.isEmpty() && player instanceof ServerPlayer serverPlayer) {
            XuanhuanJourney.complete(serverPlayer, XuanhuanJourney.Milestone.FACILITY_OUTPUT);
         }
      }
   }
}
