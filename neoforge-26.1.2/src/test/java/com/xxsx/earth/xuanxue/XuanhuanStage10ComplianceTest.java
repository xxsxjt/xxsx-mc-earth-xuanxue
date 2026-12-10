package com.xxsx.earth.xuanxue;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class XuanhuanStage10ComplianceTest {

    @Test
    void versionSyncedTo0111() throws IOException {
        assertTrue(Files.readString(Path.of("build.gradle"), StandardCharsets.UTF_8).contains("version = '0.12.3'"));
        assertTrue(Files.readString(Path.of("src/main/resources/META-INF/neoforge.mods.toml"), StandardCharsets.UTF_8)
                .contains("version=\"0.12.3\""));
    }

    @Test
    void section73ZeroBadMatAndZeroLangDups() throws IOException {
        List<String> forbidden = List.of(
                "minecraft:redstone", "minecraft:diamond", "minecraft:netherite",
                "minecraft:blaze_rod", "minecraft:blaze_powder", "minecraft:nether_star",
                "minecraft:ender_pearl", "minecraft:glowstone"
        );
        try (Stream<Path> s = Files.list(Path.of("src/main/resources/data/earth_xuanxue/recipe"))) {
            for (Path p : s.filter(f -> f.toString().endsWith(".json")).toList()) {
                String txt = Files.readString(p, StandardCharsets.UTF_8);
                for (String bad : forbidden) {
                    assertFalse(txt.contains(bad), "Forbidden shortcut " + bad + " in " + p.getFileName());
                }
            }
        }
        for (String lang : List.of("en_us", "zh_cn")) {
            JsonObject obj = JsonParser.parseString(
                    Files.readString(Path.of("src/main/resources/assets/earth_xuanxue/lang/" + lang + ".json"),
                            StandardCharsets.UTF_8)).getAsJsonObject();
            for (String k : obj.keySet()) {
                if (k.startsWith("item.earth_xuanxue.")) {
                    assertFalse(obj.has("block." + k.substring("item.".length())), "[LANG-DUP-NAME] " + k);
                }
            }
        }
    }

    @Test
    void section75ZeroNoopRendererAndJeiPresent() throws IOException {
        try (Stream<Path> s = Files.walk(Path.of("src/main/java"))) {
            for (Path p : s.filter(f -> f.toString().endsWith(".java")).toList()) {
                String txt = Files.readString(p, StandardCharsets.UTF_8);
                assertFalse(txt.contains("NoopRenderer"), "NoopRenderer found in " + p);
            }
        }
        assertTrue(Files.isRegularFile(
                Path.of("src/main/java/com/xxsx/earth/xuanxue/integration/jei/XuanhuanJeiPlugin.java")));
    }
}
