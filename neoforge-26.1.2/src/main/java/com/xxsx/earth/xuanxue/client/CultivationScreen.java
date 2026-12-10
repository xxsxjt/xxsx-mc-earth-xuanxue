package com.xxsx.earth.xuanxue.client;

import com.xxsx.earth.xuanxue.CultivationFocus;
import com.xxsx.earth.xuanxue.CultivationStatusPayload;
import com.xxsx.earth.xuanxue.RealmBreakthrough;
import com.xxsx.earth.xuanxue.TechniqueBonusPolicy;
import com.xxsx.earth.xuanxue.TechniqueUnlockService;
import com.xxsx.earth.xuanxue.XuanhuanLoreIntegration;
import java.lang.reflect.Constructor;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.fml.ModList;

public class CultivationScreen extends Screen {
   private static final int BACKDROP = -1341517812;
   private static final int PANEL = -267116261;
   private static final int PANEL_ALT = -14667480;
   private static final int CARD = -15194337;
   private static final int EDGE = -9647222;
   private static final int TURQUOISE = -11147568;
   private static final int GOLD = -1787811;
   private static final int INK = -917516;
   private static final int MUTED = -5784402;
   private static final int RED = -1538180;
   private static final int LOCKED = -9010825;
   private final Map<CultivationFocus, Button> focusButtons = new EnumMap<>(CultivationFocus.class);
   private CultivationFocus selected = CultivationFocus.CIRCULATION;
   private Button unlockButton;
   private Button practiceButton;
   private Button skillButton;
   private Button breakthroughButton;
   private int refreshTicks;

   public CultivationScreen() {
      super(Component.translatable("screen.earth_xuanxue.cultivation.title"));
   }

   @Override
   protected void init() {
      this.focusButtons.clear();
      this.selected = CultivationFocus.byId(XuanhuanEarthClient.getCultivationStatus().focusId());
      int left = this.panelLeft();
      int top = this.panelTop();
      int navW = this.navigationWidth();
      int listW = navW - 12;
      int y = top + 51;

      for (CultivationFocus focus : CultivationFocus.values()) {
         if (focus == CultivationFocus.SWORD_HALBERD_ART) {
            y = top + 130;
         }

         Button button = this.addRenderableWidget(Button.builder(Component.empty(), ignored -> this.select(focus)).bounds(left + 6, y, listW, 15).build());
         this.focusButtons.put(focus, button);
         y += 16;
      }

      int rightX = left + navW + 8;
      int rightW = this.panelWidth() - navW - 16;
      this.unlockButton = this.addRenderableWidget(
         Button.builder(Component.translatable("screen.earth_xuanxue.cultivation.unlock"), ignored -> XuanhuanEarthClient.requestUnlockTechnique(this.selected))
            .bounds(rightX, top + this.panelHeight() - 49, rightW, 18)
            .build()
      );
      int actionW = Math.max(70, (this.panelWidth() - 18) / 3);
      int actionY = top + this.panelHeight() - 26;
      this.practiceButton = this.addRenderableWidget(
         Button.builder(Component.translatable("screen.earth_xuanxue.cultivation.practice"), ignored -> this.performPractice())
            .bounds(left + 6, actionY, actionW, 20)
            .build()
      );
      this.skillButton = this.addRenderableWidget(
         Button.builder(Component.empty(), ignored -> XuanhuanEarthClient.requestActivateTechnique()).bounds(left + 8 + actionW, actionY, actionW, 20).build()
      );
      this.breakthroughButton = this.addRenderableWidget(
         Button.builder(Component.translatable("screen.earth_xuanxue.cultivation.breakthrough"), ignored -> XuanhuanEarthClient.requestBreakthrough())
            .bounds(left + 10 + actionW * 2, actionY, actionW, 20)
            .build()
      );
      int closeX = left + this.panelWidth() - 24;
      this.addRenderableWidget(
         Button.builder(Component.translatable("screen.earth_xuanxue.cultivation.handbook"), ignored -> this.openCultivationHubOrHandbook())
            .bounds(closeX - 116, top + 8, 48, 18)
            .build()
      );
      Button loreButton = this.addRenderableWidget(
         Button.builder(Component.translatable("screen.earth_xuanxue.cultivation.lore_tree"), ignored -> this.openLoreTree())
            .bounds(closeX - 64, top + 8, 44, 18)
            .build()
      );
      loreButton.visible = loreButton.active = XuanhuanLoreIntegration.isLoreLoaded();
      this.addRenderableWidget(Button.builder(Component.literal("X"), ignored -> this.onClose()).bounds(closeX, top + 8, 18, 18).build());
      this.updateButtons();
   }

   private void select(CultivationFocus focus) {
      this.selected = focus;
      if (XuanhuanEarthClient.getCultivationStatus().isUnlocked(focus)) {
         XuanhuanEarthClient.requestCultivationFocus(focus);
      }

      this.updateButtons();
   }

   @Override
   public void tick() {
      if (this.minecraft != null && this.minecraft.player != null && this.minecraft.getConnection() != null) {
         this.updateButtons();
         if (++this.refreshTicks >= 20) {
            this.refreshTicks = 0;
            XuanhuanEarthClient.requestCultivationRefresh();
         }
      } else {
         this.onClose();
      }
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
      CultivationStatusPayload status = XuanhuanEarthClient.getCultivationStatus();
      int left = this.panelLeft();
      int top = this.panelTop();
      int w = this.panelWidth();
      int h = this.panelHeight();
      int navW = this.navigationWidth();
      int rightX = left + navW + 8;
      int rightW = w - navW - 16;
      g.fill(0, 0, this.width, this.height, -1341517812);
      g.fill(left, top, left + w, top + h, -267116261);
      g.outline(left, top, w, h, -9647222);
      g.fill(left + 1, top + 1, left + w - 1, top + 34, -14667480);
      g.fill(left + navW, top + 35, left + navW + 1, top + h - 29, -13217212);
      g.fill(left + 5, top + h - 31, left + w - 5, top + h - 30, -13217212);
      g.text(this.font, this.title, left + 10, top + 10, -917516, false);
      Component support = Component.translatable(
         status.seated() ? "screen.earth_xuanxue.cultivation.support.cushion" : "screen.earth_xuanxue.cultivation.support.free"
      );
      g.text(this.font, this.fitted(support, Math.max(50, w - 168)), left + navW + 8, top + 11, status.seated() ? -11147568 : -5784402, false);
      this.drawNavigation(g, left, top, navW, status);
      this.drawDetails(g, rightX, top + 39, rightW, h - 74, status);
      super.extractRenderState(g, mouseX, mouseY, delta);
   }

   private void drawNavigation(GuiGraphicsExtractor g, int left, int top, int navW, CultivationStatusPayload status) {
      g.text(this.font, Component.translatable("screen.earth_xuanxue.cultivation.category.foundation"), left + 8, top + 38, -1787811, false);
      g.text(this.font, Component.translatable("screen.earth_xuanxue.cultivation.category.specialized"), left + 8, top + 117, -1787811, false);

      for (CultivationFocus focus : CultivationFocus.values()) {
         Button button = this.focusButtons.get(focus);
         if (button != null) {
            boolean unlocked = status.isUnlocked(focus);
            boolean unlockable = !unlocked && this.isUnlockable(focus, status);
            int color = unlocked ? -11147568 : (unlockable ? -1787811 : -9010825);
            if (focus == this.selected) {
               g.fill(button.getX() - 2, button.getY() - 1, button.getX() + button.getWidth() + 2, button.getY() + button.getHeight() + 1, -13743300);
            }

            String marker = unlocked ? "●" : (unlockable ? "◆" : "○");
            String level = unlocked ? " Lv." + this.focusLevel(focus, status) : "";
            g.text(
               this.font,
               this.fitted(Component.literal(marker + " " + this.focusName(focus) + level), navW - 18),
               button.getX() + 5,
               button.getY() + 4,
               color,
               false
            );
         }
      }
   }

   private void drawDetails(GuiGraphicsExtractor g, int x, int y, int width, int height, CultivationStatusPayload status) {
      boolean unlocked = status.isUnlocked(this.selected);
      TechniqueUnlockService.UnlockCheck check = this.minecraft != null && this.minecraft.player != null
         ? TechniqueUnlockService.inspect(this.minecraft.player, this.selected)
         : null;
      int titleColor = unlocked ? -11147568 : -1787811;
      g.text(this.font, this.fitted(Component.translatable(this.selected.titleKey()), width - 4), x, y, titleColor, false);
      Component category = Component.translatable(
         this.selected.isSpecialized() ? "screen.earth_xuanxue.cultivation.category.specialized" : "screen.earth_xuanxue.cultivation.category.foundation"
      );
      g.fill(x, y + 13, x + Math.min(width, this.font.width(category) + 12), y + 26, -13612228);
      g.text(this.font, this.fitted(category, width - 8), x + 5, y + 16, -917516, false);
      String level = unlocked
         ? "Lv." + this.focusLevel(this.selected, status) + " · " + this.xpText(status)
         : Component.translatable("screen.earth_xuanxue.cultivation.locked").getString();
      g.text(this.font, this.fitted(Component.literal(level), width - 4), x, y + 30, unlocked ? -917516 : -5784402, false);
      if (unlocked) {
         double xp = status.focusXpNeeded() <= 0 ? 1.0 : (double)status.focusXp() / Math.max(1, status.focusXpNeeded());
         g.fill(x, y + 41, x + width, y + 45, -14271695);
         g.fill(x, y + 41, x + Math.max(1, (int)Math.round(width * Math.max(0.0, Math.min(1.0, xp)))), y + 45, -11147568);
      }

      int cursor = y + 49;
      cursor = this.drawWrapped(g, Component.translatable(this.selected.descriptionKey()), x, cursor, width, -5784402, 2);
      cursor += 3;
      int effectH = this.selected.isSpecialized() ? 39 : 30;
      g.fill(x - 3, cursor - 2, x + width + 3, cursor + effectH, -15194337);
      g.outline(x - 3, cursor - 2, width + 6, effectH, -12950192);
      g.text(this.font, Component.translatable("screen.earth_xuanxue.cultivation.effect"), x + 4, cursor + 2, -1787811, false);
      this.drawWrapped(g, this.effectText(this.selected, unlocked ? this.focusLevel(this.selected, status) : 0), x + 4, cursor + 14, width - 8, -11147568, 2);
      cursor += effectH + 5;
      if (!unlocked && check != null) {
         g.text(this.font, Component.translatable("screen.earth_xuanxue.cultivation.unlock.checklist"), x, cursor, -1787811, false);
         cursor += 12;
         cursor = this.drawCheck(
            g, check.realmMet(), "修为境界：需 " + this.realmName(check.requiredRealm()) + "（当前：" + this.realmName(check.currentRealm()) + ")", x, cursor, width
         );
         if (this.selected.requiredKnowledgeSlug() != null) {
            cursor = this.drawCheck(g, check.knowledgeMet(), "前置知识：需 " + this.selected.requiredKnowledgeSlug(), x, cursor, width);
         }

         for (TechniqueUnlockService.ItemProgress item : check.items()) {
            String itemName = BuiltInRegistries.ITEM
               .getOptional(item.itemId())
               .map(value -> Component.translatable(value.getDescriptionId()).getString())
               .orElse(item.itemId().toString());
            cursor = this.drawCheck(g, item.met(), "消耗道具：" + itemName + " " + item.owned() + "/" + item.required(), x, cursor, width);
         }
      }
   }

   private int drawCheck(GuiGraphicsExtractor g, boolean met, String value, int x, int y, int width) {
      Component line = this.fitted(Component.literal((met ? "✓ " : "✗ ") + value), width);
      return this.drawWrapped(g, line, x, y, width, met ? -11147568 : -1538180, 1) + 1;
   }

   private int drawWrapped(GuiGraphicsExtractor g, Component value, int x, int y, int width, int color, int maxLines) {
      List<FormattedCharSequence> lines = this.font.split(FormattedText.of(value.getString()), Math.max(24, width));
      int drawn = 0;

      for (FormattedCharSequence line : lines) {
         if (drawn++ >= maxLines) {
            break;
         }

         g.text(this.font, line, x, y, color, false);
         y += 10;
      }

      return y;
   }

   private Component effectText(CultivationFocus focus, int level) {
      int actual = Math.max(0, Math.min(10, level));

      return switch (focus) {
         case SWORD_HALBERD_ART -> Component.literal(
            "剑戟伤害 当前 +"
               + this.pct(TechniqueBonusPolicy.weaponDamageMultiplier(actual))
               + "%（+18%~+55%） · 命中回灵 "
               + this.num(TechniqueBonusPolicy.weaponCritManaGain(actual))
               + "（+3~8）"
         );
         case ALCHEMY_ART -> Component.literal(
            "炼丹提速 当前 +" + this.pct(TechniqueBonusPolicy.alchemySpeedMultiplier(actual)) + "%（+19%~+50%） · 升品率 20%~65% · 双丹率 11%~40%"
         );
         case TALISMAN_ART -> Component.translatable("screen.earth_xuanxue.technique.talisman_art", this.pct(TechniqueBonusPolicy.talismanPowerMultiplier(actual)));
         case ARRAY_ART -> Component.translatable("screen.earth_xuanxue.technique.array_art", this.pct(TechniqueBonusPolicy.arraySpeedMultiplier(actual)));
         case CIRCULATION -> Component.translatable("screen.earth_xuanxue.technique.circulation");
         case BODY_TEMPERING -> Component.translatable("screen.earth_xuanxue.technique.body_tempering");
         case FETAL_BREATH -> Component.translatable("screen.earth_xuanxue.technique.fetal_breath");
         case BIGU -> Component.translatable("screen.earth_xuanxue.technique.bigu");
      };
   }

   private String pct(double multiplier) {
      double percent = Math.max(0.0, (multiplier - 1.0) * 100.0);
      return String.format(Locale.ROOT, "%.1f", percent);
   }

   private String num(double value) {
      return String.format(Locale.ROOT, "%.1f", Math.max(0.0, value));
   }

   private String focusName(CultivationFocus focus) {
      return Component.translatable(focus.titleKey()).getString();
   }

   private int focusLevel(CultivationFocus focus, CultivationStatusPayload status) {
      return focus == this.selected ? status.focusLevel() : (status.isUnlocked(focus) ? 1 : 0);
   }

   private String xpText(CultivationStatusPayload status) {
      return status.focusXpNeeded() <= 0 ? "MAX" : status.focusXp() + "/" + status.focusXpNeeded() + " XP";
   }

   private String realmName(int realm) {
      return Component.translatable(RealmBreakthrough.realmNameKey(realm)).getString();
   }

   private boolean isUnlockable(CultivationFocus focus, CultivationStatusPayload status) {
      return this.minecraft != null && this.minecraft.player != null && !status.isUnlocked(focus)
         ? TechniqueUnlockService.inspect(this.minecraft.player, focus).canUnlock()
         : false;
   }

   private void updateButtons() {
      CultivationStatusPayload status = XuanhuanEarthClient.getCultivationStatus();

      for (Entry<CultivationFocus, Button> entry : this.focusButtons.entrySet()) {
         boolean unlocked = status.isUnlocked(entry.getKey());
         entry.getValue().active = true;
         entry.getValue()
            .setTooltip(Tooltip.create(Component.translatable(unlocked ? entry.getKey().descriptionKey() : "screen.earth_xuanxue.cultivation.focus.locked")));
      }

      if (this.unlockButton != null) {
         TechniqueUnlockService.UnlockCheck check = this.minecraft != null && this.minecraft.player != null
            ? TechniqueUnlockService.inspect(this.minecraft.player, this.selected)
            : null;
         boolean locked = !status.isUnlocked(this.selected);
         this.unlockButton.visible = locked;
         this.unlockButton.active = check != null && check.canUnlock();
         this.unlockButton.setMessage(this.fitted(Component.translatable("screen.earth_xuanxue.cultivation.unlock"), this.unlockButton.getWidth() - 8));
         this.unlockButton.setTooltip(Tooltip.create(Component.translatable("screen.earth_xuanxue.cultivation.unlock.tooltip")));
      }

      if (this.practiceButton != null) {
         this.practiceButton
            .setMessage(
               this.fitted(
                  Component.translatable(status.seated() ? "screen.earth_xuanxue.cultivation.leave_cushion" : "screen.earth_xuanxue.cultivation.practice"),
                  this.practiceButton.getWidth() - 8
               )
            );
         this.practiceButton.active = status.seated() || status.isUnlocked(CultivationFocus.CIRCULATION) && status.remainingTicks() <= 0;
      }

      if (this.skillButton != null) {
         int seconds = Math.max(0, (status.skillRemainingTicks() + 19) / 20);
         this.skillButton
            .setMessage(
               this.fitted(
                  Component.literal(
                     (seconds > 0 ? seconds + "s " : "")
                        + "["
                        + XuanhuanEarthClient.getActivateTechniqueKeyName()
                        + "] "
                        + Component.translatable("screen.earth_xuanxue.cultivation.skill").getString()
                  ),
                  this.skillButton.getWidth() - 8
               )
            );
         this.skillButton.active = status.isUnlocked(this.selected) && status.skillRemainingTicks() <= 0;
      }

      if (this.breakthroughButton != null) {
         this.breakthroughButton.active = status.realm() < 5;
         int nextRealm = Math.min(5, status.realm() + 1);
         this.breakthroughButton
            .setMessage(this.fitted(Component.translatable("screen.earth_xuanxue.cultivation.breakthrough"), this.breakthroughButton.getWidth() - 8));
         this.breakthroughButton
            .setTooltip(
               Tooltip.create(
                  Component.translatable(
                        "screen.earth_xuanxue.cultivation.breakthrough.tooltip",
                        this.realmName(status.realm()),
                        this.realmName(nextRealm),
                        RealmBreakthrough.requiredLevel(nextRealm),
                        Component.translatable("item.earth_xuanxue.breakthrough_pill")
                     )
                     .copy()
                     .append(Component.translatable("screen.earth_xuanxue.breakthrough_pill_hint"))
               )
            );
      }
   }

   private void performPractice() {
      if (XuanhuanEarthClient.getCultivationStatus().seated()) {
         XuanhuanEarthClient.requestStopCultivating();
         this.onClose();
      } else {
         XuanhuanEarthClient.requestPractice();
      }
   }

   private void openLoreTree() {
      if (this.minecraft != null && XuanhuanLoreIntegration.isLoreLoaded()) {
         XuanhuanLoreClientBridge.openXuanxueTree(this.minecraft);
      }
   }

   private void openCultivationHubOrHandbook() {
      if (this.minecraft != null) {
         if (ModList.get().isLoaded("earth_human")) {
            try {
               Class<?> cls = Class.forName("com.xxsx.earth.human.client.CultivationHubScreen");
               Constructor<?> ctor = cls.getConstructor(Screen.class);
               this.minecraft.setScreen((Screen)ctor.newInstance(this));
               return;
            } catch (Throwable var3) {
            }
         }

         XuanhuanEarthClient.openHandbook();
      }
   }

   @Override
   public boolean keyPressed(KeyEvent event) {
      if ((event.key() == 340 || event.key() == 344) && XuanhuanEarthClient.getCultivationStatus().seated()) {
         XuanhuanEarthClient.requestStopCultivating();
         this.onClose();
         return true;
      } else {
         return super.keyPressed(event);
      }
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   @Override
   public void onClose() {
      Minecraft.getInstance().setScreen(null);
   }

   private Component fitted(Component value, int width) {
      String text = value.getString();
      return (Component)(this.font.width(text) <= width
         ? value
         : Component.literal(this.font.plainSubstrByWidth(text, Math.max(0, width - this.font.width("..."))) + "..."));
   }

   private int panelWidth() {
      return Math.min(430, this.width - 24);
   }

   private int panelHeight() {
      return Math.min(266, this.height - 20);
   }

   private int navigationWidth() {
      return 148;
   }

   private int panelLeft() {
      return (this.width - this.panelWidth()) / 2;
   }

   private int panelTop() {
      return (this.height - this.panelHeight()) / 2;
   }
}
