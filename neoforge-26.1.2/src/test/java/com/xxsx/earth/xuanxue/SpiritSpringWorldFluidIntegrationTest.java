package com.xxsx.earth.xuanxue;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.component.SolutionComposition;
import com.xxsx.earth.core.fluid.FluidCellMixture;
import com.xxsx.earth.core.fluid.FluidDiffusionSimulator;
import com.xxsx.earth.core.matter.SubstancePhase;
import com.xxsx.earth.core.matter.SubstanceRegistry;
import com.xxsx.earth.core.matter.SubstanceSpec;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpiritSpringWorldFluidIntegrationTest {

    private static final String SOLUTE_SPIRIT_QI = "earth_xuanxue:spirit_qi";

    @Test
    void spiritQiSubstanceIsRegisteredAndDiffusesAcrossWaterWithSeaSalt() {
        SubstanceSpec spec = EarthCoreApi.substances().find(SOLUTE_SPIRIT_QI).orElse(null);
        assertNotNull(spec, "earth_xuanxue:spirit_qi must be present in EarthCoreApi.substances()");
        assertEquals(SubstancePhase.SOLUTE, spec.defaultPhase());
        assertTrue(spec.diffusivityCoeff() > 0.2D, "Spirit Qi must have lively aqueous diffusivity");
        assertTrue(spec.qiAffinity() >= 1.0D, "Spirit Qi must have high Qi affinity");

        FluidDiffusionSimulator sim = new FluidDiffusionSimulator(EarthCoreApi.substances());
        sim.inject(0, 62, 0, SOLUTE_SPIRIT_QI, FluidCellMixture.MAX_PPM, 295);
        for (int i = 0; i < 10; i++) {
            sim.step((x, y, z) -> y == 62 && z == 0 && x >= 0 && x <= 4, 32);
        }
        assertEquals(1_000_000L, sim.totalSolutePpm(SOLUTE_SPIRIT_QI));
        assertTrue(sim.get(1, 62, 0).ppmOf(SOLUTE_SPIRIT_QI) > 0,
                "Spirit Qi poured into water must diffuse into adjacent water blocks");
    }

    @Test
    void continuousPermilleDilutionPreservesCoexistingSolutes() {
        SolutionComposition seaSpirit = new SolutionComposition(
                "minecraft:water",
                Map.of(
                        SOLUTE_SPIRIT_QI, 500,
                        SubstanceRegistry.SALT, 35
                ),
                333,
                295
        );
        SolutionComposition diluted = EarthCoreApi.fluids().diluteWithSolvent(seaSpirit, 333, 293).withVolume(333);
        assertEquals(250, diluted.concentrationOf(SOLUTE_SPIRIT_QI));
        assertEquals(18, diluted.concentrationOf(SubstanceRegistry.SALT));
        assertEquals(333, diluted.volumeMb());
    }

    @Test
    void sourceCodeWiresBucketBlockCompassToWorldFluidEngine() throws Exception {
        Path root = Path.of("src/main/java/com/xxsx/earth/xuanxue");
        String bucket = Files.readString(root.resolve("SpiritSpringBucketItem.java"));
        String block = Files.readString(root.resolve("SpiritSpringFluidBlock.java"));
        String compass = Files.readString(root.resolve("SpiritCompassItem.java"));
        String main = Files.readString(root.resolve("XuanhuanEarth.java"));

        assertTrue(bucket.contains("EarthCoreApi.fluids().injectSolution("),
                "SpiritSpringBucketItem must inject solute into world water via EarthCoreApi.fluids().injectSolution");
        assertTrue(block.contains("EarthCoreApi.substances().register("),
                "SpiritSpringFluidBlock must register spirit_qi metadata in EarthCoreApi.substances()");
        assertTrue(block.contains("EarthCoreApi.fluids().registerImmersionHook("),
                "SpiritSpringFluidBlock must register a world-water SoluteImmersionHook");
        assertTrue(block.contains("EarthCoreApi.fluids().injectSolute("),
                "Standalone SpiritSpringFluidBlock must diffuse into adjacent water via injectSolute");
        assertTrue(block.contains("EarthCoreApi.fluids().extractWorldSolutes("),
                "Bottle scooping from diffused water must deduct solute mass via extractWorldSolutes");
        assertTrue(compass.contains("EarthCoreApi.fluids().sampleWorldFluid("),
                "SpiritCompassItem must inspect live world water composition");
        assertTrue(main.contains("SpiritSpringFluidBlock.registerCoreFluidIntegration()"),
                "XuanhuanEarth constructor must register SpiritSpringFluidBlock core fluid integration");
    }
}
