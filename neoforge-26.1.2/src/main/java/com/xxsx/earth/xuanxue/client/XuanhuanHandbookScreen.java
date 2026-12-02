package com.xxsx.earth.xuanxue.client;

import com.xxsx.earth.xuanxue.CultivationFocus;
import com.xxsx.earth.xuanxue.CultivationStatusPayload;
import com.xxsx.earth.xuanxue.XuanhuanJourney;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;

public class XuanhuanHandbookScreen extends Screen {
   private static final int PAPER = -991302;
   private static final int EDGE = -3102104;
   private static final int INK = -13950697;
   private static final int MUTED = -9742791;
   private static final int PURPLE = -9815387;
   private static final int GREEN = -13735872;
   private static final int GOLD = -6987243;
   private static final int BLUE = -14329224;
   private static final int LINE_HEIGHT = 12;
   private final List<XuanhuanHandbookScreen.Page> pages = createPages();
   private final List<Button> tabButtons = new ArrayList<>();
   private int page;
   private int scroll;
   private Button prevButton;
   private Button nextButton;

   public XuanhuanHandbookScreen() {
      super(Component.translatable("screen.earth_xuanxue.handbook.title"));
   }

   @Override
   protected void init() {
      this.tabButtons.clear();
      int left = this.bookLeft();
      int top = this.bookTop();
      int tabX = left + 10;
      int tabY = top + 42;
      int tabW = 58;

      for (int i = 0; i < this.pages.size(); i++) {
         int index = i;
         Button button = this.addRenderableWidget(
            Button.builder(this.fitted(Component.literal(this.pages.get(i).shortTitle), tabW - 6), b -> this.setPage(index))
               .bounds(tabX, tabY + i * 18, tabW, 16)
               .build()
         );
         this.tabButtons.add(button);
      }

      int bottom = top + this.bookHeight() - 28;
      this.prevButton = this.addRenderableWidget(
         Button.builder(Component.translatable("screen.earth_xuanxue.handbook.prev"), b -> this.setPage(this.page - 1))
            .bounds(left + this.bookWidth() - 182, bottom, 76, 20)
            .build()
      );
      this.nextButton = this.addRenderableWidget(
         Button.builder(Component.translatable("screen.earth_xuanxue.handbook.next"), b -> this.setPage(this.page + 1))
            .bounds(left + this.bookWidth() - 100, bottom, 76, 20)
            .build()
      );
      this.addRenderableWidget(
         Button.builder(Component.translatable("screen.earth_xuanxue.handbook.close"), b -> this.onClose()).bounds(left + 12, bottom, 54, 20).build()
      );
      this.updateButtonState();
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
      g.fill(0, 0, this.width, this.height, -1342177280);
      int left = this.bookLeft();
      int top = this.bookTop();
      int bw = this.bookWidth();
      int bh = this.bookHeight();
      g.fill(left - 3, top + 5, left + bw + 3, top + bh - 5, -1607853295);
      g.fill(left, top, left + bw, top + bh, -3102104);
      g.fill(left + 4, top + 3, left + bw - 4, top + bh - 3, -991302);
      g.outline(left, top, bw, bh, -11520737);
      this.drawScrollRails(g, left, top, bw, bh);
      this.drawBinding(g, left, top, bh);
      String bookTitle = tr("screen.earth_xuanxue.handbook.title");
      g.text(this.font, bookTitle, left + (bw - this.font.width(bookTitle)) / 2, top + 8, -13950697, false);
      g.text(this.font, tr("screen.earth_xuanxue.handbook.subtitle"), left + 14, top + 24, -9742791, false);
      g.text(this.font, tr("screen.earth_xuanxue.handbook.page", this.page + 1, this.pages.size()), left + bw - 70, top + 24, -9742791, false);
      super.extractRenderState(g, mouseX, mouseY, delta);
      XuanhuanHandbookScreen.Page current = this.pages.get(this.page);
      int contentX = this.contentLeft();
      int contentY = top + 46;
      int contentW = this.contentWidth();
      int contentH = Math.max(80, bh - 84);
      g.fill(contentX - 6, contentY - 6, contentX + contentW - 2, contentY + 14, 553648127);
      g.fill(contentX - 6, contentY - 6, contentX - 2, contentY + 14, current.color);
      g.text(this.font, current.title, contentX, contentY - 3, current.color, false);
      g.fill(contentX, contentY + 12, contentX + Math.min(contentW, 146), contentY + 13, current.color);
      List<XuanhuanHandbookScreen.Line> wrapped = this.wrap(current);
      int visible = Math.max(5, (contentH - 24) / 12);
      int maxScroll = Math.max(0, wrapped.size() - visible);
      this.scroll = Math.max(0, Math.min(this.scroll, maxScroll));
      this.drawScrollMarker(g, contentX + contentW + 5, contentY + 18, contentH - 26, maxScroll);
      int y = contentY + 18;

      for (int i = this.scroll; i < Math.min(wrapped.size(), this.scroll + visible); i++) {
         XuanhuanHandbookScreen.Line line = wrapped.get(i);
         if (line.blank) {
            y += 4;
         } else {
            g.fill(contentX + line.indent - 5, y + 4, contentX + line.indent - 2, y + 7, current.color);
            g.text(this.font, line.text, contentX + line.indent, y, line.color, false);
            y += 12;
         }
      }
   }

   private void drawScrollRails(GuiGraphicsExtractor g, int left, int top, int width, int height) {
      g.fill(left + 8, top + 2, left + width - 8, top + 5, -7710163);
      g.fill(left + 8, top + height - 5, left + width - 8, top + height - 2, -7710163);
      g.fill(left + 14, top + 5, left + 16, top + height - 5, 1434077733);
      int sealX = left + width - 30;
      int sealY = top + 7;
      g.fill(sealX, sealY, sealX + 15, sealY + 15, -7393497);
      g.outline(sealX + 2, sealY + 2, 11, 11, -932466);
      g.fill(sealX + 5, sealY + 4, sealX + 10, sealY + 11, -4700872);
   }

   private void drawBinding(GuiGraphicsExtractor g, int left, int top, int height) {
      int x = this.contentLeft() - 15;
      g.fill(x, top + 31, x + 2, top + height - 34, -9023443);

      for (int y = top + 48; y < top + height - 40; y += 31) {
         g.fill(x - 3, y, x + 5, y + 2, -11914722);
         g.fill(x - 1, y - 3, x + 3, y + 5, -4881597);
      }
   }

   private void drawScrollMarker(GuiGraphicsExtractor g, int x, int y, int height, int maxScroll) {
      if (maxScroll > 0 && height >= 12) {
         g.fill(x, y, x + 2, y + height, 1429940763);
         int markerHeight = Math.max(8, height / (maxScroll + 2));
         int markerY = y + (height - markerHeight) * this.scroll / maxScroll;
         g.fill(x - 1, markerY, x + 3, markerY + markerHeight, -6987243);
      }
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
      if (mouseX >= this.contentLeft() - 8 && mouseX <= this.contentLeft() + this.contentWidth() + 16) {
         this.scroll = Math.max(0, this.scroll - (int)Math.signum(scrollY) * 3);
         return true;
      } else {
         return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
      }
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   @Override
   public void onClose() {
      if (this.minecraft != null) {
         this.minecraft.setScreen(null);
      } else {
         Minecraft.getInstance().setScreen(null);
      }
   }

   private void setPage(int next) {
      if (next >= 0 && next < this.pages.size()) {
         this.page = next;
         this.scroll = 0;
         this.updateButtonState();
      }
   }

   private void updateButtonState() {
      for (int i = 0; i < this.tabButtons.size(); i++) {
         this.tabButtons.get(i).active = i != this.page;
      }

      if (this.prevButton != null) {
         this.prevButton.active = this.page > 0;
      }

      if (this.nextButton != null) {
         this.nextButton.active = this.page < this.pages.size() - 1;
      }
   }

   private List<XuanhuanHandbookScreen.Line> wrap(XuanhuanHandbookScreen.Page current) {
      List<XuanhuanHandbookScreen.Line> result = new ArrayList<>();
      List<XuanhuanHandbookScreen.Entry> entries = new ArrayList<>();
      if (this.page == 0) {
         entries.addAll(this.liveStatusEntries());
      }

      entries.addAll(current.entries);

      for (XuanhuanHandbookScreen.Entry entry : entries) {
         if (entry.text.isBlank()) {
            result.add(new XuanhuanHandbookScreen.Line(FormattedCharSequence.EMPTY, 0, -13950697, true));
         } else {
            for (FormattedCharSequence seq : this.font.split(FormattedText.of(entry.text), Math.max(30, this.contentWidth() - entry.indent))) {
               result.add(new XuanhuanHandbookScreen.Line(seq, entry.indent, entry.color, false));
            }
         }
      }

      return result;
   }

   private List<XuanhuanHandbookScreen.Entry> liveStatusEntries() {
      CultivationStatusPayload status = XuanhuanEarthClient.cultivationStatus();
      List<XuanhuanHandbookScreen.Entry> entries = new ArrayList<>();
      int journeyMask = status.journeyMask();
      entries.add(
         new XuanhuanHandbookScreen.Entry(
            Component.translatable("screen.earth_xuanxue.handbook.journey.progress", XuanhuanJourney.count(journeyMask), XuanhuanJourney.total()).getString(),
            10,
            -13735872
         )
      );
      XuanhuanJourney.Milestone nextMilestone = XuanhuanJourney.nextMilestone(journeyMask);
      if (nextMilestone == null) {
         entries.add(new XuanhuanHandbookScreen.Entry(Component.translatable("screen.earth_xuanxue.handbook.journey.complete").getString(), 10, -6987243));
      } else {
         entries.add(
            new XuanhuanHandbookScreen.Entry(
               Component.translatable("screen.earth_xuanxue.handbook.journey.next", Component.translatable(nextMilestone.nextKey())).getString(), 10, -6987243
            )
         );
      }

      entries.add(new XuanhuanHandbookScreen.Entry("", 0, -13950697));
      if (!status.isUnlocked(CultivationFocus.CIRCULATION)) {
         entries.add(new XuanhuanHandbookScreen.Entry(Component.translatable("screen.earth_xuanxue.handbook.status.locked").getString(), 10, -9815387));
         return List.copyOf(entries);
      } else {
         CultivationFocus focus = CultivationFocus.byId(status.focusId());
         String xp = status.focusXpNeeded() <= 0 ? "MAX" : status.focusXp() + "/" + status.focusXpNeeded();
         int unlocked = Integer.bitCount(status.unlockedMask());
         String nextKey = unlocked < CultivationFocus.values().length
            ? "screen.earth_xuanxue.handbook.status.next.unlock"
            : "screen.earth_xuanxue.handbook.status.next.train";
         entries.add(
            new XuanhuanHandbookScreen.Entry(
               Component.translatable(
                     "screen.earth_xuanxue.handbook.status.current", Component.translatable(focus.titleKey()), status.focusLevel(), xp, unlocked
                  )
                  .getString(),
               10,
               -13735872
            )
         );
         entries.add(new XuanhuanHandbookScreen.Entry(Component.translatable(nextKey).getString(), 10, -6987243));
         entries.add(new XuanhuanHandbookScreen.Entry("", 0, -13950697));
         return List.copyOf(entries);
      }
   }

   private int bookWidth() {
      return Math.min(520, Math.max(320, this.width - 18));
   }

   private int bookHeight() {
      return Math.min(300, Math.max(224, this.height - 18));
   }

   private int bookLeft() {
      return (this.width - this.bookWidth()) / 2;
   }

   private int bookTop() {
      return (this.height - this.bookHeight()) / 2;
   }

   private int contentLeft() {
      return this.bookLeft() + 86;
   }

   private int contentWidth() {
      return this.bookLeft() + this.bookWidth() - this.contentLeft() - 20;
   }

   private static List<XuanhuanHandbookScreen.Page> createPages() {
      boolean zh = Minecraft.getInstance().getLanguageManager().getSelected().toLowerCase(Locale.ROOT).startsWith("zh");
      return !zh
         ? List.of(
            page(
               "Start",
               "1. Ten-step survival route",
               -9815387,
               "1) Craft the first handbook (dirt, any planks or stone) and keep it in your hotbar.",
               "2) Press [G] to open Cultivation, [V] for the active technique, and [L] for the progress tree.",
               "3) Mine Spirit Stone Ore or Deepslate Spirit Stone Ore; rare Spirit Vein Nodes are stronger.",
               "4) Study the Qi Guiding book, select Circulation, then practice a cycle or sit on a Cushion.",
               "5) Craft and use pills as soon as their route opens; a first Breakthrough Pill is the realm gate.",
               "6) Break through from the panel, or hold right-click with a Breakthrough Pill to eat it directly.",
               "7) Keep a Spirit Compass: right-click water or a field, then sneak-right-click to locate a settlement.",
               "8) Build a portable Spirit Array, then the formal 3x3 array when you have vein nodes or spring stones.",
               "9) Study knowledge at a Research Desk; techniques are learned from jade slips/manuals and the panel.",
               "10) Carry food, a charged talisman and a recovery pill before searching for the Astral Peak Altar."
            ),
            page(
               "Qi",
               "2. Spirit mines and five recovery routes",
               -14329224,
               "Ordinary and deepslate Spirit Stone Ore are the reliable early source. Rare Spirit Vein Nodes and Spirit Spring Stones are high-density nodes.",
               "Five practical ways to raise or restore local qi: pour Spirit Spring water; place Spirit Soil and grow Spirit Herbs; install a Spirit Vein Node; form a 3x3 Spirit Array to restore depleted chunks; release a full Spirit Stone or Gather Orb back into the vein.",
               "The field meter belongs to the chunk. A strong field reduces station costs and improves practice; depletion recovers naturally and is accelerated by a gathering array.",
               "Use the compact HUD to watch mana and the current route while travelling."
            ),
            page(
               "Techniques",
               "3. Knowledge and techniques",
               -13735872,
               "Knowledge is researched in notes at a Research Desk. Techniques are learned from a jade slip/manual or by spending items and meeting realm requirements in the cultivation panel; a research note never substitutes for a technique.",
               "Foundation: Qi Guiding (start route), Body Tempering (Spirit Iron Ingot x4 + Bone Meal x8, Realm 1), Fetal Breath (Spirit Spring Bottle x2 + Prismarine Shard x4, Realm 1), Bigu (Spirit Herb x4 + Wheat x8, Realm 1 + Herb Tasting).",
               "Specialized: Sword-Halberd (Spirit Crystal Shard x6 + Spirit Iron Ingot x4, Realm 2 + Spirit Materials), Alchemy (Blaze Powder x4 + Spirit Herb x6, Realm 1 + Pill Refining), Talisman (Cinnabar Spirit Ink x4 + Talisman Paper x8, Realm 1 + Talisman Basics), Array (Array Rune Stone x6 + Spirit Stone x2, Realm 2 + Array Basics).",
               "Live bonuses are shown in the panel: Sword-Halberd damage +18%~+55% and hit mana +3~8; Alchemy speed +19%~+50%, grade +20%~+65%, double yield +11%~+40%; Talisman and Array routes show their current caps there."
            ),
            page(
               "Craft",
               "4. Alchemy, talismans and arrays",
               -6987243,
               "The Alchemy Furnace uses true qi heat: cycle Gentle, Medium or Fierce Fire until the current temperature sits in the recipe's target band. Recipes have five quality tiers and purity/grade multipliers.",
               "A Talisman Table draws from your own mana first. The Taiqing Talisman technique reduces that cost; a healthy local field increases stored talisman charge.",
               "Formal Spirit Array: portable core in the centre, Spirit Soil on the four sides, and Spirit Vein Nodes or Spirit Spring Stones at the four corners.",
               "Its four real jobs are gathering (restore depleted chunks and restore mana within 8 blocks while giving +60% practice), alchemy amplification (+10% output chance within 8 blocks), guard and seal modes."
            ),
            page(
               "Compass",
               "5. Settlements and the Astral Peak",
               -9815387,
               "There are five settlement types: wandering cultivator markets, spirit spring villages, beast keeper camps, sect frontier outposts and mountain spirit shrines. The Astral Peak Altar is the ancient boss landmark.",
               "Use the Spirit Compass with a right-click in a field or water. Sneak-right-click performs a search and points to the nearest settlement or Astral Peak Altar with an eight-direction bearing, distance and particle trail.",
               "Follow the compass in daylight, mark the route, and bring a charged implement before entering a shrine."
            ),
            page(
               "Pills",
               "6. Springs, pills and spirit beasts",
               -14329224,
               "Hold right-click with a Spirit Spring Bottle to drink it like a potion. Concentration can dilute in a mixture; overloading your qi causes a dangerous backlash, so stop when the meter is full.",
               "Pills are also long-press consumables: hold right-click until the item is eaten. Breakthrough Pills work both this way and from the [G] panel.",
               "Five spirit beasts can be tamed and contracted: Spirit Fox, Wind Wolf, Stonehorn Goat, Crystal Turtle and Ember Crane. Feed spirit crystal shards to raise a contracted beast's rank."
            ),
            page(
               "Boss",
               "7. Astral Sovereign survival summon",
               -9815387,
               "Find an Astral Peak Altar with the Spirit Compass, or build a formal 3x3 Spirit Array (core centre, soil sides, vein/spring corners).",
               "Craft the Astral Summon Edict, place or find the Astral Altar Core, and right-click the altar to begin the Astral Descent ritual. Clear the arena before the final wave arrives.",
               "Defeat the Astral Sovereign to obtain the Fangtian Star Halberd: +1.5 blocks of polearm reach, star-flare armour break and mana return on normal hits, a right-click three-hit halberd technique, and sneak-right-click Ten-Thousand Swords Heavenward.",
               "Keep the compass, recovery pills and a charged array nearby; the fight is designed for prepared survival rather than a blind summon."
            )
         )
         : List.of(
            page(
               "新手入门",
               "1. 十步修真速通指南",
               -9815387,
               "1）首次赠书：手册可用泥土、任意木板或任意石头合成，放在快捷栏随时查阅。",
               "2）按 [G] 打开修为面板，按 [V] 施展主动功法，按 [L] 查看进度树。",
               "3）挖普通灵石矿或深板岩灵石矿；稀有灵脉节点提供更强灵气。",
               "4）研读《引气诀》，在面板选中引气周天，行周天或坐蒲团打坐。",
               "5）尽早炼制丹药推进路线；破境丹是提升境界的关键。",
               "6）面板点击突破，或手持破境丹长按右键直接服用。",
               "7）备好寻灵罗盘：普通右键探测灵气，潜行右键一键寻迹聚落。",
               "8）先做便携聚灵阵，再用灵土、灵脉节点或灵泉石拼成正式 3×3。",
               "9）学识在研究台研读笔记；功法靠玉简/功法面板消耗道具与境界参悟。",
               "10）寻找镇岳星坛前带上食物、符箓和回气丹。"
            ),
            page(
               "灵矿灵气",
               "2. 灵矿灵气与五大恢复途径",
               -14329224,
               "普通灵石矿、深板岩灵石矿适合前期采集；稀有灵脉节点与灵泉石是高密度灵气来源。",
               "提高与恢复区块灵气的五大实效途径：倒灵泉水；铺灵壤种灵草；放置灵脉节点；摆 3×3 聚灵阵恢复枯竭区块；将满蓝灵石或聚灵珠释灵归脉。",
               "区块灵气会影响修炼和设施耗能；灵气枯竭会随时间恢复，聚灵模式可加速恢复。",
               "左上角紧凑 HUD 会持续显示法力与当前功法。"
            ),
            page(
               "知识功法",
               "3. 知识功法与真实加成",
               -13735872,
               "学识在研究台研读笔记，功法靠玉简或修炼面板消耗道具+境界参悟，绝无“研究笔记直接解锁功法”。",
               "基础吐纳：引气周天（初始）；玄铁炼体（灵铁锭×4+骨粉×8，炼气）；龟息胎息（灵泉瓶×2+海晶碎片×4，炼气）；青木辟谷（灵草×4+小麦×8，炼气+尝草学识）。",
               "专精道法：紫霄剑戟（灵晶碎片×6+灵铁锭×4，筑基+灵材学识）；九转丹火（烈焰粉×4+灵草×6，炼气+炼丹学识）；太清灵符（朱砂灵墨×4+符纸×8，炼气+符道学识）；河图衍阵（阵纹石×6+灵石×2，筑基+阵道学识）。",
               "面板会显示真实上限：剑戟伤害 +18%~+55%、命中回灵 +3~8；丹道提速 +19%~+50%、升品率 20%~65%、双丹率 11%~40%；符道与阵道显示当前等级实时值。"
            ),
            page(
               "丹符阵法",
               "4. 丹符阵法实战",
               -6987243,
               "真元控火炼丹：切换文火/中火/武火，对齐配方温区；丹药有五阶品阶与纯度倍率，火候过低或过旺都会影响成丹。",
               "符案优先消耗自身法力执笔画符；太清灵符诀可减免消耗，环境灵气会提高符箓蓄灵。",
               "正式 3×3 聚灵阵摆法：中心聚灵阵，四边铺灵壤，四角放灵脉节点或灵泉石。",
               "四大真实效果：聚灵恢复枯竭并为 8 格内回灵和修炼 +60%；炼丹模式为 8 格内丹炉 +10% 成丹率；护山警戒；封禁减速敌害。"
            ),
            page(
               "聚落寻迹",
               "5. 聚落寻迹与镇岳星坛",
               -9815387,
               "五类修真聚落：散修坊市、灵泉村、灵兽看守营、宗门边陲哨站、山灵神祠；镇岳星坛是远古首领地标。",
               "寻灵罗盘普通右键探测田野/水域；潜行右键一键寻迹最近聚落或镇岳星坛，显示 8 方位、距离并以粒子指引。",
               "白天沿指引行进并留下路标，进入神祠前先充能法器。"
            ),
            page(
               "灵泉灵兽",
               "6. 灵泉灵兽与丹药",
               -14329224,
               "灵泉水瓶长按饮用，像喝药水一样！混合会稀释浓度，过载会反噬，满蓝时请停止。",
               "丹药同样可以长按右键服用；破境丹既可直接吃，也可在 [G] 修为面板突破。",
               "五类灵兽可驯服与契约：灵狐、风狼、石角羊、晶龟、炎鹤。契约后喂灵晶碎片可提升品阶。"
            ),
            page(
               "镇岳星君",
               "7. 镇岳星君生存召唤全攻略",
               -9815387,
               "用寻灵罗盘找到镇岳星坛，或建造正式 3×3 聚灵阵（中心阵眼、四边灵壤、四角灵脉/灵泉石）。",
               "合成「镇岳唤星令」，将镇岳祭坛核心放好并右键祭坛开启天星降临仪式；清理场地，准备回气丹和已充能法器。",
               "击败镇岳星君掉落绝世神兵「方天星辰戟」：+1.5 格长柄距离，平A星芒破甲回灵，右键三连戟技，潜行右键「万剑天罡」大招。",
               "带上罗盘、恢复丹药并让聚灵阵保持运行；这是为生存准备的终局战。"
            )
         );
   }

   private static XuanhuanHandbookScreen.Page page(String shortTitle, String title, int color, String... lines) {
      List<XuanhuanHandbookScreen.Entry> entries = new ArrayList<>();

      for (String line : lines) {
         entries.add(new XuanhuanHandbookScreen.Entry(line, line.isBlank() ? 0 : 10, -13950697));
      }

      return new XuanhuanHandbookScreen.Page(shortTitle, title, color, List.copyOf(entries));
   }

   private static String tr(String key, Object... args) {
      String raw = Language.getInstance().getOrDefault(key);
      return args.length == 0 ? raw : String.format(Locale.ROOT, raw, args);
   }

   private Component fitted(Component value, int width) {
      String text = value.getString();
      return (Component)(this.font.width(text) <= width
         ? value
         : Component.literal(this.font.plainSubstrByWidth(text, Math.max(0, width - this.font.width("..."))) + "..."));
   }

   private record Entry(String text, int indent, int color) {
   }

   private record Line(FormattedCharSequence text, int indent, int color, boolean blank) {
   }

   private record Page(String shortTitle, String title, int color, List<XuanhuanHandbookScreen.Entry> entries) {
   }
}
