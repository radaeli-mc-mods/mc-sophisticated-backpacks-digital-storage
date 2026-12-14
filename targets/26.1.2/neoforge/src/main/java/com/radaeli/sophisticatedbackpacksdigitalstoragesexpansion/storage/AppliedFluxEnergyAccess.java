package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.storage.MEStorage;
import com.glodblock.github.appflux.common.me.key.FluxKey;
import com.glodblock.github.appflux.common.me.key.type.EnergyType;

/**
 * Applied Flux stores FE as an AE2 key in the ME inventory: FE cells and storage buses on external energy blocks
 * both show up there. Loaded only when the {@code appflux} mod is present (BATTERY.md §3).
 */
final class AppliedFluxEnergyAccess {
    private AppliedFluxEnergyAccess() {
    }

    static long extract(MEStorage storage, long amountFe, boolean simulate, IActionSource source) {
        return Math.max(0L, storage.extract(FluxKey.of(EnergyType.FE), amountFe, simulate ? Actionable.SIMULATE : Actionable.MODULATE, source));
    }

    static long insert(MEStorage storage, long amountFe, boolean simulate, IActionSource source) {
        return Math.max(0L, storage.insert(FluxKey.of(EnergyType.FE), amountFe, simulate ? Actionable.SIMULATE : Actionable.MODULATE, source));
    }
}
