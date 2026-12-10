package com.xxsx.earth.xuanxue.settlement;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.world.level.block.entity.SignText;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettlementWorldgenSignSafetyTest {

    @Test
    void settlementSignBuilderProducesGlowingFourLineTextForAllFiveTypes() {
        List<String> titles = List.of("「散修坊市」", "「灵泉村」", "「宗门前哨」", "「山灵古祠」", "「御兽营地」");
        for (String title : titles) {
            SignText built = SettlementSignHelper.buildSettlementSignText(new SignText(), title);
            assertTrue(built.hasGlowingText(), "Signpost must glow for " + title);
            assertEquals("—— 修行聚落 ——", built.getMessage(0, false).getString());
            assertEquals(title, built.getMessage(1, false).getString());
            assertEquals("灵气聚汇之地", built.getMessage(2, false).getString());
            assertEquals("Earth: Xuanxue", built.getMessage(3, false).getString());
        }
    }

    @Test
    void compiledBytecodeAndSourceGuardWorldgenSignNullLevelAndWaystonesHalf() throws Exception {
        Path classesRoot = Path.of("build/classes/java/main");
        String featBytes = new String(
                Files.readAllBytes(classesRoot.resolve("com/xxsx/earth/xuanxue/settlement/XuanhuanSettlementFeature.class")),
                StandardCharsets.ISO_8859_1);
        String helperBytes = new String(
                Files.readAllBytes(classesRoot.resolve("com/xxsx/earth/xuanxue/settlement/SettlementSignHelper.class")),
                StandardCharsets.ISO_8859_1);

        assertFalse(featBytes.contains("setText"),
                "XuanhuanSettlementFeature bytecode must never call SignBlockEntity.setText directly");
        assertFalse(featBytes.contains("SettlementSignHelper") || featBytes.contains("SPRUCE_SIGN"),
                "Settlement worldgen must never create or update standalone wooden signs");
        assertTrue(featBytes.contains("setBlockEntityLootTable"),
                "Settlement containers must expose standard loot tables for Lootr");
        assertTrue(helperBytes.contains("hasLevel") && helperBytes.contains("loadCustomOnly")
                        && helperBytes.contains("DIRECT_CODEC") && helperBytes.contains("TagValueInput"),
                "SettlementSignHelper bytecode must guard hasLevel() and fall back to SignText.DIRECT_CODEC + loadCustomOnly()");

        String featSrc = Files.readString(Path.of(
                "src/main/java/com/xxsx/earth/xuanxue/settlement/XuanhuanSettlementFeature.java"));
        assertTrue(featSrc.contains("DoubleBlockHalf.LOWER") && featSrc.contains("DoubleBlockHalf.UPPER"),
                "Waystones soft-compat must place both LOWER and UPPER halves");
        assertFalse(featSrc.contains("Blocks.SPRUCE_SIGN") || featSrc.contains("SettlementSignHelper"));
        String spring = featSrc.substring(featSrc.indexOf("private static void spring("),
                featSrc.indexOf("private static void terrace("));
        assertFalse(spring.contains("SPIRIT_VEIN_NODE"), "Keep the spring slab rim clean");
        assertTrue(spring.contains("SPIRIT_SPRING_STONE") && spring.contains("SMOOTH_STONE_SLAB"));
        String waystone = featSrc.substring(featSrc.indexOf("private static BlockPos findOpenWaystoneSpot("),
                featSrc.indexOf("private static void spawnSettlementResidents("));
        assertTrue(waystone.contains("level.ensureCanWrite(pos)")
                        && waystone.contains("level.ensureCanWrite(pos.above())")
                        && waystone.contains("level.ensureCanWrite(wsPos)")
                        && waystone.contains("level.ensureCanWrite(wsPos.above())"),
                "Both Waystone halves must remain inside writable worldgen bounds");
        assertTrue(waystone.contains("EarthCoreApi.compat().isWaystonesLoaded()"));
        assertTrue(waystone.contains("findNearestSettlementMarker(level, anchorPos, 8).orElse(anchorPos)"));
        assertTrue(featSrc.contains("if (!level.ensureCanWrite(pos)) return;") || featSrc.contains("if (level.ensureCanWrite(pos))"));
        assertTrue(featSrc.contains("RandomizableContainer.setBlockEntityLootTable(level, random, pos, lootTable)"));
        assertFalse(featSrc.contains("container.setItem(") || featSrc.contains("stock(")
                || featSrc.contains("randomTradeStack(") || featSrc.contains("sealed("));

        String buildGradle = Files.readString(Path.of("build.gradle"));
        String modsToml = Files.readString(Path.of("src/main/resources/META-INF/neoforge.mods.toml"));
        assertTrue(buildGradle.contains("version = '0.12.1'"), "build.gradle must be 0.11.0");
        assertTrue(modsToml.contains("version=\"0.12.1\""), "neoforge.mods.toml must match 0.11.0");
        for (String removed : List.of(
                "grainfast_pill_simple.json", "nightsight_pill_simple.json",
                "fire_talisman_crafting.json", "wind_talisman_crafting.json", "seal_talisman_crafting.json",
                "spirit_crystal_shard.json", "spirit_crystal_shard_from_earth_catalyst.json")) {
            assertFalse(Files.exists(Path.of("src/main/resources/data/earth_xuanxue/recipe/" + removed)),
                    "Stage 9 bypass recipe must stay removed: " + removed);
        }
    }
}
