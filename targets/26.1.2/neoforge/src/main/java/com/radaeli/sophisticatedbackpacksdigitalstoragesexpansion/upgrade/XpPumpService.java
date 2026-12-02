package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.IntConsumer;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.p3pp3rf1y.sophisticatedcore.init.ModFluids;
import net.p3pp3rf1y.sophisticatedcore.upgrades.xppump.AutomationDirection;
import net.p3pp3rf1y.sophisticatedcore.util.InventoryHelper;
import net.p3pp3rf1y.sophisticatedcore.util.XpHelper;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.DeliveryDiagnostics;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.FluidStorageAccess;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.FluidStorageAdapterRegistry;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.FluidStorageAmount;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.FluidStorageConnection;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.FluidStorageKey;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.FluidStorageTarget;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.FluidTransferGuard;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.LocalFluidAccess;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.SourceLocation;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.xp.XpTransferPlanner;

/** Server-side XP transfer and Mending coordinator for Remote XP Pump (NeoForge 26.1.2). */
public final class XpPumpService {
    private static final int COOLDOWN_TICKS = 5;
    private static final int PAUSED_COOLDOWN_TICKS = 40;

    private record DamagedItemSlot(ResourceHandler<ItemResource> handler, int slot, ItemStack stack) {
    }

    private XpPumpService() {
    }

    static void tick(RemoteXpPumpUpgradeWrapper wrapper, Entity entity, Level level, BlockPos pos) {
        if (!isInstalled(wrapper)) {
            return;
        }
        if (wrapper.getPendingState().orElse(null) == XpFluidReservation.State.IN_FLIGHT) {
            return;
        }
        if (!(entity instanceof ServerPlayer player) || !validPlayer(player)) {
            wrapper.setOperationCooldown(level, PAUSED_COOLDOWN_TICKS);
            return;
        }
        SourceLocation source = new SourceLocation(level.dimension(), entity.position());
        UUID contents = wrapper.getStorageWrapper().getContentsUuid().orElse(null);
        try (FluidTransferGuard ignored = contents == null ? null : FluidTransferGuard.blockExternalAccess(contents)) {
            if (wrapper.hasPendingReservation()) {
                recover(wrapper, player, level.registryAccess(), source);
                wrapper.setOperationCooldown(level, COOLDOWN_TICKS);
                return;
            }
            if (!wrapper.isEnabled()) {
                wrapper.setOperationCooldown(level, PAUSED_COOLDOWN_TICKS);
                return;
            }
            AutomationDirection direction = wrapper.getDirection();
            boolean shouldStore = (direction == AutomationDirection.INPUT || direction == AutomationDirection.KEEP)
                    && (wrapper.getLevel() < player.experienceLevel
                    || (wrapper.getLevel() == player.experienceLevel && player.experienceProgress > 0.0F));
            boolean shouldTake = (direction == AutomationDirection.OUTPUT || direction == AutomationDirection.KEEP)
                    && wrapper.getLevel() > player.experienceLevel;

            if (shouldStore) {
                long pointsToStore = pointsToStoreForLevel(player, wrapper.getLevel());
                if (pointsToStore > 0L) {
                    FluidStorageConnection conn = FluidStorageAdapterRegistry.connect(player, wrapper.getEndpoint(),
                            source, FluidStorageAccess.INSERT);
                    if (conn.status() == FluidStorageConnection.Status.UNSUPPORTED_FLUIDS) {
                        wrapper.setOperationCooldown(level, PAUSED_COOLDOWN_TICKS);
                        return;
                    }
                    storePoints(wrapper, player, conn.target().orElse(null), localFluidHandler(wrapper),
                            pointsToStore, pts -> player.giveExperiencePoints(-pts));
                }
            } else if (shouldTake) {
                long pointsToTake = pointsToTakeForLevel(player, wrapper.getLevel());
                if (pointsToTake > 0L) {
                    FluidStorageConnection conn = FluidStorageAdapterRegistry.connect(player, wrapper.getEndpoint(),
                            source, FluidStorageAccess.EXTRACT);
                    if (conn.status() == FluidStorageConnection.Status.UNSUPPORTED_FLUIDS) {
                        wrapper.setOperationCooldown(level, PAUSED_COOLDOWN_TICKS);
                        return;
                    }
                    takePoints(wrapper, player, level.registryAccess(), source, conn.target().orElse(null),
                            localFluidHandler(wrapper), pointsToTake, player::giveExperiencePoints);
                }
            }

            if (!wrapper.hasPendingReservation() && wrapper.shouldMendItems()
                    && Boolean.TRUE.equals(wrapper.getXpPumpUpgradeConfig().mendingOn.get())) {
                mendRandomItem(wrapper, player, level.registryAccess(), source);
            }
        }
        wrapper.setOperationCooldown(level, COOLDOWN_TICKS);
    }

    static void storeLevels(RemoteXpPumpUpgradeWrapper wrapper, UpgradeOperationContext context) {
        int targetLevel = Math.max(0, context.player().experienceLevel - wrapper.getLevelsToStore());
        runManualStore(wrapper, context, pointsToStoreForLevel(context.player(), targetLevel));
    }

    static void storeAll(RemoteXpPumpUpgradeWrapper wrapper, UpgradeOperationContext context) {
        runManualStore(wrapper, context, playerTotalExperienceLong(context.player()));
    }

    static void takeLevels(RemoteXpPumpUpgradeWrapper wrapper, UpgradeOperationContext context) {
        int targetLevel = Math.max(0, context.player().experienceLevel + wrapper.getLevelsToTake());
        runManualTake(wrapper, context, pointsToTakeForLevel(context.player(), targetLevel));
    }

    static void takeAll(RemoteXpPumpUpgradeWrapper wrapper, UpgradeOperationContext context) {
        runManualTake(wrapper, context, Long.MAX_VALUE / XpTransferPlanner.MB_PER_XP);
    }

    private static void runManualStore(RemoteXpPumpUpgradeWrapper wrapper, UpgradeOperationContext context,
            long points) {
        ServerPlayer player = context.player();
        if (!validPlayer(player) || !isInstalled(wrapper) || !wrapper.isEnabled()) {
            return;
        }
        if (wrapper.getPendingState().orElse(null) == XpFluidReservation.State.IN_FLIGHT) {
            return;
        }
        HolderLookup.Provider registries = player.level().registryAccess();
        UUID contents = wrapper.getStorageWrapper().getContentsUuid().orElse(null);
        try (FluidTransferGuard ignored = contents == null ? null : FluidTransferGuard.blockExternalAccess(contents)) {
            if (wrapper.hasPendingReservation()) {
                recover(wrapper, player, registries, context.source());
                return;
            }
            if (points <= 0L) {
                return;
            }
            FluidStorageConnection conn = FluidStorageAdapterRegistry.connect(player, wrapper.getEndpoint(),
                    context.source(), FluidStorageAccess.INSERT);
            if (conn.status() == FluidStorageConnection.Status.UNSUPPORTED_FLUIDS) {
                return;
            }
            storePoints(wrapper, player, conn.target().orElse(null), localFluidHandler(wrapper), points,
                    pts -> player.giveExperiencePoints(-pts));
        }
    }

    private static void runManualTake(RemoteXpPumpUpgradeWrapper wrapper, UpgradeOperationContext context,
            long points) {
        ServerPlayer player = context.player();
        if (!validPlayer(player) || !isInstalled(wrapper) || !wrapper.isEnabled()) {
            return;
        }
        if (wrapper.getPendingState().orElse(null) == XpFluidReservation.State.IN_FLIGHT) {
            return;
        }
        HolderLookup.Provider registries = player.level().registryAccess();
        UUID contents = wrapper.getStorageWrapper().getContentsUuid().orElse(null);
        try (FluidTransferGuard ignored = contents == null ? null : FluidTransferGuard.blockExternalAccess(contents)) {
            if (wrapper.hasPendingReservation()) {
                recover(wrapper, player, registries, context.source());
                return;
            }
            if (points <= 0L) {
                return;
            }
            FluidStorageConnection conn = FluidStorageAdapterRegistry.connect(player, wrapper.getEndpoint(),
                    context.source(), FluidStorageAccess.EXTRACT);
            if (conn.status() == FluidStorageConnection.Status.UNSUPPORTED_FLUIDS) {
                return;
            }
            takePoints(wrapper, player, registries, context.source(), conn.target().orElse(null),
                    localFluidHandler(wrapper), points, player::giveExperiencePoints);
        }
    }

    static long storePoints(RemoteXpPumpUpgradeWrapper wrapper, ServerPlayer player, FluidStorageTarget remote,
            IFluidHandler local, long pointsToStore, IntConsumer deductPoints) {
        long remainingMb = XpTransferPlanner.pointsToMb(pointsToStore);
        if (remainingMb < XpTransferPlanner.MB_PER_XP) {
            return 0L;
        }
        boolean networkFirst = wrapper.getSourcePriority() == SourcePriority.NETWORK_FIRST;
        long totalStoredPoints = 0L;
        for (int pass = 0; pass < 2 && remainingMb >= XpTransferPlanner.MB_PER_XP; pass++) {
            boolean useRemote = (pass == 0) == networkFirst;
            if (useRemote && remote != null) {
                long stored = storeIntoRemote(remote, player, remainingMb, deductPoints);
                totalStoredPoints += stored;
                remainingMb -= stored * XpTransferPlanner.MB_PER_XP;
            } else if (!useRemote && local != null) {
                long stored = storeIntoLocal(local, remainingMb, deductPoints);
                totalStoredPoints += stored;
                remainingMb -= stored * XpTransferPlanner.MB_PER_XP;
            }
        }
        return totalStoredPoints;
    }

    private static long storeIntoRemote(FluidStorageTarget remote, ServerPlayer player, long remainingMb,
            IntConsumer deductPoints) {
        List<FluidStorageKey> candidates = new ArrayList<>();
        List<XpTransferPlanner.FluidCandidate<FluidStorageKey>> existing = new ArrayList<>();
        List<FluidStorageAmount> available = remote.getAvailableFluids(player);
        for (int i = 0; i < available.size(); i++) {
            FluidStorageAmount entry = available.get(i);
            if (isExperienceFluid(entry.key().toStack(1))) {
                existing.add(new XpTransferPlanner.FluidCandidate<>(entry.key(), entry.amountMb(), i));
            }
        }
        for (var ordered : XpTransferPlanner.orderExistingXpFluidsForCombine(existing)) {
            candidates.add(ordered.key());
        }
        FluidStorageKey xpStillKey = FluidStorageKey.of(new FluidStack(ModFluids.XP_STILL.get(), 1));
        if (!candidates.contains(xpStillKey)) {
            candidates.add(xpStillKey);
        }

        long totalPointsStored = 0L;
        long leftMb = XpTransferPlanner.alignDownToPointMb(remainingMb);
        for (FluidStorageKey key : candidates) {
            while (leftMb >= XpTransferPlanner.MB_PER_XP) {
                int chunkMb = XpTransferPlanner.nextChunkMb(leftMb);
                if (chunkMb <= 0) {
                    break;
                }
                long simulated = remote.simulateInsert(key.toStack(chunkMb), player);
                int alignedOffer = XpTransferPlanner.alignDownToPointMb((int) Math.min(chunkMb, simulated));
                if (alignedOffer < XpTransferPlanner.MB_PER_XP) {
                    break;
                }
                FluidStack remainder = remote.insert(key.toStack(alignedOffer), player);
                int acceptedMb = alignedOffer - (remainder.isEmpty() ? 0 : remainder.getAmount());
                int acceptedPoints = (int) XpTransferPlanner.mbToWholePoints(acceptedMb);
                if (acceptedPoints <= 0) {
                    break;
                }
                deductPoints.accept(acceptedPoints);
                totalPointsStored += acceptedPoints;
                leftMb -= (long) acceptedPoints * XpTransferPlanner.MB_PER_XP;
                if (acceptedMb < alignedOffer || simulated < chunkMb) {
                    break;
                }
            }
        }
        return totalPointsStored;
    }

    private static long storeIntoLocal(IFluidHandler local, long remainingMb, IntConsumer deductPoints) {
        List<FluidStack> candidates = new ArrayList<>();
        List<XpTransferPlanner.FluidCandidate<FluidStack>> existing = new ArrayList<>();
        for (int tank = 0; tank < local.getTanks(); tank++) {
            FluidStack stack = local.getFluidInTank(tank);
            if (!stack.isEmpty() && isExperienceFluid(stack)) {
                existing.add(new XpTransferPlanner.FluidCandidate<>(stack.copyWithAmount(1), stack.getAmount(), tank));
            }
        }
        for (var ordered : XpTransferPlanner.orderExistingXpFluidsForCombine(existing)) {
            candidates.add(ordered.key());
        }
        FluidStack xpStill = new FluidStack(ModFluids.XP_STILL.get(), 1);
        if (candidates.stream().noneMatch(c -> FluidStack.isSameFluidSameComponents(c, xpStill))) {
            candidates.add(xpStill);
        }

        long totalPointsStored = 0L;
        long leftMb = XpTransferPlanner.alignDownToPointMb(remainingMb);
        for (FluidStack unit : candidates) {
            while (leftMb >= XpTransferPlanner.MB_PER_XP) {
                int chunkMb = XpTransferPlanner.nextChunkMb(leftMb);
                if (chunkMb <= 0) {
                    break;
                }
                int simulated = local.fill(unit.copyWithAmount(chunkMb), IFluidHandler.FluidAction.SIMULATE);
                int alignedOffer = XpTransferPlanner.alignDownToPointMb(Math.min(chunkMb, simulated));
                if (alignedOffer < XpTransferPlanner.MB_PER_XP) {
                    break;
                }
                int acceptedMb = local.fill(unit.copyWithAmount(alignedOffer), IFluidHandler.FluidAction.EXECUTE);
                int acceptedPoints = (int) XpTransferPlanner.mbToWholePoints(acceptedMb);
                if (acceptedPoints <= 0) {
                    break;
                }
                deductPoints.accept(acceptedPoints);
                totalPointsStored += acceptedPoints;
                leftMb -= (long) acceptedPoints * XpTransferPlanner.MB_PER_XP;
                if (acceptedMb < alignedOffer || simulated < chunkMb) {
                    break;
                }
            }
        }
        return totalPointsStored;
    }

    static long takePoints(RemoteXpPumpUpgradeWrapper wrapper, ServerPlayer player, HolderLookup.Provider registries,
            SourceLocation source, FluidStorageTarget remote, IFluidHandler local, long pointsToTake,
            IntConsumer grantPoints) {
        long remainingMb = XpTransferPlanner.pointsToMb(pointsToTake);
        if (remainingMb < XpTransferPlanner.MB_PER_XP) {
            return 0L;
        }
        boolean networkFirst = wrapper.getSourcePriority() == SourcePriority.NETWORK_FIRST;
        long totalGrantedPoints = 0L;
        for (int pass = 0; pass < 2 && remainingMb >= XpTransferPlanner.MB_PER_XP && !wrapper.hasPendingReservation(); pass++) {
            boolean useRemote = (pass == 0) == networkFirst;
            if (useRemote && remote != null) {
                long granted = takeFromRemote(wrapper, player, registries, source, remote, remainingMb, grantPoints);
                totalGrantedPoints += granted;
                remainingMb -= granted * XpTransferPlanner.MB_PER_XP;
            } else if (!useRemote && local != null) {
                long granted = takeFromLocal(wrapper, player, registries, source, local, remainingMb, grantPoints);
                totalGrantedPoints += granted;
                remainingMb -= granted * XpTransferPlanner.MB_PER_XP;
            }
        }
        return totalGrantedPoints;
    }

    private static long takeFromRemote(RemoteXpPumpUpgradeWrapper wrapper, ServerPlayer player,
            HolderLookup.Provider registries, SourceLocation source, FluidStorageTarget remote, long remainingMb,
            IntConsumer grantPoints) {
        long totalGrantedPoints = 0L;
        long leftMb = XpTransferPlanner.alignDownToPointMb(remainingMb);
        List<FluidStorageAmount> available = remote.getAvailableFluids(player);
        for (FluidStorageAmount entry : available) {
            if (leftMb < XpTransferPlanner.MB_PER_XP || wrapper.hasPendingReservation()) {
                break;
            }
            FluidStack unit = entry.key().toStack(1);
            if (!isExperienceFluid(unit) || !XpFluidReservation.canEncode(unit, registries)) {
                continue;
            }
            while (leftMb >= XpTransferPlanner.MB_PER_XP) {
                int chunkMb = XpTransferPlanner.nextChunkMb(leftMb);
                long simulated = remote.simulateExtract(entry.key(), chunkMb, player);
                int alignedRequest = XpTransferPlanner.alignDownToPointMb((int) Math.min(chunkMb, simulated));
                if (alignedRequest < XpTransferPlanner.MB_PER_XP) {
                    break;
                }
                FluidStack extracted = remote.extract(entry.key(), alignedRequest, player);
                if (extracted.isEmpty()) {
                    break;
                }
                int extractedMb = extracted.getAmount();
                wrapper.reserveFluid(extracted, extractedMb, true, registries);
                int grantedPoints = (int) XpTransferPlanner.mbToWholePoints(extractedMb);
                if (grantedPoints > 0) {
                    grantPoints.accept(grantedPoints);
                    totalGrantedPoints += grantedPoints;
                    leftMb -= (long) grantedPoints * XpTransferPlanner.MB_PER_XP;
                }
                long leftoverMb = extractedMb - (long) grantedPoints * XpTransferPlanner.MB_PER_XP;
                if (leftoverMb <= 0L) {
                    wrapper.clearPendingFluid();
                } else {
                    wrapper.updatePendingAmount(leftoverMb);
                    recover(wrapper, player, registries, source);
                    break;
                }
                if (extractedMb < alignedRequest || simulated < chunkMb) {
                    break;
                }
            }
        }
        return totalGrantedPoints;
    }

    private static long takeFromLocal(RemoteXpPumpUpgradeWrapper wrapper, ServerPlayer player,
            HolderLookup.Provider registries, SourceLocation source, IFluidHandler local, long remainingMb,
            IntConsumer grantPoints) {
        long totalGrantedPoints = 0L;
        long leftMb = XpTransferPlanner.alignDownToPointMb(remainingMb);
        for (int tank = 0; tank < local.getTanks(); tank++) {
            if (leftMb < XpTransferPlanner.MB_PER_XP || wrapper.hasPendingReservation()) {
                break;
            }
            FluidStack stack = local.getFluidInTank(tank);
            if (stack.isEmpty() || !isExperienceFluid(stack) || !XpFluidReservation.canEncode(stack, registries)) {
                continue;
            }
            FluidStack unit = stack.copyWithAmount(1);
            while (leftMb >= XpTransferPlanner.MB_PER_XP) {
                int chunkMb = XpTransferPlanner.nextChunkMb(leftMb);
                FluidStack simulated = local.drain(unit.copyWithAmount(chunkMb), IFluidHandler.FluidAction.SIMULATE);
                int alignedRequest = XpTransferPlanner.alignDownToPointMb(Math.min(chunkMb, simulated.getAmount()));
                if (alignedRequest < XpTransferPlanner.MB_PER_XP) {
                    break;
                }
                FluidStack extracted = local.drain(unit.copyWithAmount(alignedRequest), IFluidHandler.FluidAction.EXECUTE);
                if (extracted.isEmpty()) {
                    break;
                }
                int extractedMb = extracted.getAmount();
                wrapper.reserveFluid(extracted, extractedMb, false, registries);
                int grantedPoints = (int) XpTransferPlanner.mbToWholePoints(extractedMb);
                if (grantedPoints > 0) {
                    grantPoints.accept(grantedPoints);
                    totalGrantedPoints += grantedPoints;
                    leftMb -= (long) grantedPoints * XpTransferPlanner.MB_PER_XP;
                }
                long leftoverMb = extractedMb - (long) grantedPoints * XpTransferPlanner.MB_PER_XP;
                if (leftoverMb <= 0L) {
                    wrapper.clearPendingFluid();
                } else {
                    wrapper.updatePendingAmount(leftoverMb);
                    recover(wrapper, player, registries, source);
                    break;
                }
                if (extractedMb < alignedRequest || simulated.getAmount() < chunkMb) {
                    break;
                }
            }
        }
        return totalGrantedPoints;
    }

    static boolean mendRandomItem(RemoteXpPumpUpgradeWrapper wrapper, ServerPlayer player,
            HolderLookup.Provider registries, SourceLocation source) {
        Optional<DamagedItemSlot> damaged = getRandomDamagedItemWithMending(player);
        if (damaged.isEmpty()) {
            return false;
        }
        DamagedItemSlot target = damaged.get();
        ItemStack item = target.stack();
        int maxPoints = wrapper.getXpPumpUpgradeConfig().maxXpPointsPerMending.get();
        int neededPoints = XpTransferPlanner.mendingPointsNeeded(item.getDamageValue(), item.getXpRepairRatio(), maxPoints);
        if (neededPoints <= 0) {
            return false;
        }
        FluidStorageConnection conn = FluidStorageAdapterRegistry.connect(player, wrapper.getEndpoint(), source,
                FluidStorageAccess.EXTRACT);
        if (conn.status() == FluidStorageConnection.Status.UNSUPPORTED_FLUIDS) {
            return false;
        }
        boolean repaired = mendItem(wrapper, player, registries, source, item, neededPoints, conn.target().orElse(null),
                localFluidHandler(wrapper));
        if (repaired) {
            InventoryHelper.set(target.handler(), target.slot(), ItemResource.of(item), item.getCount());
        }
        return repaired;
    }

    static boolean mendItem(RemoteXpPumpUpgradeWrapper wrapper, ServerPlayer player, HolderLookup.Provider registries,
            SourceLocation source, ItemStack item, int neededPoints, FluidStorageTarget remote, IFluidHandler local) {
        if (item.isEmpty() || !item.isDamaged() || item.getXpRepairRatio() <= 0.0F || neededPoints <= 0) {
            return false;
        }
        int remainingMb = (int) Math.min(XpTransferPlanner.MAX_CHUNK_MB, XpTransferPlanner.pointsToMb(neededPoints));
        boolean networkFirst = wrapper.getSourcePriority() == SourcePriority.NETWORK_FIRST;
        boolean repairedAny = false;
        for (int pass = 0; pass < 2 && remainingMb >= XpTransferPlanner.MB_PER_XP && item.isDamaged() && !wrapper.hasPendingReservation(); pass++) {
            boolean useRemote = (pass == 0) == networkFirst;
            FluidStack extracted = useRemote && remote != null
                    ? extractSingleBatchFromRemote(remote, player, registries, remainingMb)
                    : !useRemote && local != null ? extractSingleBatchFromLocal(local, registries, remainingMb) : FluidStack.EMPTY;
            if (extracted.isEmpty()) {
                continue;
            }
            int extractedMb = extracted.getAmount();
            wrapper.reserveFluid(extracted, extractedMb, useRemote, registries);
            int usableMb = XpTransferPlanner.alignDownToPointMb(extractedMb);
            if (usableMb > 0) {
                int repaired = XpTransferPlanner.mendingDamageRepaired(usableMb, item.getXpRepairRatio());
                if (repaired > 0) {
                    item.setDamageValue(Math.max(0, item.getDamageValue() - repaired));
                    repairedAny = true;
                }
                remainingMb -= usableMb;
            }
            long leftoverMb = extractedMb - (long) usableMb;
            if (leftoverMb <= 0L) {
                wrapper.clearPendingFluid();
            } else {
                wrapper.updatePendingAmount(leftoverMb);
                recover(wrapper, player, registries, source);
                break;
            }
        }
        return repairedAny;
    }

    private static FluidStack extractSingleBatchFromRemote(FluidStorageTarget remote, ServerPlayer player,
            HolderLookup.Provider registries, int maxMb) {
        for (FluidStorageAmount entry : remote.getAvailableFluids(player)) {
            FluidStack unit = entry.key().toStack(1);
            if (!isExperienceFluid(unit) || !XpFluidReservation.canEncode(unit, registries)) {
                continue;
            }
            long simulated = remote.simulateExtract(entry.key(), maxMb, player);
            int aligned = XpTransferPlanner.alignDownToPointMb((int) Math.min(maxMb, simulated));
            if (aligned < XpTransferPlanner.MB_PER_XP) {
                continue;
            }
            FluidStack extracted = remote.extract(entry.key(), aligned, player);
            if (!extracted.isEmpty()) {
                return extracted;
            }
        }
        return FluidStack.EMPTY;
    }

    private static FluidStack extractSingleBatchFromLocal(IFluidHandler local, HolderLookup.Provider registries,
            int maxMb) {
        for (int tank = 0; tank < local.getTanks(); tank++) {
            FluidStack stack = local.getFluidInTank(tank);
            if (stack.isEmpty() || !isExperienceFluid(stack) || !XpFluidReservation.canEncode(stack, registries)) {
                continue;
            }
            FluidStack unit = stack.copyWithAmount(1);
            FluidStack simulated = local.drain(unit.copyWithAmount(maxMb), IFluidHandler.FluidAction.SIMULATE);
            int aligned = XpTransferPlanner.alignDownToPointMb(Math.min(maxMb, simulated.getAmount()));
            if (aligned < XpTransferPlanner.MB_PER_XP) {
                continue;
            }
            FluidStack extracted = local.drain(unit.copyWithAmount(aligned), IFluidHandler.FluidAction.EXECUTE);
            if (!extracted.isEmpty()) {
                return extracted;
            }
        }
        return FluidStack.EMPTY;
    }

    static void recover(RemoteXpPumpUpgradeWrapper wrapper, ServerPlayer player, HolderLookup.Provider registries,
            SourceLocation source) {
        if (wrapper.getPendingState().orElse(null) == XpFluidReservation.State.IN_FLIGHT) {
            return;
        }
        FluidStack unit = wrapper.getPendingFluidUnit(registries);
        long remainingMb = wrapper.getPendingAmountMb();
        if (unit.isEmpty() || remainingMb <= 0L) {
            wrapper.setPendingState(XpFluidReservation.State.RECOVERING);
            return;
        }
        FluidStorageConnection connection = FluidStorageAdapterRegistry.connect(player, wrapper.getEndpoint(),
                source, FluidStorageAccess.INSERT);
        if (connection.status() == FluidStorageConnection.Status.UNSUPPORTED_FLUIDS) {
            return;
        }
        recoverInto(wrapper, player, unit, remainingMb, connection.target().orElse(null), localFluidHandler(wrapper));
    }

    static void recoverInto(RemoteXpPumpUpgradeWrapper wrapper, ServerPlayer player, FluidStack unit,
            long remainingMb, FluidStorageTarget remote, IFluidHandler local) {
        if (wrapper.getPendingState().orElse(null) == XpFluidReservation.State.IN_FLIGHT) {
            return;
        }
        long left = remainingMb;
        if (wrapper.pendingFluidHasRemoteOrigin() && remote != null) {
            left = recoverIntoRemote(wrapper, remote, player, unit, left);
            if (wrapper.getPendingState().orElse(null) == XpFluidReservation.State.IN_FLIGHT || left <= 0L) {
                return;
            }
        }
        if (local != null && left > 0L) {
            left = recoverIntoLocal(wrapper, local, unit, left);
        }
        if (left > 0L && wrapper.hasPendingReservation()
                && wrapper.getPendingState().orElse(null) != XpFluidReservation.State.IN_FLIGHT) {
            wrapper.setPendingState(XpFluidReservation.State.RECOVERING);
        }
    }

    private static long recoverIntoRemote(RemoteXpPumpUpgradeWrapper wrapper, FluidStorageTarget remote,
            ServerPlayer player, FluidStack unit, long remainingMb) {
        long left = remainingMb;
        while (left > 0L) {
            int chunk = (int) Math.min(XpTransferPlanner.MAX_CHUNK_MB, left);
            FluidStack offer = unit.copyWithAmount(chunk);
            wrapper.setPendingState(XpFluidReservation.State.IN_FLIGHT);
            try {
                FluidStack remainder = remote.insert(offer, player);
                int accepted = chunk - (remainder.isEmpty() ? 0 : remainder.getAmount());
                if (accepted < 0 || accepted > chunk) {
                    throw new IllegalStateException("Invalid XP fluid recovery receipt");
                }
                left -= accepted;
                wrapper.updatePendingAmount(left);
                if (left > 0L) {
                    wrapper.setPendingState(XpFluidReservation.State.RECOVERING);
                }
                if (accepted == 0 || accepted < chunk) {
                    break;
                }
            } catch (RuntimeException failure) {
                LogUtils.getLogger().error("XP Pump recovery failed; {}, stage=remote; last checkpoint retained without retry",
                        DeliveryDiagnostics.endpoint(wrapper.getUpgradeStack()), failure);
                return left;
            }
        }
        return left;
    }

    private static long recoverIntoLocal(RemoteXpPumpUpgradeWrapper wrapper, IFluidHandler local, FluidStack unit,
            long remainingMb) {
        long left = remainingMb;
        while (left > 0L) {
            int chunk = (int) Math.min(XpTransferPlanner.MAX_CHUNK_MB, left);
            wrapper.setPendingState(XpFluidReservation.State.IN_FLIGHT);
            try {
                int accepted = local.fill(unit.copyWithAmount(chunk), IFluidHandler.FluidAction.EXECUTE);
                if (accepted < 0 || accepted > chunk) {
                    throw new IllegalStateException("Invalid local XP fluid recovery receipt");
                }
                left -= accepted;
                wrapper.updatePendingAmount(left);
                if (left > 0L) {
                    wrapper.setPendingState(XpFluidReservation.State.RECOVERING);
                }
                if (accepted == 0 || accepted < chunk) {
                    break;
                }
            } catch (RuntimeException failure) {
                LogUtils.getLogger().error("XP Pump recovery failed; {}, stage=backpack; last checkpoint retained without retry",
                        DeliveryDiagnostics.endpoint(wrapper.getUpgradeStack()), failure);
                return left;
            }
        }
        return left;
    }

    private static Optional<DamagedItemSlot> getRandomDamagedItemWithMending(ServerPlayer player) {
        List<DamagedItemSlot> damaged = new ArrayList<>();
        for (ResourceHandler<ItemResource> handler : InventoryHelper.getEquipmentItemHandlersFromPlayer(player)) {
            for (int slot = 0; slot < handler.size(); slot++) {
                int count = handler.getAmountAsInt(slot);
                if (count <= 0) {
                    continue;
                }
                ItemStack stack = handler.getResource(slot).toStack(count);
                if (!stack.isEmpty() && stack.isDamaged() && hasMending(stack)) {
                    damaged.add(new DamagedItemSlot(handler, slot, stack));
                }
            }
        }
        return damaged.isEmpty()
                ? Optional.empty()
                : Optional.of(damaged.get(player.getRandom().nextInt(damaged.size())));
    }

    private static boolean hasMending(ItemStack stack) {
        ItemEnchantments enchantments = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        for (var entry : enchantments.entrySet()) {
            Holder<Enchantment> holder = entry.getKey();
            if (holder.value().effects().has(EnchantmentEffectComponents.REPAIR_WITH_XP)) {
                return true;
            }
        }
        return false;
    }

    private static IFluidHandler localFluidHandler(RemoteXpPumpUpgradeWrapper wrapper) {
        return wrapper.getStorageWrapper().getFluidHandler().map(LocalFluidAccess::of).orElse(null);
    }

    static boolean isExperienceFluid(FluidStack stack) {
        return !stack.isEmpty()
                && (stack.getFluid().isSame(ModFluids.XP_STILL.get())
                || stack.getFluid().defaultFluidState().is(ModFluids.EXPERIENCE_TAG));
    }

    private static long playerTotalExperienceLong(ServerPlayer player) {
        long base = XpTransferPlanner.experienceForLevel(player.experienceLevel);
        long progress = Math.round(player.experienceProgress * player.getXpNeededForNextLevel());
        long helper = Math.max(0L, XpHelper.getPlayerTotalExperience(player));
        return Math.max(helper, base + progress);
    }

    private static long pointsToStoreForLevel(ServerPlayer player, int targetLevel) {
        return XpTransferPlanner.pointsToStoreForTargetLevel(playerTotalExperienceLong(player), targetLevel);
    }

    private static long pointsToTakeForLevel(ServerPlayer player, int targetLevel) {
        return XpTransferPlanner.pointsToTakeForTargetLevel(playerTotalExperienceLong(player), targetLevel);
    }

    private static boolean validPlayer(ServerPlayer player) {
        return !(player instanceof FakePlayer) && player.isAlive() && !player.isSpectator();
    }

    private static boolean isInstalled(RemoteXpPumpUpgradeWrapper wrapper) {
        return wrapper.getStorageWrapper().getUpgradeHandler().getSlotWrappers().containsValue(wrapper);
    }
}
