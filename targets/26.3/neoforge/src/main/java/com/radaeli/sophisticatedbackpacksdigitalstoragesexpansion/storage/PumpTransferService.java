package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

import net.neoforged.neoforge.fluids.FluidStack;

/** Bounded, component-preserving transfers with persisted ownership of every extracted amount. */
public final class PumpTransferService {
    private PumpTransferService() {}

    public static List<FluidStack> candidates(FluidTanks source, int maximum, Predicate<FluidStack> filter) {
        int limit = Math.min(maximum, PumpFluidHandlerFacade.MAX_OPERATION_MB);
        List<FluidStack> candidates = new ArrayList<>();
        Set<FluidStorageKey> seen = new HashSet<>();
        if (limit <= 0) return candidates;
        // Some source capabilities implement drain(int) without exposing their contents as tanks.
        addCandidate(candidates, seen, source.drain(limit, FluidTanks.Action.SIMULATE), filter);
        for (int tank = 0; tank < source.getTanks(); tank++) {
            FluidStack contents = source.getFluidInTank(tank);
            if (contents.isEmpty()) continue;
            FluidStack candidate = source.drain(contents.copyWithAmount(limit), FluidTanks.Action.SIMULATE);
            addCandidate(candidates, seen, candidate, filter);
        }
        return candidates;
    }

    private static void addCandidate(List<FluidStack> result, Set<FluidStorageKey> seen, FluidStack candidate,
            Predicate<FluidStack> filter) {
        if (!candidate.isEmpty() && filter.test(candidate) && seen.add(FluidStorageKey.of(candidate))) {
            result.add(candidate.copy());
        }
    }

    /** Returns true once the source changed, even if delivery leaves a pending reservation. */
    public static boolean transfer(FluidTanks source, FluidTanks destination, int maximum, int minimum,
            Predicate<FluidStack> filter, Consumer<FluidStack> persist, boolean restoreSource) {
        return transfer(source, destination, maximum, minimum, filter, persist, restoreSource, () -> {});
    }

    public static boolean transfer(FluidTanks source, FluidTanks destination, int maximum, int minimum,
            Predicate<FluidStack> filter, Consumer<FluidStack> persist, boolean restoreSource, Runnable inFlight) {
        return transfer(source, destination, maximum, minimum, filter, persist, restoreSource, inFlight,
                "backend=unspecified, endpoint=unspecified");
    }

    public static boolean transfer(FluidTanks source, FluidTanks destination, int maximum, int minimum,
            Predicate<FluidStack> filter, Consumer<FluidStack> persist, boolean restoreSource, Runnable inFlight, String context) {
        for (FluidStack candidate : candidates(source, maximum, filter)) {
            int accepted = Math.clamp(destination.fill(candidate.copy(), FluidTanks.Action.SIMULATE),
                    0, candidate.getAmount());
            if (accepted < minimum) continue;
            FluidStack extracted = source.drain(candidate.copyWithAmount(accepted), FluidTanks.Action.EXECUTE);
            if (extracted.isEmpty()) continue;
            var delivered = FluidDelivery.fill(destination, extracted, persist, inFlight, context);
            if (delivered.uncertain()) return true;
            FluidStack remainder = delivered.remainder();
            if (restoreSource && !remainder.isEmpty()) {
                FluidDelivery.fill(source, remainder, persist, inFlight, context);
            }
            return true;
        }
        return false;
    }
}
