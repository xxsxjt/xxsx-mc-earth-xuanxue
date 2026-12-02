package com.xxsx.earth.xuanxue;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.energy.ContextualEnergyInteraction;
import com.xxsx.earth.core.energy.EnergyConservationPolicy;
import com.xxsx.earth.core.energy.EnergyDomain;
import com.xxsx.earth.core.energy.EnergyRegistry;
import com.xxsx.earth.core.energy.EnergyTypeSpec;

import java.util.Set;

/**
 * Registers Earth: Xuanxue's Heaven-Earth Spiritual Qi onto Earth Core's heterogeneous Energy SPI.
 * <p>
 * Spiritual Qi is an ambient cultivation field distinct from electricity, mana, and faith.
 * No universal Qi-to-Electricity converter is registered; only physically/lore-grounded contextual
 * interactions (such as spirit-flame heating of an alchemy furnace or steam boiler) are permitted.
 */
public final class XuanhuanEnergyBridge {
    public static final String HEAVEN_EARTH_QI_ID = "earth_xuanxue:heaven_earth_qi";
    public static final String SPIRIT_FLAME_BOILER_INTERACTION_ID = "earth_xuanxue:spirit_flame_boiler_heating";

    private XuanhuanEnergyBridge() {}

    public static void registerAll() {
        EarthCoreApi.energies().registerType(new EnergyTypeSpec(
                HEAVEN_EARTH_QI_ID,
                EnergyDomain.QI,
                "AEU",
                EnergyConservationPolicy.AMBIENT_FIELD,
                0x3CE8D4,
                "energy.earth_xuanxue.heaven_earth_qi",
                Set.of("qi", "spiritual_vein", "cultivation")
        ));

        EarthCoreApi.energyInteractions().register(new ContextualEnergyInteraction(
                SPIRIT_FLAME_BOILER_INTERACTION_ID,
                HEAVEN_EARTH_QI_ID,
                EnergyRegistry.THERMAL_HEAT_ID,
                "alchemy_furnace",
                "energy.interaction.earth_xuanxue.spirit_flame_boiler_heating",
                (amount, ctx) -> {
                    double eff = ctx.matchesMechanism("alchemy_furnace") ? 0.85D : 0.65D;
                    return Math.max(0L, Math.round(amount * eff * ctx.couplingEfficiency()));
                }
        ));
    }
}
