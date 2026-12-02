package com.xxsx.earth.xuanxue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlaytestAuditRegressionTest {
    private static final Path JAVA = Path.of("src/main/java/com/xxsx/earth/xuanxue");
    private static final Path RESOURCES = Path.of("src/main/resources");

    private static JsonObject json(Path path) throws Exception {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }

    private static String source(String name) throws Exception {
        return Files.readString(JAVA.resolve(name + ".java"));
    }

    private static String between(String text, String start, String end) {
        int from = text.indexOf(start);
        assertTrue(from >= 0, "Missing source boundary: " + start);
        int to = text.indexOf(end, from + start.length());
        assertTrue(to > from, "Missing source boundary: " + end);
        return text.substring(from, to);
    }

    @Test
    void chineseUsesCultivationTermsAndTranslationsHaveExactParity() throws Exception {
        Path lang = RESOURCES.resolve("assets/earth_xuanxue/lang");
        String chinese = Files.readString(lang.resolve("zh_cn.json"));
        for (String forbidden : List.of("余电", "电荷", "荷电", "场荷", "低荷", "满荷", "灵气电池", "核心电池")) {
            assertFalse(chinese.contains(forbidden), "Forbidden electric term: " + forbidden);
        }
        JsonObject zh = json(lang.resolve("zh_cn.json"));
        JsonObject en = json(lang.resolve("en_us.json"));
        assertEquals(zh.keySet(), en.keySet(), "Both languages must cover exactly the same keys");
        for (String key : zh.keySet()) {
            long zhArgs = Pattern.compile("%s").matcher(zh.get(key).getAsString()).results().count();
            long enArgs = Pattern.compile("%s").matcher(en.get(key).getAsString()).results().count();
            assertEquals(zhArgs, enArgs, "Placeholder count differs: " + key);
        }
        for (String item : List.of("spirit_stone", "spirit_stone_raw", "spirit_stone_cracked",
                "spirit_stone_core", "jade_slip", "gather_orb")) {
            for (String suffix : List.of("category", "acquire", "mechanics", "progression")) {
                String key = "tooltip.earth_xuanxue.detail." + item + "." + suffix;
                String english = en.get(key).getAsString();
                assertFalse(Pattern.compile("[\\p{IsHan}]").matcher(english).find(), key);
                assertFalse(english.toLowerCase(java.util.Locale.ROOT).contains("battery"), key);
            }
        }
        for (String item : List.of("bigu_book", "body_tempering_book", "fetal_breath_book",
                "qi_guiding_book", "qi_guiding_manual", "spirit_spring_bottle", "spirit_spring_bucket")) {
            for (String suffix : List.of("summary", "usage")) {
                String key = "earth_xuanxue.tip." + item + "." + suffix;
                assertTrue(en.has(key), "Missing English tip: " + key);
                assertFalse(en.get(key).getAsString().isBlank(), key);
            }
        }
        String[] keys = {"implement.cast.gather_orb_chunk", "implement.cast.gather_orb_mixed",
                "spirit_stone.returned_chunk", "spirit_stone.full", "jade_slip.returned_chunk",
                "spring_stone.scoop_fluid"};
        int[] arguments = {4, 5, 4, 0, 3, 0};
        for (int i = 0; i < keys.length; i++) {
            String key = "message.earth_xuanxue." + keys[i];
            assertTrue(zh.has(key), key);
            assertEquals(arguments[i], Pattern.compile("%s").matcher(zh.get(key).getAsString()).results().count(), key);
        }
        for (String status : List.of("idle", "invalid")) {
            assertTrue(zh.has("screen.earth_xuanxue.machine." + status));
            assertFalse(zh.get("screen.earth_xuanxue.machine." + status).getAsString().contains("%s"));
        }
    }

    @Test
    void allFiveChestLootTablesUseRegisteredItemsAndStandardCounts() throws Exception {
        // Inspect the real registration declarations without initializing the mod's deferred registries.
        String registry = source("XuanhuanEarth");
        Set<String> validItems = new HashSet<>(Set.of("minecraft:emerald"));
        Matcher direct = Pattern.compile("\\b(?:item|material)\\(\\s*\"([a-z0-9_]+)\"").matcher(registry);
        while (direct.find()) validItems.add("earth_xuanxue:" + direct.group(1));
        String pills = source("XuanhuanPills");
        Matcher registeredPill = Pattern.compile("\\bpill\\(XuanhuanPills\\.([A-Z_]+)\\)").matcher(registry);
        while (registeredPill.find()) {
            Matcher id = Pattern.compile("\\b" + registeredPill.group(1)
                    + "\\s*=\\s*new XuanhuanPillItem\\.Pill\\(\\s*\"([a-z0-9_]+)\"").matcher(pills);
            assertTrue(id.find(), "Missing pill declaration: " + registeredPill.group(1));
            validItems.add("earth_xuanxue:" + id.group(1));
        }
        for (String table : List.of("village_supply", "market_stall", "workshop_cache", "shrine_offering", "keeper_camp")) {
            JsonObject loot = json(RESOURCES.resolve("data/earth_xuanxue/loot_table/chests/" + table + ".json"));
            assertEquals("minecraft:chest", loot.get("type").getAsString(), table);
            assertFalse(loot.getAsJsonArray("pools").isEmpty(), table);
            for (JsonElement pool : loot.getAsJsonArray("pools")) {
                assertTrue(pool.getAsJsonObject().has("rolls"), table);
                assertFalse(pool.getAsJsonObject().getAsJsonArray("entries").isEmpty(), table);
                for (JsonElement element : pool.getAsJsonObject().getAsJsonArray("entries")) {
                    JsonObject entry = element.getAsJsonObject();
                    assertEquals("minecraft:item", entry.get("type").getAsString(), table);
                    String item = entry.get("name").getAsString();
                    assertTrue(validItems.contains(item), "Unregistered loot item in " + table + ": " + item);
                    assertTrue(entry.has("functions"), "Missing count function: " + item);
                    assertEquals("minecraft:set_count", entry.getAsJsonArray("functions").get(0)
                            .getAsJsonObject().get("function").getAsString(), item);
                }
            }
        }
    }

    @Test
    void gatherOrbCannotCreateManaFromManaAndEmptyMessagesReportCostFirst() throws Exception {
        String implement = source("SpiritImplementItem");
        String cast = between(implement, "private InteractionResult cast(", "private InteractionResult castGatherOrb(");
        String dispatch = between(cast, "Implement.GATHER_ORB)", "double remainingCharge");
        assertTrue((dispatch.contains("return castGatherOrb(") || dispatch.contains("return this.castGatherOrb(")), "Gather Orb must bypass the general mana fallback");
        assertTrue(Math.max(cast.indexOf("return castGatherOrb("), cast.indexOf("return this.castGatherOrb(")) < cast.indexOf("ArcanaPower.trySpendMana("));
        String gather = between(implement, "private InteractionResult castGatherOrb(", "public void appendHoverText(");
        assertFalse(gather.contains("trySpendMana") || gather.contains("manaFallback"));
        assertTrue(gather.contains("Spirituality.replenishField("));
        assertTrue(gather.contains("gather_orb_chunk") && gather.contains("gather_orb_mixed"));
        Matcher empty = Pattern.compile("Component\\.translatable\\(\"message\\.earth_xuanxue\\.implement\\.empty\",([\\s\\S]*?)\\.withStyle").matcher(implement);
        int messages = 0;
        while (empty.find()) {
            String args = empty.group(1).replaceAll("\\s+", "");
            assertEquals("ArcanaPower.format(effectiveCost),ArcanaPower.format(state.charge()))", args,
                    "Empty implement message must report required qi before remaining qi");
            messages++;
        }
        assertTrue(messages >= 2, "Check both Gather Orb and general implement empty messages");
    }

    @Test
    void veinNodesDoNotRenderSealRingsAndDrySpringStoneCannotCreateFluid() throws Exception {
        String block = source("XuanhuanBlock");
        String vein = between(block, "else if (state.is(XuanhuanEarth.SPIRIT_VEIN_NODE.get()))",
                "else if (state.is(XuanhuanEarth.ARRAY_PILLAR.get())");
        assertFalse(vein.contains("SEAL_RING"), "Natural vein nodes must not look like active formations");
        assertFalse(block.contains("new ItemStack(XuanhuanEarth.SPIRIT_SPRING_BOTTLE"),
                "Dry mineral bedrock must never create bottled spring fluid");
        assertTrue(block.contains("message.earth_xuanxue.spring_stone.scoop_fluid"));
    }

    @Test
    void coreUsesUndepletedFieldWithoutCreditingTheSameQiToItsMachine() throws Exception {
        String core = source("SpiritStoneCoreItem");
        String useOn = between(core, "public InteractionResult useOn(", "public InteractionResult use(");
        assertTrue(useOn.contains("SpiritFieldLedger.availableField(reading.value(), reading.depletion())"));
        assertTrue(useOn.contains("SpiritFieldLedger.extractableAeu(usable, coupling)"));
        assertTrue(useOn.contains("Spirituality.consumeField(level, pos, draw)"));
        assertFalse(useOn.contains("addStoredAeu("), "Extracted qi belongs only to the held core");
    }
}
