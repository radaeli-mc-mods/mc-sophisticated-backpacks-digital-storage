package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.config;

import net.minecraftforge.common.ForgeConfigSpec;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.energy.EnergyTransferPlanner;

/** Server configuration of Remote Battery (docs/upgrades/BATTERY.md, decision D5). */
public final class RemoteBatteryConfig {
    public static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.DoubleValue NETWORK_RESERVE_RATIO;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("remoteBattery");
        NETWORK_RESERVE_RATIO = builder.comment(
                "Fraction of a linked network's own power capacity that Remote Battery never drains (anti-blackout floor). Energy kept in network storage (FE cells, Integrated Dynamics batteries) has no reserve.")
                .defineInRange("networkReserveRatio", EnergyTransferPlanner.DEFAULT_NETWORK_RESERVE_RATIO, 0.0D, 1.0D);
        builder.pop();
        SPEC = builder.build();
    }

    private RemoteBatteryConfig() {
    }

    public static double networkReserveRatio() {
        return SPEC.isLoaded() ? NETWORK_RESERVE_RATIO.get() : EnergyTransferPlanner.DEFAULT_NETWORK_RESERVE_RATIO;
    }
}
