package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContext;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.ModItems;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionDiagnosticsPayload;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionDiagnosticsService;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionDiagnosticsSource;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionHealthResolver;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionHealthState;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ReachFailure;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.ItemDeliveryJournal;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.SourceLocation;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageAdapterRegistry;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageEndpoint;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageOperation;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.LinkedStorageUpgradeWrapper;

/**
 * Tab diagnostics evaluated through a real backpack menu against native blocks. Scenarios whose backend is absent
 * from the profile pass immediately.
 */
@PrefixGameTestTemplate(false)
public final class ConnectionDiagnosticsGameTests {
    private static final BlockPos NETWORK = new BlockPos(2, 1, 2);

    private ConnectionDiagnosticsGameTests() {
    }

    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests")
    public static void diagnosticsUnlinked(GameTestHelper helper) {
        Tab tab = Tab.open(helper, ModItems.REMOTE_DEPOSIT_UPGRADE.get(), null);
        helper.assertFalse(tab.tick(), "An unlinked upgrade was checked");
        helper.assertTrue(tab.sent.isEmpty(), "An unlinked upgrade sent a state");
        tab.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 600)
    public static void diagnosticsConnected(GameTestHelper helper) {
        onAnyNetwork(helper, ModItems.REMOTE_DEPOSIT_UPGRADE.get(), tab ->
                tab.assertState(ConnectionHealthState.CONNECTED, ConnectionHealthResolver.FLAG_INSERT_OK));
    }

    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests")
    public static void diagnosticsBackendMissing(GameTestHelper helper) {
        Tab tab = Tab.open(helper, ModItems.REMOTE_DEPOSIT_UPGRADE.get(),
                new StorageEndpoint("missing_backend", helper.getLevel().dimension(), helper.absolutePos(NETWORK)));
        tab.assertState(ConnectionHealthState.BACKEND_MISSING, 0);
        tab.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests")
    public static void diagnosticsEndpointMissing(GameTestHelper helper) {
        // Integrated Dynamics resolves any loaded position and answers "network offline" instead.
        for (String backend : StorageAdapterRegistry.installedBackendIds()) {
            if (backend.equals("integrateddynamics")) continue;
            Tab tab = Tab.open(helper, ModItems.REMOTE_DEPOSIT_UPGRADE.get(),
                    new StorageEndpoint(backend, helper.getLevel().dimension(), helper.absolutePos(NETWORK)));
            tab.assertState(ConnectionHealthState.ENDPOINT_MISSING, 0);
            tab.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests")
    public static void diagnosticsAccessDenied(GameTestHelper helper) {
        Optional<String> backend = StorageAdapterRegistry.installedBackendIds().stream().findFirst();
        if (backend.isEmpty()) {
            helper.succeed();
            return;
        }
        Tab tab = Tab.open(helper, ModItems.REMOTE_DEPOSIT_UPGRADE.get(),
                new StorageEndpoint(backend.get(), helper.getLevel().dimension(), helper.absolutePos(NETWORK)));
        var border = helper.getLevel().getWorldBorder();
        double x = border.getCenterX();
        double z = border.getCenterZ();
        double size = border.getSize();
        try {
            // The endpoint falls outside the world border, so the player may not interact with it.
            border.setCenter(helper.absolutePos(NETWORK).getX() + 10_000, z);
            border.setSize(1);
            tab.assertState(ConnectionHealthState.ACCESS_DENIED, 0);
        } finally {
            border.setCenter(x, z);
            border.setSize(size);
        }
        tab.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests")
    public static void diagnosticsChunkUnloaded(GameTestHelper helper) {
        Optional<String> backend = StorageAdapterRegistry.installedBackendIds().stream().findFirst();
        if (backend.isEmpty()) {
            helper.succeed();
            return;
        }
        BlockPos far = helper.absolutePos(NETWORK).offset(100_000, 0, 100_000);
        Tab tab = Tab.open(helper, ModItems.REMOTE_DEPOSIT_UPGRADE.get(),
                new StorageEndpoint(backend.get(), helper.getLevel().dimension(), far));
        tab.assertState(ConnectionHealthState.CHUNK_UNLOADED, 0);
        helper.assertFalse(helper.getLevel().isLoaded(far), "The diagnosis loaded the endpoint chunk");
        tab.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 600)
    public static void diagnosticsPartialInsertOnly(GameTestHelper helper) {
        if (!StorageAdapterRegistry.installedBackendIds().contains("refinedstorage")) {
            helper.succeed();
            return;
        }
        BlockPos origin = helper.absolutePos(NETWORK);
        TerminalNetworkGameTests.build(helper, "refinedstorage", origin);
        Tab tab = Tab.open(helper, ModItems.REMOTE_TERMINAL_UPGRADE.get(),
                new StorageEndpoint("refinedstorage", helper.getLevel().dimension(), origin));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(TerminalNetworkGameTests.ready(helper, "refinedstorage",
                        tab.player, tab.endpoint()), "Network not ready"))
                // A block set without a placer does not rescan the network, unlike one placed by a player.
                .thenExecute(() -> {
                    place(helper, origin.north(), "refinedstorage:security_manager");
                    var controller = (com.refinedmods.refinedstorage.blockentity.ControllerBlockEntity) helper.getLevel()
                            .getBlockEntity(origin);
                    controller.getNetwork().getNodeGraph().invalidate(com.refinedmods.refinedstorage.api.util.Action.PERFORM,
                            helper.getLevel(), origin);
                })
                .thenIdle(5)
                .thenExecute(() -> secureInsertOnly(helper, origin.north()))
                .thenWaitUntil(() -> helper.assertTrue(StorageAdapterRegistry.diagnose(tab.player, tab.endpoint(),
                        SourceLocation.carriedBy(tab.player), StorageOperation.EXTRACT).reach() == ReachFailure.ACCESS_DENIED,
                        "Security not active"))
                .thenExecute(() -> {
                    tab.assertState(ConnectionHealthState.PARTIAL, ConnectionHealthResolver.FLAG_INSERT_OK);
                    tab.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 200)
    public static void diagnosticsRsNoPower(GameTestHelper helper) {
        if (!StorageAdapterRegistry.installedBackendIds().contains("refinedstorage")) {
            helper.succeed();
            return;
        }
        BlockPos origin = helper.absolutePos(NETWORK);
        TerminalNetworkGameTests.build(helper, "refinedstorage", origin);
        // The same network on a plain controller, which starts without energy. Removing the creative
        // controller first drops its network.
        helper.getLevel().removeBlock(origin, false);
        place(helper, origin, "refinedstorage:controller");
        Tab tab = Tab.open(helper, ModItems.REMOTE_DEPOSIT_UPGRADE.get(),
                new StorageEndpoint("refinedstorage", helper.getLevel().dimension(), origin));
        helper.startSequence()
                .thenIdle(20)
                .thenExecute(() -> {
                    tab.assertState(ConnectionHealthState.NO_POWER, 0);
                    tab.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 600)
    public static void diagnosticsRsTransmitterReach(GameTestHelper helper) {
        if (!StorageAdapterRegistry.installedBackendIds().contains("refinedstorage")) {
            helper.succeed();
            return;
        }
        BlockPos origin = helper.absolutePos(NETWORK);
        TerminalNetworkGameTests.build(helper, "refinedstorage", origin);
        Tab tab = Tab.open(helper, ModItems.REMOTE_DEPOSIT_UPGRADE.get(),
                new StorageEndpoint("refinedstorage", helper.getLevel().dimension(), origin));
        SourceLocation here = SourceLocation.carriedBy(tab.player);
        SourceLocation elsewhere = new SourceLocation(Level.NETHER, here.position());
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(TerminalNetworkGameTests.ready(helper, "refinedstorage",
                        tab.player, tab.endpoint()), "Network not ready"))
                .thenExecute(() -> {
                    helper.assertTrue(reach(tab, elsewhere) == ReachFailure.WRONG_DIMENSION,
                            "Expected a transmitter only in another dimension");
                    helper.getLevel().removeBlock(origin.east(), false);
                })
                .thenWaitUntil(() -> helper.assertTrue(reach(tab, here) == ReachFailure.OUT_OF_RANGE,
                        "A network without transmitters must be out of range"))
                .thenExecute(() -> {
                    helper.assertTrue(reach(tab, elsewhere) == ReachFailure.OUT_OF_RANGE,
                            "A network without transmitters has no wrong dimension");
                    tab.assertState(ConnectionHealthState.OUT_OF_RANGE, 0);
                    tab.discard();
                    helper.succeed();
                });
    }

    private static ReachFailure reach(Tab tab, SourceLocation source) {
        return StorageAdapterRegistry.diagnose(tab.player, tab.endpoint(), source, StorageOperation.INSERT).reach();
    }

    /** A security manager whose default card only lets players insert. */
    private static void secureInsertOnly(GameTestHelper helper, BlockPos pos) {
        var manager = (com.refinedmods.refinedstorage.blockentity.SecurityManagerBlockEntity) helper.getLevel()
                .getBlockEntity(pos);
        ItemStack card = new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("refinedstorage:security_card")));
        for (var permission : com.refinedmods.refinedstorage.api.network.security.Permission.values()) {
            com.refinedmods.refinedstorage.item.SecurityCardItem.setPermission(card, permission,
                    permission == com.refinedmods.refinedstorage.api.network.security.Permission.INSERT);
        }
        manager.getNode().getCardsItems().insertItem(0, card, false);
    }

    private static void place(GameTestHelper helper, BlockPos pos, String id) {
        helper.getLevel().setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.get(new ResourceLocation(id)).defaultBlockState());
    }

    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 600)
    public static void diagnosticsQuarantined(GameTestHelper helper) {
        onAnyNetwork(helper, ModItems.REMOTE_DEPOSIT_UPGRADE.get(), tab -> {
            new ItemDeliveryJournal(tab.wrapper.getUpgradeStack(), helper.getLevel().registryAccess(), () -> {})
                    .beginDelivery("test");
            tab.assertState(ConnectionHealthState.QUARANTINED,
                    ConnectionHealthResolver.FLAG_PENDING | ConnectionHealthResolver.FLAG_INSERT_OK);
        });
    }

    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 600)
    public static void diagnosticsIntegratedOffline(GameTestHelper helper) {
        onNetwork(helper, "integrateddynamics", ModItems.REMOTE_DEPOSIT_UPGRADE.get(), tab -> {
            int multiplier = org.cyclops.integrateddynamics.GeneralConfig.energyConsumptionMultiplier;
            try {
                org.cyclops.integrateddynamics.GeneralConfig.energyConsumptionMultiplier = 1;
                helper.getLevel().destroyBlock(helper.absolutePos(NETWORK).below(), false);
                tab.assertState(ConnectionHealthState.NETWORK_OFFLINE, 0);
            } finally {
                org.cyclops.integrateddynamics.GeneralConfig.energyConsumptionMultiplier = multiplier;
            }
        });
    }

    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 600)
    public static void diagnosticsTomsPumpIncompatible(GameTestHelper helper) {
        onNetwork(helper, "toms_storage", ModItems.REMOTE_PUMP_UPGRADE.get(), tab ->
                tab.assertState(ConnectionHealthState.INCOMPATIBLE, 0));
    }

    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 600)
    public static void diagnosticsTomsBatteryIncompatible(GameTestHelper helper) {
        onNetwork(helper, "toms_storage", ModItems.REMOTE_BATTERY_UPGRADE.get(), tab ->
                tab.assertState(ConnectionHealthState.INCOMPATIBLE, 0));
    }

    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 200)
    public static void diagnosticsSendsOnlyOnChange(GameTestHelper helper) {
        // A backend that is not installed gives a stable state in every profile.
        Tab tab = Tab.open(helper, ModItems.REMOTE_DEPOSIT_UPGRADE.get(),
                new StorageEndpoint("missing_backend", helper.getLevel().dimension(), helper.absolutePos(NETWORK)));
        int[] checks = {0};
        Runnable tick = () -> {
            if (tab.tick()) checks[0]++;
        };
        helper.startSequence()
                .thenExecuteFor(45, tick)
                .thenExecute(() -> {
                    helper.assertTrue(checks[0] == 3, "Expected one check per 20 ticks, got " + checks[0]);
                    helper.assertTrue(tab.sent.size() == 1, "An unchanged state was sent again: " + tab.sent);
                    tab.wrapper.setEnabled(false);
                })
                .thenExecuteFor(21, tick)
                .thenExecute(() -> {
                    helper.assertTrue(tab.sent.size() == 2, "The disabled flag was not sent once: " + tab.sent);
                    helper.assertTrue(tab.sent.get(1).flags() == ConnectionHealthResolver.FLAG_DISABLED,
                            "Wrong flags: " + tab.sent.get(1));
                    tab.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 200)
    public static void diagnosticsIdleWithoutOpenTab(GameTestHelper helper) {
        Tab tab = Tab.open(helper, ModItems.REMOTE_DEPOSIT_UPGRADE.get(),
                new StorageEndpoint("missing_backend", helper.getLevel().dimension(), helper.absolutePos(NETWORK)));
        tab.storage.removeOpenTabId();
        helper.startSequence()
                .thenExecuteFor(45, () -> helper.assertFalse(tab.tick(), "A closed tab was checked"))
                .thenExecute(() -> {
                    helper.assertTrue(tab.sent.isEmpty(), "A closed tab sent a state");
                    tab.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 200)
    public static void diagnosticsReopenAfterGapResends(GameTestHelper helper) {
        Tab tab = Tab.open(helper, ModItems.REMOTE_DEPOSIT_UPGRADE.get(),
                new StorageEndpoint("missing_backend", helper.getLevel().dimension(), helper.absolutePos(NETWORK)));
        helper.startSequence()
                .thenExecuteFor(3, tab::tick)
                .thenExecute(() -> {
                    helper.assertTrue(tab.sent.size() == 1, "Expected the first payload, got " + tab.sent);
                    tab.storage.removeOpenTabId();
                })
                .thenExecuteFor(3, tab::tick)
                .thenExecute(() -> tab.storage.setOpenTabId(0))
                .thenExecuteFor(1, tab::tick)
                .thenExecute(() -> {
                    helper.assertTrue(tab.sent.size() == 2, "Reopening did not send the state again: " + tab.sent);
                    helper.assertTrue(tab.sent.get(0).equals(tab.sent.get(1)), "The state changed: " + tab.sent);
                    tab.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 200)
    public static void diagnosticsReopenSameTickStaysSynced(GameTestHelper helper) {
        Tab tab = Tab.open(helper, ModItems.REMOTE_DEPOSIT_UPGRADE.get(),
                new StorageEndpoint("missing_backend", helper.getLevel().dimension(), helper.absolutePos(NETWORK)));
        // The test menu holds both halves, so delivered payloads land in the view the tab would draw.
        Runnable tick = () -> ConnectionDiagnosticsService.tick(tab.player, payload -> {
            tab.sent.add(payload);
            tab.container.receiveDiagnostics(ConnectionHealthState.fromId(payload.state()), payload.flags());
        });
        helper.startSequence()
                .thenExecuteFor(3, tick)
                .thenExecute(() -> {
                    tab.storage.removeOpenTabId();
                    tab.storage.setOpenTabId(0);
                })
                .thenExecuteFor(45, tick)
                .thenExecute(() -> {
                    var view = tab.container.clientDiagnostics();
                    helper.assertTrue(view.synced() && view.state() == ConnectionHealthState.BACKEND_MISSING,
                            "The reopened tab lost its state: " + view);
                    helper.assertTrue(tab.sent.size() == 1, "An unchanged state was sent again: " + tab.sent);
                    tab.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 600)
    public static void diagnosticsNativeAe2(GameTestHelper helper) {
        reachMatchesConnect(helper, "ae2", true);
    }

    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 600)
    public static void diagnosticsNativeRefinedStorage(GameTestHelper helper) {
        reachMatchesConnect(helper, "refinedstorage", true);
    }

    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 600)
    public static void diagnosticsNativeToms(GameTestHelper helper) {
        reachMatchesConnect(helper, "toms_storage", false);
    }

    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 600)
    public static void diagnosticsNativeIntegrated(GameTestHelper helper) {
        reachMatchesConnect(helper, "integrateddynamics", false);
    }

    /** {@code diagnose} reports no failure exactly when {@code connect} hands out the target. */
    private static void reachMatchesConnect(GameTestHelper helper, String backend, boolean limitedRange) {
        onNetwork(helper, backend, ModItems.REMOTE_TERMINAL_UPGRADE.get(), tab -> {
            var carried = SourceLocation.carriedBy(tab.player);
            var far = new SourceLocation(carried.dimension(), carried.position().add(100_000, 0, 0));
            var nether = new SourceLocation(Level.NETHER, carried.position());
            for (SourceLocation source : List.of(carried, far, nether)) {
                for (StorageOperation operation : StorageOperation.values()) {
                    var reach = StorageAdapterRegistry.diagnose(tab.player, tab.endpoint(), source, operation).reach();
                    boolean connects = StorageAdapterRegistry.connect(tab.player, tab.endpoint(), source, operation)
                            .target().isPresent();
                    helper.assertTrue((reach == ReachFailure.NONE) == connects,
                            backend + " " + operation + " from " + source + ": " + reach + " but connects=" + connects);
                }
            }
            if (limitedRange) {
                helper.assertTrue(StorageAdapterRegistry.diagnose(tab.player, tab.endpoint(), far, StorageOperation.EXTRACT)
                        .reach() == ReachFailure.OUT_OF_RANGE, backend + " did not report the range");
            }
            tab.assertState(ConnectionHealthState.CONNECTED,
                    ConnectionHealthResolver.FLAG_INSERT_OK | ConnectionHealthResolver.FLAG_EXTRACT_OK);
        });
    }

    private static void onAnyNetwork(GameTestHelper helper, Item upgrade, Consumer<Tab> assertions) {
        var installed = StorageAdapterRegistry.installedBackendIds();
        if (installed.isEmpty()) {
            helper.succeed();
            return;
        }
        onNetwork(helper, installed.iterator().next(), upgrade, assertions);
    }

    /** Builds the backend's native network, waits until it accepts and gives items, then asserts on the open tab. */
    private static void onNetwork(GameTestHelper helper, String backend, Item upgrade, Consumer<Tab> assertions) {
        if (!StorageAdapterRegistry.installedBackendIds().contains(backend)) {
            helper.succeed();
            return;
        }
        BlockPos origin = helper.absolutePos(NETWORK);
        TerminalNetworkGameTests.build(helper, backend, origin);
        Tab tab = Tab.open(helper, upgrade, new StorageEndpoint(backend, helper.getLevel().dimension(), origin));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        TerminalNetworkGameTests.ready(helper, backend, tab.player, tab.endpoint()),
                        "Network not ready: " + backend))
                .thenIdle(20)
                .thenExecute(() -> {
                    TerminalNetworkGameTests.power(helper, backend, origin);
                    assertions.accept(tab);
                    tab.discard();
                    helper.succeed();
                });
    }

    /** A real server player with the upgrade installed in a backpack whose menu has that upgrade's tab open. */
    private static final class Tab {
        final GameTestHelper helper;
        final ServerPlayer player;
        final IStorageWrapper storage;
        final LinkedStorageUpgradeWrapper<?, ?> wrapper;
        final ConnectionDiagnosticsSource container;
        final List<ConnectionDiagnosticsPayload> sent = new ArrayList<>();

        private Tab(GameTestHelper helper, Item upgrade, StorageEndpoint endpoint) {
            this.helper = helper;
            player = TerminalHarness.player(helper, new Vec3(2.5, 1.5, 3.5));
            ItemStack bag = new ItemStack(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.NETHERITE_BACKPACK.get());
            player.getInventory().setItem(0, bag);
            var backpack = bag.getCapability(net.p3pp3rf1y.sophisticatedbackpacks.api.CapabilityBackpackWrapper
                    .getCapabilityInstance()).orElseThrow(() -> new IllegalStateException("Backpack without a wrapper"));
            backpack.onInit(helper.getLevel());
            backpack.getUpgradeHandler().setStackInSlot(0, new ItemStack(upgrade));
            var menu = new BackpackContainer(1, player, new BackpackContext.Item("main", 0));
            player.containerMenu = menu;
            storage = menu.getStorageWrapper();
            container = (ConnectionDiagnosticsSource) menu.getUpgradeContainers().get(0);
            wrapper = (LinkedStorageUpgradeWrapper<?, ?>) storage.getUpgradeHandler().getSlotWrappers().get(0);
            if (endpoint != null) wrapper.setEndpoint(endpoint);
            storage.setOpenTabId(0);
        }

        static Tab open(GameTestHelper helper, Item upgrade, StorageEndpoint endpoint) {
            return new Tab(helper, upgrade, endpoint);
        }

        StorageEndpoint endpoint() {
            return wrapper.getEndpoint().orElseThrow();
        }

        boolean tick() {
            return ConnectionDiagnosticsService.tick(player, sent::add);
        }

        /** First evaluation of a freshly opened tab. */
        void assertState(ConnectionHealthState expected, int flags) {
            tick();
            helper.assertTrue(sent.size() == 1, "Expected one payload, got " + sent);
            var payload = sent.get(0);
            helper.assertTrue(payload.state() == expected.id() && payload.flags() == flags,
                    "Expected " + expected + " flags " + flags + ", got "
                            + ConnectionHealthState.fromId(payload.state()) + " flags " + payload.flags());
        }

        void discard() {
            player.containerMenu = player.inventoryMenu;
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
    }
}
