package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.neoforged.neoforge.fluids.FluidStack;

/** Operation-local routing; both sources must provide the same fluid and components. */
public final class PumpStorageRouter implements FluidTanks {
    private final FluidTanks remote;
    private final List<FluidTanks> ordered;
    private boolean usedRemoteExtraction;
    private Consumer<FluidStack> extractionListener = ignored -> {};

    public PumpStorageRouter(FluidTanks remote, FluidTanks local, boolean networkFirst) {
        this.remote = remote;
        List<FluidTanks> handlers = new ArrayList<>(2);
        if (networkFirst && remote != null) handlers.add(remote);
        if (local != null) handlers.add(local);
        if (!networkFirst && remote != null) handlers.add(remote);
        ordered = List.copyOf(handlers);
    }

    public boolean isAvailable() { return !ordered.isEmpty(); }
    public boolean hasRemote() { return remote != null; }
    public boolean usedRemoteExtraction() { return usedRemoteExtraction; }

    public void onExtraction(Consumer<FluidStack> listener) { extractionListener = listener; }

    @Override
    public int getTanks() {
        return ordered.stream().mapToInt(FluidTanks::getTanks).sum();
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        if (tank < 0) return FluidStack.EMPTY;
        for (FluidTanks handler : ordered) {
            if (tank < handler.getTanks()) return handler.getFluidInTank(tank).copy();
            tank -= handler.getTanks();
        }
        return FluidStack.EMPTY;
    }

    @Override
    public int getTankCapacity(int tank) {
        if (tank < 0) return 0;
        for (FluidTanks handler : ordered) {
            if (tank < handler.getTanks()) return handler.getTankCapacity(tank);
            tank -= handler.getTanks();
        }
        return 0;
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        if (tank < 0) return false;
        for (FluidTanks handler : ordered) {
            if (tank < handler.getTanks()) return handler.isFluidValid(tank, stack);
            tank -= handler.getTanks();
        }
        return false;
    }

    List<com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.transfer.CheckpointedDelivery.Step<FluidStack>> deliverySteps() {
        return ordered.stream().map(handler -> FluidDelivery.step(handler == remote ? "remote" : "backpack", handler)).toList();
    }

    @Override
    public int fill(FluidStack resource, Action action) {
        int requested = Math.min(resource.getAmount(), PumpFluidHandlerFacade.MAX_OPERATION_MB);
        int accepted = 0;
        for (FluidTanks handler : ordered) {
            if (accepted >= requested) break;
            FluidStack offer = resource.copyWithAmount(requested - accepted);
            accepted += Math.clamp(handler.fill(offer, action), 0, offer.getAmount());
        }
        return accepted;
    }

    @Override
    public FluidStack drain(FluidStack resource, Action action) {
        if (resource.isEmpty()) return FluidStack.EMPTY;
        int requested = Math.min(resource.getAmount(), PumpFluidHandlerFacade.MAX_OPERATION_MB);
        int extracted = 0;
        if (action.execute()) usedRemoteExtraction = false;
        for (FluidTanks handler : ordered) {
            if (extracted >= requested) break;
            FluidStack part = handler.drain(resource.copyWithAmount(requested - extracted), action);
            if (part.isEmpty()) continue;
            if (!FluidStack.isSameFluidSameComponents(resource, part) || part.getAmount() > requested - extracted) {
                throw new IllegalStateException("Pump source returned a different fluid or exceeded its offer");
            }
            extracted += part.getAmount();
            if (action.execute() && handler == remote) usedRemoteExtraction = true;
            // Persist the known amount before invoking a second storage backend.
            if (action.execute()) extractionListener.accept(resource.copyWithAmount(extracted));
        }
        return extracted == 0 ? FluidStack.EMPTY : resource.copyWithAmount(extracted);
    }

    @Override
    public FluidStack drain(int maxDrain, Action action) {
        if (maxDrain <= 0) return FluidStack.EMPTY;
        for (FluidTanks handler : ordered) {
            FluidStack candidate = handler.drain(Math.min(maxDrain, PumpFluidHandlerFacade.MAX_OPERATION_MB),
                    Action.SIMULATE);
            if (!candidate.isEmpty()) return drain(candidate.copyWithAmount(maxDrain), action);
        }
        return FluidStack.EMPTY;
    }
}
