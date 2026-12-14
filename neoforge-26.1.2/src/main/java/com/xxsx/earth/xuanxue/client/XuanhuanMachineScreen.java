package com.xxsx.earth.xuanxue.client;

import com.xxsx.earth.xuanxue.XuanhuanEarth;
import com.xxsx.earth.xuanxue.XuanhuanMachineBlock;
import com.xxsx.earth.xuanxue.XuanhuanMachineBlockEntity;
import com.xxsx.earth.xuanxue.XuanhuanMachineMenu;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import java.util.ArrayList;
import net.minecraft.ChatFormatting;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.anti_ad.mc.ipn.api.IPNPlayerSideOnly;

@IPNPlayerSideOnly
public class XuanhuanMachineScreen extends AbstractContainerScreen<XuanhuanMachineMenu> {
   private static final Identifier ALCHEMY_TEX = XuanhuanEarth.id("textures/gui/container/alchemy_furnace_gui.png");
   private static final Identifier TALISMAN_TEX = XuanhuanEarth.id("textures/gui/container/talisman_table_gui.png");
   private static final Identifier ARRAY_TEX = XuanhuanEarth.id("textures/gui/container/spirit_array_gui.png");
   private static final int ATLAS_SIZE = 256;
   private static final int VPLUS_WIDTH = 200;
   private static final int WARNING = -6411236;
   private static final int OK = -15047116;
   private static final int MUTED = -10857912;
   private static final int GUIDE_PER_PAGE = 5;
   private Button fireModeButton;
   private boolean showGuide;
   private int guidePage;
   private Button guidePrevBtn;
   private Button guideNextBtn;
   private ItemStack hoveredGuideStack = ItemStack.EMPTY;
   private XuanhuanMachineBlock.Recipe hoveredGuideRecipe;

   public XuanhuanMachineScreen(XuanhuanMachineMenu menu, Inventory inventory, Component title) {
      super(menu, inventory, title, 300, 166);
      this.titleLabelX = 8;
      this.titleLabelY = 6;
      this.inventoryLabelX = 8;
      this.inventoryLabelY = menu.kind() == XuanhuanMachineBlock.Kind.TALISMAN_TABLE ? 75 : 73;
   }

   @Override
   protected void init() {
      super.init();
      this.addRenderableWidget(Button.builder(Component.translatable("screen.earth_xuanxue.button.handbook"), button -> {
         this.onClose();
         XuanhuanEarthClient.openHandbook();
      }).bounds(this.leftPos + 136, this.topPos + 4, 34, 12).build());
      this.addRenderableWidget(Button.builder(Component.literal("?"), button -> {
         this.showGuide = !this.showGuide;
         this.guidePage = 0;
         this.updateGuideButtons();
      }).bounds(this.leftPos + 172, this.topPos + 4, 14, 12).build());
      this.guidePrevBtn = this.addRenderableWidget(Button.builder(Component.literal("<"), b -> {
         if (this.guidePage > 0) this.guidePage--;
         this.updateGuideButtons();
      }).bounds(this.leftPos + 206, this.topPos + 146, 20, 14).build());
      this.guideNextBtn = this.addRenderableWidget(Button.builder(Component.literal(">"), b -> {
         if (this.guidePage + 1 < this.totalGuidePages()) this.guidePage++;
         this.updateGuideButtons();
      }).bounds(this.leftPos + 274, this.topPos + 146, 20, 14).build());
      this.updateGuideButtons();
      switch (this.menu.kind()) {
         case ALCHEMY_FURNACE:
            this.fireModeButton = this.addRenderableWidget(
               Button.builder(this.fitted(Component.translatable(this.menu.fireMode().labelKey()), 20), b -> this.cycleFireMode())
                  .bounds(this.leftPos + 176, this.topPos + 25, 24, 16)
                  .build()
            );
            this.addRenderableWidget(
               Button.builder(Component.empty(), b -> this.cycleRedstoneMode()).bounds(this.leftPos + 179, this.topPos + 45, 16, 16).build()
            );
            break;
         case TALISMAN_TABLE:
            this.addRenderableWidget(
               Button.builder(Component.empty(), b -> this.cycleRedstoneMode()).bounds(this.leftPos + 179, this.topPos + 25, 16, 16).build()
            );
            break;
         case SPIRIT_ARRAY_CORE:
            this.addRenderableWidget(Button.builder(Component.empty(), b -> this.cycleArrayMode()).bounds(this.leftPos + 179, this.topPos + 45, 16, 16).build());
            this.addRenderableWidget(
               Button.builder(Component.empty(), b -> this.cycleRedstoneMode()).bounds(this.leftPos + 179, this.topPos + 65, 16, 16).build()
            );
      }

      if (this.fireModeButton != null) {
         this.fireModeButton.setMessage(this.fitted(Component.translatable(this.menu.fireMode().labelKey()), 20));
      }
   }

   private Identifier atlas() {
      return switch (this.menu.kind()) {
         case ALCHEMY_FURNACE -> ALCHEMY_TEX;
         case TALISMAN_TABLE -> TALISMAN_TEX;
         case SPIRIT_ARRAY_CORE -> ARRAY_TEX;
      };
   }

   private int titleInk() {
      return switch (this.menu.kind()) {
         case ALCHEMY_FURNACE -> -12963286;
         case TALISMAN_TABLE -> -12900324;
         case SPIRIT_ARRAY_CORE -> -14340550;
      };
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
      super.extractBackground(g, mouseX, mouseY, delta);
      int x = this.leftPos;
      int y = this.topPos;
      Identifier tex = this.atlas();
      g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 0.0F, 0.0F, 200, this.imageHeight, 256, 256);
      this.drawAuraTrack(g);
      int progress = Math.min(100, 100 * this.menu.progress() / Math.max(1, this.menu.maxProgress()));
      switch (this.menu.kind()) {
         case ALCHEMY_FURNACE:
            this.drawAlchemyMotif(g, tex, progress);
            break;
         case TALISMAN_TABLE:
            this.drawTalismanMotif(g, tex, progress);
            break;
         case SPIRIT_ARRAY_CORE:
            this.drawArrayMotif(g, tex, progress);
      }

      if (!this.showGuide) {
         this.drawInfoPanel(g);
      } else {
         g.fill(x + 202, y, x + 300, y + this.imageHeight, 0xFF3E352B);
         g.fill(x + 204, y + 2, x + 298, y + this.imageHeight - 2, 0xFF1D1B18);
         g.outline(x + 202, y, 98, this.imageHeight, 0xFF191512);
      }
      boolean ok = this.menu.processState() == XuanhuanMachineBlockEntity.ProcessState.RUNNING;
      int lampSrcX = ok ? 204 : 214;
      int lampSrcY = this.menu.kind() == XuanhuanMachineBlock.Kind.ALCHEMY_FURNACE ? 32 : 42;
      int lampDstY = this.menu.kind() == XuanhuanMachineBlock.Kind.TALISMAN_TABLE ? 63 : 62;
      g.blit(RenderPipelines.GUI_TEXTURED, tex, x + 9, y + lampDstY, (float)lampSrcX, (float)lampSrcY, 7, 7, 256, 256);
   }

   private void drawAuraTrack(GuiGraphicsExtractor g) {
      int tx = this.leftPos + (this.menu.kind() == XuanhuanMachineBlock.Kind.SPIRIT_ARRAY_CORE ? 66 : 58);
      int ty = this.topPos + 8;
      int tw = this.menu.kind() == XuanhuanMachineBlock.Kind.SPIRIT_ARRAY_CORE ? 62 : 70;
      int field = Math.max(0, Math.min(100, this.menu.fieldValue()));
      int fillW = Math.round((tw - 2) * (field / 100.0F));
      if (fillW > 0) {
         int color = field < 25 ? -3121088 : (field < 55 ? -2512820 : -12076933);
         g.fill(tx + 1, ty + 1, tx + 1 + fillW, ty + 5, color);
      }
   }

   private void drawAlchemyMotif(GuiGraphicsExtractor g, Identifier tex, int progress) {
      int x = this.leftPos;
      int y = this.topPos;
      if (progress > 0) {
         int h = Math.max(2, 14 * progress / 100);
         g.blit(RenderPipelines.GUI_TEXTURED, tex, x + 83, y + 36 + (14 - h), 204.0F, (float)(14 - h), 12, h, 256, 256);
         int aw = Math.max(1, 7 * progress / 100);
         g.blit(RenderPipelines.GUI_TEXTURED, tex, x + 107, y + 30, 204.0F, 20.0F, aw, 7, 256, 256);
      }
   }

   private void drawTalismanMotif(GuiGraphicsExtractor g, Identifier tex, int progress) {
      int x = this.leftPos;
      int y = this.topPos;
      if (progress > 0) {
         int h = Math.max(2, 26 * progress / 100);
         g.blit(RenderPipelines.GUI_TEXTURED, tex, x + 84, y + 31, 204.0F, 0.0F, 20, h, 256, 256);
         int aw = Math.max(1, 7 * progress / 100);
         g.blit(RenderPipelines.GUI_TEXTURED, tex, x + 110, y + 41, 204.0F, 30.0F, aw, 7, 256, 256);
      }
   }

   private void drawArrayMotif(GuiGraphicsExtractor g, Identifier tex, int progress) {
      int x = this.leftPos;
      int y = this.topPos;
      boolean jade = this.menu.structureTier() > 0;
      int lit = progress <= 0 ? 0 : Math.min(5, (progress + 19) / 20);
      if (lit >= 1) {
         g.blit(RenderPipelines.GUI_TEXTURED, tex, x + 87, y + 38, jade ? 218.0F : 204.0F, 0.0F, 9, 9, 256, 256);
      }

      int[][] corners = new int[][]{{76, 27}, {100, 27}, {76, 51}, {100, 51}};

      for (int i = 0; i < 4; i++) {
         if (lit >= i + 2) {
            g.blit(RenderPipelines.GUI_TEXTURED, tex, x + corners[i][0], y + corners[i][1], jade ? 218.0F : 204.0F, 14.0F, 7, 7, 256, 256);
         }
      }

      g.blit(RenderPipelines.GUI_TEXTURED, tex, x + 181, y + 27, jade ? 204.0F : 218.0F, 26.0F, 11, 11, 256, 256);
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
      super.extractRenderState(g, mouseX, mouseY, delta);
      this.drawSideTabIcons(g);
      this.drawControlLabels(g);
      this.drawStatusLine(g);
      this.hoveredGuideStack = ItemStack.EMPTY;
      this.hoveredGuideRecipe = null;
      if (this.showGuide) {
         this.drawRecipeGuide(g, mouseX, mouseY);
      }
      this.drawTooltips(g, mouseX, mouseY);
   }

   @Override
   protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
      int ink = this.titleInk();
      g.text(this.font, this.trimmedTitle(), this.titleLabelX, this.titleLabelY, ink, false);
      g.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, ink, false);
   }

   private void drawSideTabIcons(GuiGraphicsExtractor g) {
      Identifier tex = this.atlas();
      int x = this.leftPos;
      int y = this.topPos;

      int rsIdx = switch (this.menu.redstoneMode()) {
         case ALWAYS -> 0;
         case REQUIRE_SIGNAL -> 1;
         case REQUIRE_NO_SIGNAL -> 2;
      };
      int rsSrcX = 204 + rsIdx * 14;
      switch (this.menu.kind()) {
         case ALCHEMY_FURNACE:
            int fireIdx = switch (this.menu.fireMode()) {
               case GENTLE -> 0;
               case MEDIUM -> 1;
               case FIERCE -> 2;
            };
            g.blit(RenderPipelines.GUI_TEXTURED, tex, x + 181, y + 27, (float)(204 + fireIdx * 14), 62.0F, 12, 12, 256, 256);
            g.blit(RenderPipelines.GUI_TEXTURED, tex, x + 181, y + 47, (float)rsSrcX, 46.0F, 12, 12, 256, 256);
            break;
         case TALISMAN_TABLE:
            g.blit(RenderPipelines.GUI_TEXTURED, tex, x + 181, y + 27, (float)rsSrcX, 54.0F, 12, 12, 256, 256);
            break;
         case SPIRIT_ARRAY_CORE:
            boolean jade = this.menu.arrayMode() == XuanhuanMachineBlockEntity.ArrayMode.GATHER;
            g.blit(RenderPipelines.GUI_TEXTURED, tex, x + 183, y + 48, jade ? 218.0F : 204.0F, 0.0F, 9, 9, 256, 256);
            g.blit(RenderPipelines.GUI_TEXTURED, tex, x + 181, y + 67, (float)rsSrcX, 54.0F, 12, 12, 256, 256);
      }
   }

   private void drawControlLabels(GuiGraphicsExtractor g) {
      if (this.menu.kind() == XuanhuanMachineBlock.Kind.ALCHEMY_FURNACE) {
         g.text(this.font, this.fitted(Component.translatable(this.menu.fireMode().labelKey()), 20), this.leftPos + 178, this.topPos + 29, -917516, false);
      }
   }

   private void drawStatusLine(GuiGraphicsExtractor g) {
      Component status = this.statusComponent();

      int color = switch (this.menu.processState()) {
         case INVALID_COMBINATION, FIELD_LOW, OUTPUT_FULL, LORE_LOCKED -> -6411236;
         case RUNNING -> -15047116;
         case MISSING_INPUT, REDSTONE_PAUSED -> -10857912;
      };
      int sy = this.topPos + (this.menu.kind() == XuanhuanMachineBlock.Kind.TALISMAN_TABLE ? 63 : 62);
      g.text(this.font, this.fitted(status, 150), this.leftPos + 19, sy, color, false);
   }

   private void drawInfoPanel(GuiGraphicsExtractor g) {
      int x = this.leftPos + 204;
      int y = this.topPos + 18;
      int w = 90;
      int h = 144;
      g.fill(x, y, x + w, y + h, -535551717);
      g.outline(x, y, w, h, -9647222);
      g.text(this.font, this.fitted(Component.translatable(this.menu.kind().displayNameKey()), w - 10), x + 5, y + 5, -917516, false);

      List<Component> lines = switch (this.menu.kind()) {
         case ALCHEMY_FURNACE -> this.alchemyInfo();
         case TALISMAN_TABLE -> this.talismanInfo();
         case SPIRIT_ARRAY_CORE -> this.arrayInfo();
      };
      int lineY = y + 19;
      int lineIndex = 0;

      for (Component line : lines) {
         int lineColor = -4665153;
         if (this.menu.kind() == XuanhuanMachineBlock.Kind.ALCHEMY_FURNACE && lineIndex == 1) {
            int target = this.currentRecipe().map(XuanhuanMachineBlock.Recipe::targetTempK).orElse(700);
            lineColor = this.menu.temperature() < target - 100 ? -9126424 : (this.menu.temperature() > target + 150 ? -1538180 : -10038902);
         }

         for (FormattedCharSequence part : this.font.split(FormattedText.of(line.getString()), w - 10)) {
            if (lineY > y + h - 10) {
               return;
            }

            g.text(this.font, part, x + 5, lineY, lineColor, false);
            lineY += 10;
         }

         lineY += 2;
         lineIndex++;
      }
   }

   private List<Component> alchemyInfo() {
      int target = this.currentRecipe().map(XuanhuanMachineBlock.Recipe::targetTempK).orElse(700);
      int actual = this.menu.temperature();
      Component tag = actual < target - 100
         ? Component.translatable("screen.earth_xuanxue.furnace.temperature.low")
         : (
            actual > target + 150
               ? Component.translatable("screen.earth_xuanxue.furnace.temperature.high")
               : Component.translatable("screen.earth_xuanxue.furnace.temperature.good")
         );
      return List.of(
         Component.translatable("screen.earth_xuanxue.furnace.temperature", actual, target),
         tag,
         Component.translatable("screen.earth_xuanxue.furnace.energy"),
         Component.translatable("screen.earth_xuanxue.furnace.mode", Component.translatable(this.menu.fireMode().labelKey()))
      );
   }

   private List<Component> talismanInfo() {
      int field = Math.max(0, Math.min(100, this.menu.fieldValue()));
      int bonus = field < 50 ? 0 : 15 + (field - 50) * 20 / 50;
      return List.of(
         Component.translatable("screen.earth_xuanxue.talisman.energy"),
         Component.translatable("screen.earth_xuanxue.talisman.field", bonus),
         Component.translatable("screen.earth_xuanxue.machine.status_hint")
      );
   }

   private List<Component> arrayInfo() {
      boolean formed = this.menu.structureTier() > 0;
      Component structure = Component.translatable(formed ? "screen.earth_xuanxue.array.structure.formal" : "screen.earth_xuanxue.array.structure.portable");

      Component effect = switch (this.menu.arrayMode()) {
         case GATHER -> Component.translatable("screen.earth_xuanxue.array.effect.gather");
         case ALCHEMY -> Component.translatable("screen.earth_xuanxue.array.effect.alchemy");
         case GUARD, SEAL -> Component.translatable("screen.earth_xuanxue.array.effect.guard");
         case CHARGE -> Component.translatable("screen.earth_xuanxue.array.effect.charge");
      };
      return List.of(structure, Component.translatable("screen.earth_xuanxue.array.mode", Component.translatable(this.menu.arrayMode().labelKey())), effect);
   }

   private Component statusComponent() {
      Optional<XuanhuanMachineBlock.Recipe> recipe = this.currentRecipe();

      return switch (this.menu.processState()) {
         case INVALID_COMBINATION -> Component.translatable("screen.earth_xuanxue.machine.invalid");
         case FIELD_LOW -> (MutableComponent)recipe.<MutableComponent>map(
               value -> Component.translatable("screen.earth_xuanxue.machine.field_low", this.effectiveMinField(value))
            )
            .orElseGet(() -> Component.translatable("screen.earth_xuanxue.machine.field_low", 20));
         case OUTPUT_FULL -> Component.translatable("screen.earth_xuanxue.machine.output_full");
         case LORE_LOCKED -> Component.translatable("lore.earth_lore.fail.lore_locked");
         case RUNNING -> (MutableComponent)recipe.<MutableComponent>map(value -> Component.translatable(value.noteKey()))
            .orElseGet(() -> Component.translatable("screen.earth_xuanxue.machine.running"));
         case MISSING_INPUT -> Component.translatable("screen.earth_xuanxue.machine.idle");
         case REDSTONE_PAUSED -> Component.translatable("screen.earth_xuanxue.machine.redstone_paused");
      };
   }

   private Optional<XuanhuanMachineBlock.Recipe> currentRecipe() {
      return XuanhuanMachineBlock.findRecipe(this.menu.kind(), this.menu.getSlot(0).getItem(), this.menu.getSlot(1).getItem());
   }

   private List<XuanhuanMachineBlock.Recipe> guideRecipes() {
      return XuanhuanMachineBlock.recipesFor(this.menu.kind());
   }

   private int totalGuidePages() {
      return Math.max(1, (this.guideRecipes().size() + GUIDE_PER_PAGE - 1) / GUIDE_PER_PAGE);
   }

   private void updateGuideButtons() {
      if (this.guidePrevBtn == null || this.guideNextBtn == null) return;
      this.guidePrevBtn.visible = this.showGuide;
      this.guideNextBtn.visible = this.showGuide;
      this.guidePrevBtn.active = this.guidePage > 0;
      this.guideNextBtn.active = this.guidePage + 1 < this.totalGuidePages();
   }

   private void drawRecipeGuide(GuiGraphicsExtractor g, int mouseX, int mouseY) {
      int gx = this.leftPos + 204;
      int gy = this.topPos;
      g.text(this.font, Component.translatable("screen.earth_xuanxue.guide.title"), gx + 4, gy + 6, 0xFFEBD9B4, false);
      g.fill(gx + 2, gy + 17, gx + 92, gy + 18, 0xFF5A4E3C);

      List<XuanhuanMachineBlock.Recipe> recipes = this.guideRecipes();
      if (recipes.isEmpty()) {
         g.text(this.font, Component.translatable("screen.earth_xuanxue.guide.empty"), gx + 6, gy + 30, MUTED, false);
         return;
      }
      int cycle = (int) ((System.currentTimeMillis() / 1200L) & 0x7FFF);
      int start = this.guidePage * GUIDE_PER_PAGE;
      int end = Math.min(recipes.size(), start + GUIDE_PER_PAGE);
      for (int i = start; i < end; i++) {
         XuanhuanMachineBlock.Recipe r = recipes.get(i);
         int rowY = gy + 22 + (i - start) * 24;
         boolean rowHover = mouseX >= gx + 2 && mouseX < gx + 92 && mouseY >= rowY && mouseY < rowY + 22;
         g.fill(gx + 2, rowY, gx + 92, rowY + 22, rowHover ? 0xFF363026 : 0xFF26231D);
         if (rowHover) {
            this.hoveredGuideRecipe = r;
         }
         List<ItemStack> pStacks = r.primaryStacks();
         List<ItemStack> cStacks = r.catalystStacks();
         List<ItemStack> oStacks = r.outputStacks();
         ItemStack inA = pStacks.isEmpty() ? ItemStack.EMPTY : pStacks.get(cycle % pStacks.size());
         ItemStack inB = cStacks.isEmpty() ? ItemStack.EMPTY : cStacks.get(cycle % cStacks.size());
         ItemStack out = oStacks.isEmpty() ? ItemStack.EMPTY : oStacks.getFirst();

         this.drawGuideIcon(g, inA, gx + 4, rowY + 3, mouseX, mouseY);
         g.text(this.font, "+", gx + 22, rowY + 7, 0xFFAFA28B, false);
         this.drawGuideIcon(g, inB, gx + 29, rowY + 3, mouseX, mouseY);
         g.text(this.font, "->", gx + 47, rowY + 7, 0xFF8CC4A8, false);
         this.drawGuideIcon(g, out, gx + 60, rowY + 3, mouseX, mouseY);
      }
      String pageStr = (this.guidePage + 1) + "/" + this.totalGuidePages();
      g.text(this.font, pageStr, gx + (94 - this.font.width(pageStr)) / 2, gy + 149, 0xFFE5DAC2, false);
   }

   private void drawGuideIcon(GuiGraphicsExtractor g, ItemStack stack, int ix, int iy, int mouseX, int mouseY) {
      if (stack.isEmpty()) return;
      g.fill(ix - 1, iy - 1, ix + 17, iy + 17, 0xFF151310);
      g.item(stack, ix, iy);
      g.itemDecorations(this.font, stack, ix, iy);
      if (mouseX >= ix && mouseX < ix + 16 && mouseY >= iy && mouseY < iy + 16) {
         this.hoveredGuideStack = stack;
      }
   }

   private void drawTooltips(GuiGraphicsExtractor g, int mouseX, int mouseY) {
      if (!this.hoveredGuideStack.isEmpty()) {
         g.setTooltipForNextFrame(this.font, this.hoveredGuideStack, mouseX, mouseY);
         return;
      }
      if (this.hoveredGuideRecipe != null) {
         List<Component> lines = new ArrayList<>();
         lines.add(Component.translatable(this.hoveredGuideRecipe.noteKey()).withStyle(ChatFormatting.GOLD));
         lines.add(Component.translatable("screen.earth_xuanxue.guide.req_field",
               this.effectiveMinField(this.hoveredGuideRecipe)).withStyle(ChatFormatting.AQUA));
         if (this.hoveredGuideRecipe.targetTempK() > 0) {
            lines.add(Component.translatable("screen.earth_xuanxue.guide.req_temp",
                  this.hoveredGuideRecipe.targetTempK()).withStyle(ChatFormatting.YELLOW));
         }
         g.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
         return;
      }
      if (this.isHovering(172, 4, 14, 12, mouseX, mouseY)) {
         g.setComponentTooltipForNextFrame(this.font,
               List.of(Component.translatable("screen.earth_xuanxue.guide.toggle").withStyle(ChatFormatting.YELLOW)),
               mouseX, mouseY);
         return;
      }
      if (this.isHovering(7, 4, 48, 12, mouseX, mouseY)) {
         g.setComponentTooltipForNextFrame(
            this.font,
            List.of(
               Component.translatable(this.menu.kind().displayNameKey()),
               Component.translatable("screen.earth_xuanxue.machine.role." + this.menu.kind().blockId())
            ),
            mouseX,
            mouseY
         );
      }

      int auraX = this.menu.kind() == XuanhuanMachineBlock.Kind.SPIRIT_ARRAY_CORE ? 66 : 58;
      int auraW = this.menu.kind() == XuanhuanMachineBlock.Kind.SPIRIT_ARRAY_CORE ? 62 : 70;
      if (this.isHovering(auraX, 7, auraW, 8, mouseX, mouseY)) {
         g.setComponentTooltipForNextFrame(
            this.font, List.of(Component.translatable("screen.earth_xuanxue.machine.field", this.menu.fieldValue())), mouseX, mouseY
         );
      }
      int rsBtnY = switch (this.menu.kind()) {
         case ALCHEMY_FURNACE -> 45;
         case TALISMAN_TABLE -> 25;
         case SPIRIT_ARRAY_CORE -> 65;
      };
      if (this.isHovering(179, rsBtnY, 16, 16, mouseX, mouseY)) {
         XuanhuanMachineBlockEntity.RedstoneMode redstone = this.menu.redstoneMode();
         g.setComponentTooltipForNextFrame(
            this.font,
            List.of(
               Component.translatable("screen.earth_xuanxue.redstone.current", Component.translatable(redstone.labelKey())),
               Component.translatable(redstone.descriptionKey()),
               Component.translatable("screen.earth_xuanxue.redstone.tooltip")
            ),
            mouseX,
            mouseY
         );
      }

      if (this.menu.kind() == XuanhuanMachineBlock.Kind.ALCHEMY_FURNACE && this.isHovering(176, 25, 24, 16, mouseX, mouseY)) {
         g.setComponentTooltipForNextFrame(
            this.font,
            List.of(
               Component.translatable("screen.earth_xuanxue.furnace.fire", Component.translatable(this.menu.fireMode().labelKey()), this.menu.temperature()),
               Component.translatable(this.fireBandKey(this.menu.fireMode()))
            ),
            mouseX,
            mouseY
         );
      } else if (this.menu.kind() == XuanhuanMachineBlock.Kind.SPIRIT_ARRAY_CORE) {
         if (this.isHovering(179, 25, 16, 16, mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(
               this.font,
               List.of(Component.translatable(this.structureStatusKey()), Component.translatable("screen.earth_xuanxue.structure.array.hint")),
               mouseX,
               mouseY
            );
         } else if (this.isHovering(179, 45, 16, 16, mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(
               this.font,
               List.of(Component.translatable("screen.earth_xuanxue.array.mode", Component.translatable(this.menu.arrayMode().labelKey()))),
               mouseX,
               mouseY
            );
         }
      }
   }

   private void cycleFireMode() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.gameMode != null) {
         mc.gameMode.handleInventoryButtonClick(this.menu.containerId, 3);
      }
   }

   private void cycleArrayMode() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.gameMode != null) {
         mc.gameMode.handleInventoryButtonClick(this.menu.containerId, 4);
      }
   }

   private void cycleRedstoneMode() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.gameMode != null) {
         int id = switch (this.menu.redstoneMode()) {
            case ALWAYS -> 1;
            case REQUIRE_SIGNAL -> 2;
            case REQUIRE_NO_SIGNAL -> 0;
         };
         mc.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
      }
   }

   private Component trimmedTitle() {
      String text = this.title.getString();
      int maxW = this.menu.kind() == XuanhuanMachineBlock.Kind.SPIRIT_ARRAY_CORE ? 56 : 48;
      return (Component)(this.font.width(text) > maxW ? Component.literal(this.font.plainSubstrByWidth(text, Math.max(12, maxW - 8)) + "...") : this.title);
   }

   private Component fitted(Component component, int width) {
      String text = component.getString();
      return (Component)(this.font.width(text) <= width
         ? component
         : Component.literal(this.font.plainSubstrByWidth(text, Math.max(0, width - this.font.width("..."))) + "..."));
   }

   private int effectiveMinField(XuanhuanMachineBlock.Recipe recipe) {
      return XuanhuanMachineBlockEntity.effectiveMinField(this.menu.kind(), recipe.minField(), this.menu.structureTier());
   }

   private String structureStatusKey() {
      return this.menu.structureTier() > 0 ? "screen.earth_xuanxue.structure.array.formed" : "screen.earth_xuanxue.structure.array.portable";
   }

   private String fireBandKey(XuanhuanMachineBlockEntity.FireMode mode) {
      return switch (mode) {
         case GENTLE -> "screen.earth_xuanxue.furnace.fire_band.gentle";
         case MEDIUM -> "screen.earth_xuanxue.furnace.fire_band.medium";
         case FIERCE -> "screen.earth_xuanxue.furnace.fire_band.fierce";
      };
   }
}
