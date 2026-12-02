package com.xxsx.earth.xuanxue;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.energy.EnergyDomain;
import com.xxsx.earth.core.energy.EnergyInteractionContext;
import com.xxsx.earth.core.energy.EnergyRegistry;
import com.xxsx.earth.core.energy.EnergyTransferResult;
import com.xxsx.earth.core.energy.SimpleEnergyStorage;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class XuanhuanEnergyBridgeTest {
    @Test
    void heavenEarthQiIsHeterogeneousAndRejectsDirectElectricityConversion() {
        XuanhuanEnergyBridge.registerAll();

        var spec = EarthCoreApi.energies().findType(XuanhuanEnergyBridge.HEAVEN_EARTH_QI_ID).orElseThrow();
        assertEquals(EnergyDomain.QI, spec.domain());

        SimpleEnergyStorage qiPool = new SimpleEnergyStorage(XuanhuanEnergyBridge.HEAVEN_EARTH_QI_ID, 2000L);
        qiPool.insert(1000L, false);
        SimpleEnergyStorage battery = new SimpleEnergyStorage(EnergyRegistry.ELECTRICAL_CHARGE_ID, 2000L);
        SimpleEnergyStorage furnaceHeat = new SimpleEnergyStorage(EnergyRegistry.THERMAL_HEAT_ID, 2000L);

        // Direct Qi -> Electricity MUST be rejected
        assertFalse(EarthCoreApi.energyTransfer().transferDirect(qiPool, battery, 100L, false).allowed());
        assertEquals(0L, battery.stored());

        // Contextual Qi -> Electricity MUST also be rejected (no forced converter)
        assertFalse(EarthCoreApi.energyTransfer().interactContextually(
                qiPool, battery, 100L,
                new EnergyInteractionContext("alchemy_furnace", 950.0D, 1.0D, Set.of("alchemy_furnace"), Map.of()),
                false
        ).allowed());
        assertEquals(0L, battery.stored());

        // Qi -> Thermal without alchemy_furnace mechanism MUST be rejected
        assertFalse(EarthCoreApi.energyTransfer().interactContextually(
                qiPool, furnaceHeat, 100L,
                new EnergyInteractionContext("open_air", 293.0D, 1.0D, Set.of(), Map.of()),
                false
        ).allowed());

        // Qi -> Thermal inside alchemy_furnace succeeds with efficiency factor
        EnergyTransferResult furnaceRes = EarthCoreApi.energyTransfer().interactContextually(
                qiPool, furnaceHeat, 100L,
                new EnergyInteractionContext("alchemy_furnace", 950.0D, 1.0D, Set.of("alchemy_furnace"), Map.of()),
                false
        );
        assertTrue(furnaceRes.allowed());
        assertEquals(85L, furnaceRes.targetInserted());
        assertEquals(85L, furnaceHeat.stored());
        assertEquals(900L, qiPool.stored());
    }
}
