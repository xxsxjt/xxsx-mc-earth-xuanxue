package com.xxsx.earth.xuanxue.client;

import com.xxsx.earth.xuanxue.CultivationFocus;
import com.xxsx.earth.xuanxue.CultivationStatusPayload;
import com.xxsx.earth.xuanxue.MeditationSeatEntity;
import com.xxsx.earth.xuanxue.RealmBreakthrough;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

public final class MeditationHud {
   private static final String[] STAGES = new String[]{
      "hud.earth_xuanxue.meditation.stage.breath",
      "hud.earth_xuanxue.meditation.stage.gather",
      "hud.earth_xuanxue.meditation.stage.circulate",
      "hud.earth_xuanxue.meditation.stage.settle"
   };

   private MeditationHud() {
   }

   public static String stageKey(int stage) {
      return STAGES[Math.max(0, Math.min(STAGES.length - 1, stage))];
   }

   public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.player != null && minecraft.screen == null && !minecraft.options.hideGui) {
         CultivationStatusPayload status = XuanhuanEarthClient.getCultivationStatus();
         renderStatusCard(graphics, minecraft, status);
         if (minecraft.player.getVehicle() instanceof MeditationSeatEntity seat) {
            Font var28 = minecraft.font;
            int panelWidth = Math.min(218, graphics.guiWidth() - 16);
            byte panelHeight = 56;
            int x = (graphics.guiWidth() - panelWidth) / 2;
            int y = Math.max(8, graphics.guiHeight() - 82);
            float cycleTick = Math.max(0.0F, (float)(360 - status.remainingTicks()));
            float progress = Math.min(1.0F, cycleTick / 360.0F);
            int stage = Math.min(STAGES.length - 1, (int)(progress * STAGES.length));
            int remainingSeconds = Math.max(1, (status.remainingTicks() + 19) / 20);
            int border = -663958646;
            int panel = -803857128;
            int accent = -8789862;
            int muted = -3023409;
            graphics.fill(x, y, x + panelWidth, y + panelHeight, border);
            graphics.fill(x + 1, y + 1, x + panelWidth - 1, y + panelHeight - 1, panel);
            graphics.fill(x + 5, y + 17, x + panelWidth - 5, y + 18, -12953276);
            graphics.fill(x + 5, y + 42, x + panelWidth - 5, y + 43, -12953276);
            graphics.fill(x + 4, y + 5, x + 6, y + panelHeight - 5, -6987243);
            graphics.fill(x + panelWidth - 6, y + 5, x + panelWidth - 4, y + panelHeight - 5, -6987243);
            MutableComponent focus = Component.translatable(CultivationFocus.byId(status.focusId()).titleKey());
            Component title = fit(var28, Component.translatable("hud.earth_xuanxue.meditation.title", focus, status.focusLevel()), panelWidth - 18);
            graphics.centeredText(var28, title, x + panelWidth / 2, y + 5, -917516);
            MutableComponent stageText = Component.translatable(stageKey(stage));
            MutableComponent remainingText = Component.translatable("hud.earth_xuanxue.meditation.remaining", remainingSeconds);
            graphics.text(var28, stageText, x + 10, y + 21, accent, false);
            graphics.text(var28, remainingText, x + panelWidth - 10 - var28.width(remainingText), y + 21, muted, false);
            int lineX = x + 12;
            int lineY = y + 34;
            int lineWidth = panelWidth - 24;
            graphics.fill(lineX, lineY, lineX + lineWidth, lineY + 2, -13352647);
            graphics.fill(lineX, lineY, lineX + Math.max(1, (int)(lineWidth * progress)), lineY + 2, accent);

            for (int i = 0; i < STAGES.length; i++) {
               int markerX = lineX + lineWidth * i / (STAGES.length - 1);
               int markerColor = i <= stage ? accent : -10391451;
               graphics.fill(markerX - 3, lineY - 3, markerX + 4, lineY + 5, -14667737);
               graphics.fill(markerX - 1, lineY - 1, markerX + 2, lineY + 3, markerColor);
            }

            graphics.centeredText(
               var28, fit(var28, Component.translatable("hud.earth_xuanxue.meditation.hint"), panelWidth - 18), x + panelWidth / 2, y + 45, muted
            );
         }
      }
   }

   private static void renderStatusCard(GuiGraphicsExtractor graphics, Minecraft minecraft, CultivationStatusPayload status) {
      boolean holdingXuanxue = isXuanxueItem(minecraft.player.getMainHandItem()) || isXuanxueItem(minecraft.player.getOffhandItem());
      if (status.cultivationLevel() > 0 || holdingXuanxue) {
         int x = 8;
         int y = 8;
         int w = 138;
         Font font = minecraft.font;
         int padding = 7;
         int titleY = 15;
         int manaY = 15 + 9 + 4;
         int barY = manaY + 9 + 3;
         int barHeight = 4;
         int hintY = barY + 4 + 4;
         int h = hintY - 8 + 9 + 7;
         int border = -529740918;
         int panel = -535551717;
         int ink = -917516;
         int muted = -6309976;
         int turquoise = -11147568;
         graphics.fill(8, 8, 146, 8 + h, -529740918);
         graphics.fill(9, 9, 145, 8 + h - 1, -535551717);
         Component realm = Component.translatable(RealmBreakthrough.realmNameKey(status.realm()));
         Component focus = Component.translatable(CultivationFocus.byId(status.focusId()).titleKey());
         String lineOne = fit(font, realm.getString() + " · " + focus.getString(), 124);
         graphics.text(font, lineOne, 15, 15, -917516, false);
         String mana = Component.translatable("screen.earth_xuanxue.cultivation.mana").getString()
            + " "
            + Math.round(status.currentMana())
            + "/"
            + Math.round(status.maxMana());
         graphics.text(font, fit(font, mana, 124), 15, manaY, -917516, false);
         int barX = 15;
         int barW = 124;
         graphics.fill(barX, barY, barX + barW, barY + 4, -15720679);
         double ratio = status.maxMana() <= 0.0 ? 0.0 : status.currentMana() / status.maxMana();
         int fillWidth = (int)Math.round(barW * Math.max(0.0, Math.min(1.0, ratio)));
         if (fillWidth > 0) {
            graphics.fill(barX, barY, barX + fillWidth, barY + 4, -11147568);
         }

         String hint = Component.translatable(
               "hud.earth_xuanxue.corner.controls", XuanhuanEarthClient.getCultivationKeyName(), XuanhuanEarthClient.getSkillKeyName()
            )
            .getString();
         graphics.text(font, fit(font, hint, 124), 15, hintY, -6309976, false);
      }
   }

   private static boolean isXuanxueItem(ItemStack stack) {
      if (stack.isEmpty()) {
         return false;
      } else {
         Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
         return id != null && "earth_xuanxue".equals(id.getNamespace());
      }
   }

   private static String fit(Font font, String text, int width) {
      return font.width(text) <= width ? text : font.plainSubstrByWidth(text, Math.max(0, width - font.width("..."))) + "...";
   }

   private static Component fit(Font font, Component value, int width) {
      String text = value.getString();
      return (Component)(font.width(text) <= width ? value : Component.literal(font.plainSubstrByWidth(text, Math.max(0, width - font.width("..."))) + "..."));
   }
}
