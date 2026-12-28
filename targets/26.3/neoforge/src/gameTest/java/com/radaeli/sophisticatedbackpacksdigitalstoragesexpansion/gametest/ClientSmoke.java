package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.gametest;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.event.lifecycle.FMLConstructModEvent;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackBlockEntity;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase;
import net.p3pp3rf1y.sophisticatedcore.client.gui.UpgradeSettingsTab;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.ButtonBase;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.TextBox;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.ToggleButton;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.WidgetBase;
import net.p3pp3rf1y.sophisticatedcore.common.gui.UpgradeContainerBase;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.ModItems;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.SophisticatedBackpacksDigitalStoragesExpansion;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.*;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteAlchemyUpgradeContainer;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteAlchemyUpgradeWrapper;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteCraftingUpgradeContainer;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalRepository;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.variant.BackpackVariant;

/**
 * Opens the real game with every backend, plays the script of PORT_26_3.md (C1-C8) and writes captures plus
 * {@code report.json}. Only active in the {@code clientSmoke} run; the Gradle task checks the exact list of results.
 */
@EventBusSubscriber(modid = "digitalstorage_tests", value = Dist.CLIENT)
public final class ClientSmoke {
    private static final String MOD_ID = SophisticatedBackpacksDigitalStoragesExpansion.MOD_ID;
    private static final String OUTPUT = System.getProperty("digitalstorage.clientSmoke", "");
    private static final int MISSING_TEXTURE = 0xF800F8;
    private static final List<String> BACKENDS = List.of("ae2", "toms_storage", "integrateddynamics");
    private static final List<String> LOGGED_PROBLEMS = Collections.synchronizedList(new ArrayList<>());
    private static final Map<String, String[]> RESULTS = new LinkedHashMap<>();
    /** Backpacks hold seven upgrades, so the thirteen are split in two; each terminal has one more network to list. */
    private static final List<List<String>> BAGS = List.of(
            List.of("deposit", "restock", "pickup", "magnet", "refill", "feeding", "alchemy"),
            List.of("pump", "xp_pump", "battery", "auto_smelting", "crafting", "terminal"),
            List.of("terminal"), List.of("terminal"), List.of("terminal"));
    private static final List<String> BAG_NETWORKS = List.of("ae2", "ae2", "toms_storage", "integrateddynamics", "ae2");
    private static final int UPGRADES_BAG = 1;
    /** A plain backpack: the listing grows with the backpack, and only a small one has to scroll. */
    private static final int SMALL_BAG = 4;

    /** Set during client setup; the class loads before the game instance exists. */
    private static Minecraft MC;
    private static final Map<String, RealNetworks> NETWORKS = new LinkedHashMap<>();
    private static volatile int frames;
    private static BlockPos base;

    private ClientSmoke() {
    }

    @SubscribeEvent
    public static void captureLog(FMLConstructModEvent event) {
        if (OUTPUT.isEmpty()) return;
        var appender = new AbstractAppender("digitalstorage-smoke", null, null, false, Property.EMPTY_ARRAY) {
            @Override
            public void append(LogEvent log) {
                String text = log.getLoggerName() + ": " + log.getMessage().getFormattedMessage()
                        + (log.getThrown() == null ? "" : " | " + log.getThrown());
                boolean ours = text.contains(MOD_ID) || text.contains("co.ra.so") || text.contains("com.radaeli");
                if (ours && log.getLevel().isMoreSpecificThan(org.apache.logging.log4j.Level.WARN)) LOGGED_PROBLEMS.add(log.getLevel() + " " + text);
            }
        };
        appender.start();
        ((org.apache.logging.log4j.core.Logger) LogManager.getRootLogger()).addAppender(appender);
    }

    @SubscribeEvent
    public static void start(FMLClientSetupEvent event) {
        if (OUTPUT.isEmpty()) return;
        MC = Minecraft.getInstance();
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.client.event.RenderFrameEvent.Post rendered) -> frames++);
        var script = new Thread(ClientSmoke::run, "digitalstorage-smoke");
        script.setDaemon(true);
        script.start();
        var watchdog = new Thread(() -> {
            sleep(TimeUnit.MINUTES.toMillis(6));
            RESULTS.put("timeout", new String[] {"false", "The script did not finish in six minutes"});
            writeReport();
            Runtime.getRuntime().halt(3);
        }, "digitalstorage-smoke-watchdog");
        watchdog.setDaemon(true);
        watchdog.start();
    }

    // ----- script -----

    private static void run() {
        try {
            until("first screen", 180, () -> MC.gui.screen() != null && MC.gui.overlay() == null);
            // Third-party mods still using the old logo property make NeoForge open its warning list before the title.
            client(() -> { if (!(MC.gui.screen() instanceof TitleScreen)) MC.gui.setScreen(new TitleScreen()); return null; });
            check("c1_mods", ClientSmoke::mods);
            check("c1_mixins", ClientSmoke::mixins);
            check("c1_world", ClientSmoke::openWorld);
            checkUpgradeItems();
            check("c7_animation", ClientSmoke::animation);
            check("c7_variants_slot", ClientSmoke::variantsInSlots);
            check("c7_variants_world", ClientSmoke::variantsInWorld);
            check("c7_hand", ClientSmoke::itemsInHand);
            for (int bag = 0; bag < 2; bag++) checkTabs(bag);
            check("c4_ae2", () -> terminal(UPGRADES_BAG, "ae2"));
            check("c4_toms_storage", () -> terminal(2, "toms_storage"));
            check("c4_integrateddynamics", () -> terminal(3, "integrateddynamics"));
            check("c4_scroll", ClientSmoke::scroll);
            check("c5_selector", ClientSmoke::recipeSelector);
            check("c5_fetch", ClientSmoke::fetchIngredients);
            check("c8_infinity_booster", ClientSmoke::infinityBooster);
            check("c1_log", () -> {
                require(LOGGED_PROBLEMS.isEmpty(), LOGGED_PROBLEMS.toString());
                return "no warning or error mentions the addon";
            });
        } catch (Throwable failure) {
            RESULTS.put("script", new String[] {"false", describe(failure)});
        } finally {
            writeReport();
            MC.execute(() -> MC.stop());
        }
    }

    private static String mods() {
        var expected = new ArrayList<>(BACKENDS);
        expected.addAll(List.of("sophisticatedcore", "sophisticatedbackpacks", "guideme", "aeinfinitybooster", "integratedtunnels",
                "integratedterminals", "integratedcrafting", "jei", MOD_ID));
        for (String mod : expected) require(ModList.get().isLoaded(mod), "Not loaded: " + mod);
        return expected.toString();
    }

    /** Mixin leaves the origin of every merged method; an accessor leaves its interface on the target. */
    private static String mixins() throws Exception {
        ClassLoader loader = ModItems.class.getClassLoader();
        JsonObject config;
        try (var input = loader.getResourceAsStream(MOD_ID + ".mixins.json")) {
            config = JsonParser.parseString(new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        }
        var applied = new ArrayList<String>();
        for (String side : List.of("mixins", "client")) for (var element : config.getAsJsonArray(side)) {
            String name = config.get("package").getAsString() + "." + element.getAsString();
            var node = new ClassNode();
            try (var input = loader.getResourceAsStream(name.replace('.', '/') + ".class")) {
                new ClassReader(input.readAllBytes()).accept(node, ClassReader.SKIP_CODE);
            }
            var targets = new ArrayList<String>();
            for (var annotation : node.invisibleAnnotations) {
                if (!annotation.desc.endsWith("/Mixin;")) continue;
                for (int i = 0; i < annotation.values.size(); i += 2) {
                    if (annotation.values.get(i).equals("value") || annotation.values.get(i).equals("targets")) {
                        for (Object target : (List<?>) annotation.values.get(i + 1)) {
                            targets.add(target instanceof Type type ? type.getClassName() : ((String) target).replace('/', '.'));
                        }
                    }
                }
            }
            require(!targets.isEmpty(), "No target declared by " + name);
            for (String target : targets) {
                Class<?> type = Class.forName(target, false, loader);
                boolean merged = Arrays.stream(type.getInterfaces()).anyMatch(face -> face.getName().equals(name))
                        || Arrays.stream(type.getDeclaredMethods()).flatMap(method -> Arrays.stream(method.getAnnotations()))
                                .anyMatch(annotation -> annotation.toString().contains(name));
                require(merged, element.getAsString() + " was not applied to " + target);
                applied.add(element.getAsString());
            }
        }
        return applied.size() + " applied: " + applied;
    }

    private static String openWorld() {
        client(() -> {
            var settings = new LevelSettings("Smoke", GameType.SURVIVAL,
                    new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT);
            MC.createWorldOpenFlows().createFreshLevel("smoke", settings, WorldOptions.testWorldWithRandomSeed(),
                    WorldPresets::createTestWorldDimensions, MC.gui.screen());
            return null;
        });
        until("world", 120, () -> MC.player != null && MC.level != null && MC.gui.screen() == null && MC.gui.overlay() == null);
        frames(40);
        server(() -> {
            ServerPlayer player = player();
            ServerLevel level = player.level();
            int ground = level.getHeight(Heightmap.Types.WORLD_SURFACE, 0, 0);
            base = new BlockPos(0, ground, 0);
            player.teleportTo(0.5, ground, 0.5);
            NETWORKS.put("ae2", RealNetworks.createAt(level, "ae2", base.offset(-4, 0, 4)));
            NETWORKS.put("toms_storage", RealNetworks.createAt(level, "toms_storage", base.offset(0, 0, 5)));
            NETWORKS.put("integrateddynamics", RealNetworks.createAt(level, "integrateddynamics", base.offset(3, 1, 3)));
            return null;
        });
        for (var network : NETWORKS.values()) {
            untilServer("network " + network.backend(), 40, () -> network.ready(player()));
        }
        server(() -> {
            for (var network : NETWORKS.values()) {
                for (int i = 0; i < 3; i++) store(network, new ItemStack(Items.DIAMOND, 64));
                store(network, new ItemStack(Items.OAK_PLANKS, 64));
                store(network, new ItemStack(Items.COBBLESTONE, 64));
            }
            for (int bag = 0; bag < BAGS.size(); bag++) player().getInventory().setItem(bag, backpack(bag));
            return null;
        });
        untilClient("backpacks", 10, () -> MC.player.getInventory().getItem(SMALL_BAG).getItem() instanceof BackpackItem);
        return "world open, three native networks online";
    }

    /** C2: the four states of the thirteen items, compared pixel by pixel in one capture. */
    private static void checkUpgradeItems() {
        var names = BAGS.subList(0, 2).stream().flatMap(List::stream).toList();
        Map<String, List<Integer>> cells = new LinkedHashMap<>();
        try {
            var stacks = new ArrayList<ItemStack>();
            for (String name : names) {
                stacks.add(new ItemStack(item(name)));
                for (String backend : BACKENDS) stacks.add(linked(name, backend));
            }
            showItems(stacks);
            try (NativeImage image = capture("c2_upgrades")) {
                for (int upgrade = 0; upgrade < names.size(); upgrade++) {
                    int first = upgrade * 4;
                    check("c2_" + names.get(upgrade), () -> {
                        for (int a = first; a < first + 4; a++) {
                            requireDrawn(image, a);
                            for (int b = a + 1; b < first + 4; b++) {
                                require(difference(image, a, image, b) > 0, "States " + (a - first) + " and " + (b - first) + " look the same");
                            }
                        }
                        return "unlinked, AE2, Tom's and Integrated states drawn and distinct";
                    });
                }
            }
        } finally {
            closeScreen();
        }
    }

    /** C7: consecutive frames of one link; the last one must be the plain linked model. */
    private static String animation() {
        var stack = linked("terminal", "ae2");
        var still = linked("terminal", "ae2");
        client(() -> { EndpointBinding.markLinked(stack, MC.level.getGameTime() + 10, Optional.empty()); return null; });
        showItems(List.of(stack, still));
        var shapes = new java.util.HashSet<Integer>();
        try {
            for (int i = 0; i < 40; i++) {
                try (NativeImage image = capture(i % 8 == 4 ? "c7_animation_" + i / 8 : null)) {
                    requireDrawn(image, 0);
                    shapes.add(Arrays.hashCode(cell(image, 0)));
                }
                sleep(30);
            }
            frames(20);
            try (NativeImage image = capture("c7_animation_end")) {
                require(difference(image, 0, image, 1) == 0, "The animation did not end on the linked model");
            }
        } finally {
            closeScreen();
        }
        require(shapes.size() >= 8, "Only " + shapes.size() + " distinct frames were drawn");
        return shapes.size() + " distinct frames, ending on the linked model";
    }

    private static String variantsInSlots() {
        var stacks = new ArrayList<ItemStack>();
        stacks.add(new ItemStack(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.BACKPACK.get()));
        for (var variant : List.of(BackpackVariant.AE2, BackpackVariant.TOMS, BackpackVariant.ID)) stacks.add(variant(variant));
        showItems(stacks);
        try (NativeImage image = capture("c7_variants_slot")) {
            for (int a = 0; a < stacks.size(); a++) {
                requireDrawn(image, a);
                for (int b = a + 1; b < stacks.size(); b++) require(difference(image, a, image, b) > 20, "Backpacks " + a + " and " + b + " look the same");
            }
        } finally {
            closeScreen();
        }
        return "default, AE2, Tom's and Integrated backpacks drawn and distinct";
    }

    private static String variantsInWorld() {
        var variants = List.of(BackpackVariant.AE2, BackpackVariant.TOMS, BackpackVariant.ID);
        client(() -> { MC.player.setYRot(180); MC.player.setXRot(35); return null; });
        placeBackpacks(variants.stream().map(variant -> new ItemStack(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.BACKPACK.get())).toList());
        int[] changed = new int[3];
        int elsewhere = 0;
        try (NativeImage plain = capture("c7_world_default")) {
            placeBackpacks(variants.stream().map(ClientSmoke::variant).toList());
            try (NativeImage skinned = capture("c7_world_variants")) {
                // The three blocks stand in the upper half, one in each third; below them there is only sand and the hand.
                for (int y = 0; y < plain.getHeight(); y++) for (int x = 0; x < plain.getWidth(); x++) {
                    int color = skinned.getPixel(x, y) & 0xFFFFFF;
                    require(color != MISSING_TEXTURE, "Missing texture drawn in the world");
                    // Daylight shifts every pixel a little; only another texture shifts one this much.
                    if (distance(color, plain.getPixel(x, y)) < 60) continue;
                    if (y < plain.getHeight() / 2) changed[x * 3 / plain.getWidth()]++;
                    else elsewhere++;
                }
            }
        }
        require(elsewhere < 500, "The view moved between the captures: " + elsewhere + " pixels");
        for (int i = 0; i < 3; i++) require(changed[i] > 2000, variants.get(i) + " looks like the default block: " + changed[i] + " pixels changed");
        return "pixels recoloured per block: " + Arrays.toString(changed);
    }

    private static int distance(int first, int second) {
        int result = 0;
        for (int shift = 0; shift <= 16; shift += 8) result = Math.max(result, Math.abs((first >> shift & 0xFF) - (second >> shift & 0xFF)));
        return result;
    }

    private static String itemsInHand() {
        int[] empty = hand(ItemStack.EMPTY, null);
        int upgrade = recolored(empty, hand(linked("terminal", "ae2"), "c7_hand_upgrade"));
        int backpack = recolored(empty, hand(variant(BackpackVariant.AE2), "c7_hand_variant"));
        server(() -> { player().getInventory().setItem(8, ItemStack.EMPTY); return null; });
        require(upgrade > 5000 && backpack > 5000, "Held items were not drawn: " + upgrade + " and " + backpack + " pixels");
        return "linked upgrade and AE2 backpack drawn in the hand: " + upgrade + " and " + backpack + " pixels";
    }

    private static int recolored(int[] before, int[] after) {
        int result = 0;
        for (int i = 0; i < before.length; i++) if (distance(before[i], after[i]) >= 60) result++;
        return result;
    }

    /** C3 and C6: every tab of one backpack opened, drawn and clicked through SDL. */
    private static void checkTabs(int bag) {
        for (String name : BAGS.get(bag)) {
            check("c3_" + name, () -> {
                var screen = openBackpack(bag);
                try (NativeImage before = capture(null)) {
                    var tab = openTab(screen, name);
                    frames(10);
                    try (NativeImage after = capture("c3_" + name)) {
                        int scale = MC.getWindow().getGuiScale();
                        int changed = 0;
                        for (int y = tab.getY() * scale; y < Math.min(after.getHeight(), (tab.getY() + tab.getHeight()) * scale); y++) {
                            for (int x = tab.getX() * scale; x < Math.min(after.getWidth(), (tab.getX() + tab.getWidth()) * scale); x++) {
                                int color = after.getPixel(x, y) & 0xFFFFFF;
                                require(color != MISSING_TEXTURE, "Missing texture in the tab");
                                if (color != (before.getPixel(x, y) & 0xFFFFFF)) changed++;
                            }
                        }
                        require(changed > 500, "The open tab was not drawn");
                        return tab.getClass().getSimpleName() + " " + tab.getWidth() + "x" + tab.getHeight();
                    }
                }
            });
            check("c6_" + name, () -> buttons(bag, name));
            closeScreen();
        }
    }

    private static String buttons(int bag, String name) {
        var screen = openBackpack(bag);
        var tab = openTab(screen, name);
        if (name.equals("terminal")) untilClient("terminal listing", 20, () -> !view(panel(tab)).isEmpty());
        frames(5);
        var tested = new ArrayList<String>();
        var hidden = new ArrayList<String>();
        for (var widget : descendants(tab)) {
            boolean toggle = widget instanceof ToggleButton<?>;
            boolean own = widget.getClass().getPackageName().endsWith("digitalstoragesexpansion.client") && widget instanceof ButtonBase
                    || widget.getClass().getSimpleName().equals("FuelBatchButton");
            // The labelled buttons of Crafting open other screens and are played in C5.
            // The anonymous buttons of the XP Pump move experience instead of changing a setting: see experience().
            if (!toggle && !own || List.of("Action", "").contains(widget.getClass().getSimpleName())) continue;
            String label = (toggle ? "toggle" : widget.getClass().getSimpleName()) + "@" + (widget.getX() - tab.getX()) + "," + (widget.getY() - tab.getY());
            if (!client(() -> (Boolean) field(widget, "visible"))) {
                hidden.add(label);
                continue;
            }
            // A condition without a potion in its filter is drawn disabled and must ignore the mouse.
            boolean disabled = widget.getClass().getSimpleName().equals("ConditionButton")
                    && client(() -> ((RemoteAlchemyUpgradeContainer) field(widget, "container")).hasNoFilter((Integer) field(widget, "slot")));
            if (disabled) continue;
            Supplier<String> state = () -> client(() -> toggle ? String.valueOf(((Supplier<?>) field(widget, "getState")).get())
                    : upgradeStack(tab).getComponents().toString());
            String initial = state.get();
            click(widget, SmokeInput.LEFT);
            until(label + " to answer the left button", 5, () -> !state.get().equals(initial));
            String afterLeft = state.get();
            click(widget, SmokeInput.RIGHT);
            if (widget.getClass().getSimpleName().equals("FuelBatchButton")) {
                frames(10);
                require(state.get().equals(afterLeft), label + " is a primary-only button but answered the right button");
            } else {
                until(label + " to answer the right button", 5, () -> !state.get().equals(afterLeft));
            }
            tested.add(label + " " + (toggle ? initial + ">" + afterLeft + ">" + state.get() : "changed"));
            // Some modes hide other controls, so every button starts from the state the tab opened with.
            for (int i = 0; i < 8 && !state.get().equals(initial); i++) click(widget, SmokeInput.LEFT);
        }
        require(!tested.isEmpty(), "No button was found; hidden: " + hidden);
        if (name.equals("alchemy")) require(tested.stream().anyMatch(label -> label.contains("21,43")), "The condition of the filtered potion was not tested");
        if (name.equals("xp_pump")) tested.add(experience(tab));
        // What the client shows is what the server stored.
        int slot = BAGS.get(bag).indexOf(name);
        Supplier<String> stored = () -> server(() -> BackpackWrapper.fromStack(player().getInventory().getItem(bag)).getUpgradeHandler()
                .getResource(slot).toStack().getComponentsPatch().toString());
        Supplier<String> shown = () -> client(() -> upgradeStack(tab).getComponentsPatch().toString());
        try {
            until("server settings of " + name, 5, () -> stored.get().equals(shown.get()));
        } catch (IllegalStateException different) {
            throw new IllegalStateException("Client shows " + shown.get() + " but the server stored " + stored.get());
        }
        return tested + (hidden.isEmpty() ? "" : "; hidden here: " + hidden);
    }

    /** The wheel over the level and the four actions of the XP Pump, with real experience going to the network and back. */
    private static String experience(UpgradeSettingsTab<?> tab) {
        var direction = descendants(tab).stream().filter(ToggleButton.class::isInstance).findFirst().orElseThrow();
        for (int i = 0; i < 4 && !client(() -> ((Supplier<?>) field(direction, "getState")).get()).toString().equals("OFF"); i++) click(direction, SmokeInput.LEFT);
        require(client(() -> ((Supplier<?>) field(direction, "getState")).get()).toString().equals("OFF"), "The pump could not be turned off");
        var level = descendants(tab).stream().filter(widget -> widget.getClass().getSimpleName().equals("LevelSelector")).findFirst().orElseThrow();
        String before = client(() -> upgradeStack(tab).getComponents().toString());
        client(() -> { SmokeInput.move(level.getX() + 9, level.getY() + 9); SmokeInput.wheel(1); return null; });
        untilClient("the wheel to change the level", 5, () -> !upgradeStack(tab).getComponents().toString().equals(before));

        server(() -> { player().giveExperienceLevels(10); return null; });
        int total = points();
        int row = ((WidgetBase) field(tab, "takeButton")).getY();
        var actions = descendants(tab).stream().filter(widget -> widget instanceof ButtonBase && widget.getY() == row)
                .sorted(java.util.Comparator.comparingInt(WidgetBase::getX)).toList();
        require(actions.size() == 4, "Expected take all, take, store and store all, found " + actions.size());
        click(actions.get(2), SmokeInput.LEFT);
        untilServer("Store to take one level", 5, () -> player().experienceLevel == 9);
        click(actions.get(1), SmokeInput.LEFT);
        untilServer("Take to return it", 5, () -> player().experienceLevel == 10);
        click(actions.get(3), SmokeInput.LEFT);
        until("Store all", 5, () -> points() == 0);
        click(actions.get(0), SmokeInput.LEFT);
        until("Take all to return " + total + " points", 5, () -> points() == total);
        server(() -> { player().giveExperienceLevels(-player().experienceLevel); return null; });
        return "wheel, store, take, store all and take all conserved " + total + " points";
    }

    private static int points() {
        return server(() -> net.p3pp3rf1y.sophisticatedcore.util.XpHelper.getPlayerTotalExperience(player()));
    }

    /** C4: the listing answers search and every mouse action, and the network pays exactly for each of them. */
    private static String terminal(int bag, String backend) {
        var network = NETWORKS.get(backend);
        closeScreen();
        var screen = openBackpack(bag);
        var panel = panel(openTab(screen, "terminal"));
        untilClient("listing of " + backend, 20, () -> view(panel).size() >= 3);
        frames(10);
        capture("c4_" + backend).close();
        int total = stored(network, Items.DIAMOND);
        require(total >= 64, "Fixture has only " + total + " diamonds");

        TextBox search = (TextBox) field(panel, "search");
        click(search, SmokeInput.LEFT);
        untilClient("SDL text input", 5, SmokeInput::textInputActive);
        client(() -> { SmokeInput.text("diam"); return null; });
        untilClient("search result", 5, () -> view(panel).size() == 1 && view(panel).getFirst().stack().is(Items.DIAMOND));
        capture("c4_" + backend + "_search").close();
        click(search, SmokeInput.RIGHT);
        untilClient("search cleared by the right button", 5, () -> search.getValue().isEmpty() && view(panel).size() >= 3);

        clickEntry(panel, Items.DIAMOND, SmokeInput.LEFT, false);
        carries(screen, 64);
        paid(network, total - 64);
        clickEntry(panel, Items.DIAMOND, SmokeInput.LEFT, false);
        carries(screen, 0);
        paid(network, total);
        clickEntry(panel, Items.DIAMOND, SmokeInput.RIGHT, false);
        carries(screen, 32);
        paid(network, total - 32);
        clickEntry(panel, Items.DIAMOND, SmokeInput.RIGHT, false);
        carries(screen, 31);
        paid(network, total - 31);
        clickEntry(panel, Items.DIAMOND, SmokeInput.LEFT, false);
        carries(screen, 0);
        paid(network, total);
        int owned = server(() -> player().getInventory().countItem(Items.DIAMOND));
        clickEntry(panel, Items.DIAMOND, SmokeInput.LEFT, true);
        untilServer("Shift + click", 5, () -> player().getInventory().countItem(Items.DIAMOND) == owned + 64);
        paid(network, total - 64);
        server(() -> {
            player().getInventory().clearOrCountMatchingItems(stack -> stack.is(Items.DIAMOND), false, 64, player().inventoryMenu.getCraftSlots());
            store(network, new ItemStack(Items.DIAMOND, 64));
            return null;
        });
        closeScreen();
        return "search, left 64, right 32, right returns 1, Shift + left 64; network conserved at " + total;
    }

    /** C4: a listing longer than the panel follows the mouse wheel. */
    private static String scroll() {
        var network = NETWORKS.get("ae2");
        server(() -> {
            BuiltInRegistries.ITEM.stream().filter(item -> new ItemStack(item).getMaxStackSize() == 64)
                    .filter(item -> !List.of(Items.AIR, Items.DIAMOND, Items.OAK_PLANKS, Items.COBBLESTONE).contains(item))
                    .limit(58).forEach(item -> store(network, new ItemStack(item)));
            return null;
        });
        var panel = panel(openTab(openBackpack(SMALL_BAG), "terminal"));
        untilClient("a listing longer than the panel", 10, () -> view(panel).size() >= 61);
        client(() -> {
            SmokeInput.move((Integer) invoke(panel, "gridLeft") + 9, (Integer) invoke(panel, "gridTop") + 9);
            SmokeInput.wheel(-1);
            return null;
        });
        untilClient("the wheel to scroll down", 5, () -> (Integer) field(panel, "scrollRow") > 0);
        frames(5);
        capture("c4_scroll").close();
        client(() -> { SmokeInput.wheel(1); return null; });
        untilClient("the wheel to scroll back", 5, () -> (Integer) field(panel, "scrollRow") == 0);
        closeScreen();
        return "61 entries scrolled down and back";
    }

    /** C5: typing, paging and choosing in the recipe list. */
    private static String recipeSelector() {
        closeScreen();
        var screen = openBackpack(UPGRADES_BAG);
        var tab = openTab(screen, "crafting");
        if (!client(() -> (Boolean) field(tab, "manualControlsVisible"))) {
            var action = descendants(tab).stream().filter(widget -> widget.getClass().getSimpleName().equals("Action")).findFirst().orElseThrow();
            click(action, SmokeInput.LEFT);
            untilClient("manual controls", 5, () -> (Boolean) field(tab, "manualControlsVisible"));
        }
        click((WidgetBase) field(tab, "chooseRecipeButton"), SmokeInput.LEFT);
        untilClient("recipe list", 10, () -> field(screen, "modalOverlay") != null);
        var selector = (WidgetBase) client(() -> field(screen, "modalOverlay"));
        untilClient("recipe catalog", 20, () -> ((List<?>) field(selector, "visibleEntries")).size() > 100);
        int all = client(() -> ((List<?>) field(selector, "visibleEntries")).size());
        capture("c5_selector").close();

        client(() -> { SmokeInput.key(SmokeInput.PAGE_DOWN); return null; });
        untilClient("Page Down", 5, () -> (Integer) field(selector, "offset") > 1);
        int page = client(() -> (Integer) field(selector, "offset"));
        client(() -> { SmokeInput.key(SmokeInput.PAGE_UP); return null; });
        untilClient("Page Up", 5, () -> (Integer) field(selector, "offset") == 0);
        client(() -> { SmokeInput.move(selector.getX() + 20, selector.getY() + 50); SmokeInput.wheel(-1); return null; });
        untilClient("wheel", 5, () -> (Integer) field(selector, "offset") == 1);

        untilClient("SDL text input", 5, SmokeInput::textInputActive);
        client(() -> { SmokeInput.text("minecraft:chestx"); return null; });
        untilClient("no result", 5, () -> ((List<?>) field(selector, "visibleEntries")).isEmpty());
        client(() -> { SmokeInput.key(SmokeInput.BACKSPACE); return null; });
        untilClient("filtered recipes", 5, () -> {
            int size = ((List<?>) field(selector, "visibleEntries")).size();
            return size > 0 && size < all;
        });
        capture("c5_selector_search").close();
        clickAt(selector.getX() + 30, selector.getY() + 38 + 8, SmokeInput.LEFT, false);
        var remote = (RemoteCraftingUpgradeContainer) client(() -> field(tab, "remote"));
        untilClient("chosen recipe", 5, () -> field(screen, "modalOverlay") == null && Identifier.withDefaultNamespace("chest").equals(remote.getSelectedRecipe()));
        return all + " recipes, page of " + page + ", typed search, chose " + remote.getSelectedRecipe();
    }

    /** C5: the chosen recipe pulls exactly its ingredients from the linked network. */
    private static String fetchIngredients() {
        var network = NETWORKS.get("ae2");
        int planks = stored(network, Items.OAK_PLANKS);
        var screen = (StorageScreenBase<?>) client(() -> MC.gui.screen());
        var tab = client(() -> screen.getUpgradeSettingsControl().getOpenTab().orElseThrow());
        // JEI's search bar covers the right end of this button in a window this small, so use the part a player can see.
        var fetch = (WidgetBase) field(tab, "fetchIngredientsButton");
        clickAt(fetch.getX() + 10, fetch.getY() + fetch.getHeight() / 2.0, SmokeInput.LEFT, false);
        untilServer("ingredients", 10, () -> stored(network, Items.OAK_PLANKS) == planks - 8);
        frames(10);
        capture("c5_fetch").close();
        closeScreen();
        return "eight planks left the network";
    }

    /** AE Infinity Booster cards in the linked access point, as in INFINITY_BOOSTERS.md. */
    private static String infinityBooster() {
        var network = NETWORKS.get("ae2");
        return server(() -> {
            var far = new SourceLocation(Level.OVERWORLD, new Vec3(5000, 100, 5000));
            var nether = new SourceLocation(Level.NETHER, new Vec3(0, 100, 0));
            var point = (appeng.blockentity.networking.WirelessAccessPointBlockEntity) player().level().getBlockEntity(network.endpoint());
            require(!reaches(network, far) && !reaches(network, nether), "Reached without a card");
            point.getInternalInventory().setItemDirect(0, item("aeinfinitybooster", "infinity_card"));
            require(reaches(network, far) && !reaches(network, nether), "Infinity Card must cover its own dimension only");
            point.getInternalInventory().setItemDirect(0, item("aeinfinitybooster", "dimension_card"));
            require(reaches(network, far) && reaches(network, nether), "Dimension Card must cover every dimension");
            point.getInternalInventory().setItemDirect(0, ItemStack.EMPTY);
            require(!reaches(network, far), "Reach survived the removed card");
            return "no card, Infinity Card and Dimension Card";
        });
    }

    // ----- game helpers -----

    private static ServerPlayer player() {
        return MC.getSingleplayerServer().getPlayerList().getPlayers().getFirst();
    }

    private static Item item(String upgrade) {
        return ModItems.ITEMS.getEntries().stream().filter(entry -> entry.getId().getPath().equals("remote_" + upgrade + "_upgrade"))
                .findFirst().orElseThrow().get();
    }

    private static ItemStack item(String namespace, String path) {
        var key = Identifier.fromNamespaceAndPath(namespace, path);
        require(BuiltInRegistries.ITEM.containsKey(key), "Missing item " + key);
        return new ItemStack(BuiltInRegistries.ITEM.getValue(key));
    }

    private static ItemStack linked(String upgrade, String backend) {
        var stack = new ItemStack(item(upgrade));
        EndpointBinding.write(stack, NETWORKS.get(backend).binding());
        return stack;
    }

    private static ItemStack backpack(int index) {
        List<String> upgrades = BAGS.get(index);
        String backend = BAG_NETWORKS.get(index);
        var bag = new ItemStack(index == SMALL_BAG ? net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.BACKPACK.get()
                : net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.NETHERITE_BACKPACK.get());
        var storage = BackpackWrapper.fromStack(bag);
        storage.onInit(player().level());
        for (int slot = 0; slot < upgrades.size(); slot++) {
            storage.getUpgradeHandler().set(slot, ItemResource.of(linked(upgrades.get(slot), backend)), 1);
        }
        storage.getUpgradeHandler().getSlotWrappers().values().forEach(wrapper -> {
            if (!(wrapper instanceof RemoteAlchemyUpgradeWrapper alchemy)) return;
            var potion = new ItemStack(Items.POTION);
            potion.set(net.minecraft.core.component.DataComponents.POTION_CONTENTS,
                    new net.minecraft.world.item.alchemy.PotionContents(net.minecraft.world.item.alchemy.Potions.FIRE_RESISTANCE));
            alchemy.getFilterLogic().getFilterHandler().setStackInSlot(0, potion);
        });
        return bag;
    }

    private static ItemStack variant(BackpackVariant variant) {
        var stack = new ItemStack(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.BACKPACK.get());
        BackpackItem.setColors(stack, 0xFF000000 | variant.mainColor(), 0xFF000000 | variant.accentColor());
        return stack;
    }

    private static void placeBackpacks(List<ItemStack> stacks) {
        server(() -> {
            var level = player().level();
            for (int i = 0; i < stacks.size(); i++) {
                var pos = base.offset(i * 2 - 2, 0, -3);
                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(pos, net.p3pp3rf1y.sophisticatedbackpacks.init.ModBlocks.BACKPACK.get().defaultBlockState());
                var placed = (BackpackBlockEntity) level.getBlockEntity(pos);
                placed.setBackpack(stacks.get(i));
                placed.setChanged();
                level.sendBlockUpdated(pos, placed.getBlockState(), placed.getBlockState(), 3);
            }
            return null;
        });
        frames(60);
    }

    private static void store(RealNetworks network, ItemStack stack) {
        require(network.target(player()).insert(stack, player()).isEmpty(), network.backend() + " fixture is full");
    }

    private static int stored(RealNetworks network, Item item) {
        return server(() -> (int) network.target(player()).getAvailableItemAmounts(player()).stream()
                .filter(value -> value.exemplar().is(item)).mapToLong(StoredItemAmount::amount).sum());
    }

    private static boolean reaches(RealNetworks network, SourceLocation source) {
        return StorageAdapterRegistry.connect(player(), network.binding(), source, StorageOperation.INSERT).target().isPresent();
    }

    private static void carries(StorageScreenBase<?> screen, int count) {
        untilServer("server cursor of " + count, 5, () -> player().containerMenu.getCarried().getCount() == count);
        untilClient("client cursor of " + count, 5, () -> screen.getMenu().getCarried().getCount() == count);
    }

    private static void paid(RealNetworks network, int expected) {
        until("network stock of " + expected, 5, () -> stored(network, Items.DIAMOND) == expected);
    }

    // ----- screen helpers -----

    private static void selectSlot(int slot) {
        client(() -> { MC.player.getInventory().setSelectedSlot(slot); return null; });
    }

    /** Right click with the backpack in hand, like a player; looking up so no block takes the click. */
    private static StorageScreenBase<?> openBackpack(int bag) {
        if (client(() -> MC.gui.screen() instanceof StorageScreenBase<?>) && client(() -> MC.player.getInventory().getSelectedSlot()) == bag) {
            return (StorageScreenBase<?>) client(() -> MC.gui.screen());
        }
        closeScreen();
        selectSlot(bag);
        client(() -> { MC.player.setXRot(-80); return null; });
        frames(10);
        client(() -> { SmokeInput.press(10, 10, SmokeInput.RIGHT, false); return null; });
        frames(4);
        client(() -> { SmokeInput.release(10, 10, SmokeInput.RIGHT); return null; });
        untilClient("backpack screen", 10, () -> MC.gui.screen() instanceof StorageScreenBase<?>);
        frames(10);
        return (StorageScreenBase<?>) client(() -> MC.gui.screen());
    }

    private static UpgradeSettingsTab<?> openTab(StorageScreenBase<?> screen, String upgrade) {
        String type = Arrays.stream(upgrade.split("_")).map(part -> part.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + part.substring(1))
                .collect(java.util.stream.Collectors.joining("", "Remote", "UpgradeTab"));
        var control = screen.getUpgradeSettingsControl();
        var tab = (UpgradeSettingsTab<?>) client(() -> control.children().stream().filter(child -> child.getClass().getSimpleName().equals(type))
                .findFirst().orElseThrow(() -> new IllegalStateException("No tab " + type)));
        if (client(() -> control.getOpenTab().filter(current -> current == tab).isPresent())) return tab;
        // The open tab covers the icons below it, and the backpack remembers it between openings.
        var open = client(() -> control.getOpenTab().orElse(null));
        if (open != null) {
            click(tabIcon(open), SmokeInput.LEFT);
            untilClient("the previous tab to close", 5, () -> control.getOpenTab().isEmpty());
            frames(5);
        }
        click(tabIcon(tab), SmokeInput.LEFT);
        untilClient(type + " to open", 5, () -> control.getOpenTab().filter(current -> current == tab).isPresent());
        return tab;
    }

    private static WidgetBase tabIcon(ContainerEventHandler tab) {
        return descendants(tab).stream().filter(ButtonBase.class::isInstance).findFirst().orElseThrow();
    }

    private static List<WidgetBase> descendants(ContainerEventHandler root) {
        return client(() -> {
            var found = new ArrayList<WidgetBase>();
            var pending = new java.util.ArrayDeque<GuiEventListener>(root.children());
            while (!pending.isEmpty()) {
                var next = pending.removeFirst();
                if (next instanceof WidgetBase widget) found.add(widget);
                if (next instanceof ContainerEventHandler parent) parent.children().forEach(pending::addLast);
            }
            return found;
        });
    }

    private static WidgetBase panel(UpgradeSettingsTab<?> tab) {
        return (WidgetBase) field(tab, "panel");
    }

    @SuppressWarnings("unchecked")
    private static List<RemoteTerminalRepository.Entry> view(WidgetBase panel) {
        return (List<RemoteTerminalRepository.Entry>) field(panel, "view");
    }

    private static ItemStack upgradeStack(UpgradeSettingsTab<?> tab) {
        return ((UpgradeContainerBase<?, ?>) field(tab, "upgradeContainer")).getUpgradeStack();
    }

    private static void clickEntry(WidgetBase panel, Item item, int button, boolean shift) {
        int[] position = client(() -> {
            var entries = view(panel);
            int index = 0;
            while (!entries.get(index).stack().is(item)) index++;
            int columns = (Integer) invoke(field(panel, "layout"), "columns");
            return new int[] {(Integer) invoke(panel, "gridLeft") + index % columns * 18 + 9, (Integer) invoke(panel, "gridTop") + index / columns * 18 + 9};
        });
        clickAt(position[0], position[1], button, shift);
    }

    private static void click(WidgetBase widget, int button) {
        int[] center = client(() -> new int[] {widget.getX() + widget.getWidth() / 2, widget.getY() + widget.getHeight() / 2});
        clickAt(center[0], center[1], button, false);
    }

    private static void clickAt(double x, double y, int button, boolean shift) {
        client(() -> { SmokeInput.press(x, y, button, shift); return null; });
        frames(3);
        client(() -> { SmokeInput.release(x, y, button); return null; });
        frames(3);
    }

    private static void closeScreen() {
        client(() -> {
            if (MC.gui.screen() instanceof StorageScreenBase<?>) MC.player.closeContainer();
            else if (MC.gui.screen() != null) MC.gui.setScreen(null);
            return null;
        });
        untilClient("closed screen", 5, () -> MC.gui.screen() == null);
        frames(3);
    }

    private static Object field(Object owner, String name) {
        for (Class<?> type = owner.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(owner);
            } catch (NoSuchFieldException next) {
                // Declared further up.
            } catch (IllegalAccessException denied) {
                throw new IllegalStateException(denied);
            }
        }
        throw new IllegalStateException("No field " + name + " in " + owner.getClass());
    }

    private static Object invoke(Object owner, String name) {
        try {
            var method = owner.getClass().getDeclaredMethod(name);
            method.setAccessible(true);
            return method.invoke(owner);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException(failure);
        }
    }

    // ----- item grid and captures -----

    /** Flat background and fixed cells, so a cell can be read back without knowing anything about the models. */
    private static final class ItemGrid extends Screen {
        private static final int COLUMNS = 12;
        private static final int CELL = 24;
        private static final int BACKGROUND = 0x204060;
        private final List<ItemStack> stacks;

        private ItemGrid(List<ItemStack> stacks) {
            super(Component.literal("Smoke"));
            this.stacks = stacks;
        }

        @Override
        public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            graphics.fill(0, 0, width, height, 0xFF000000 | BACKGROUND);
        }

        @Override
        public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            for (int i = 0; i < stacks.size(); i++) graphics.item(stacks.get(i), x(i), y(i));
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }

        private static int x(int index) {
            return 8 + index % COLUMNS * CELL;
        }

        private static int y(int index) {
            return 8 + index / COLUMNS * CELL;
        }
    }

    private static void showItems(List<ItemStack> stacks) {
        client(() -> { MC.gui.setScreen(new ItemGrid(stacks)); return null; });
        frames(5);
    }

    private static int[] cell(NativeImage image, int index) {
        int scale = MC.getWindow().getGuiScale();
        int size = 16 * scale;
        int[] pixels = new int[size * size];
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            pixels[y * size + x] = image.getPixel(ItemGrid.x(index) * scale + x, ItemGrid.y(index) * scale + y) & 0xFFFFFF;
        }
        return pixels;
    }

    private static void requireDrawn(NativeImage image, int index) {
        int drawn = 0;
        for (int color : cell(image, index)) {
            require(color != MISSING_TEXTURE, "Missing texture in cell " + index);
            if (color != ItemGrid.BACKGROUND) drawn++;
        }
        require(drawn > 100, "Nothing drawn in cell " + index);
    }

    private static int difference(NativeImage first, int a, NativeImage second, int b) {
        int[] left = cell(first, a);
        int[] right = cell(second, b);
        int different = 0;
        for (int i = 0; i < left.length; i++) if (left[i] != right[i]) different++;
        return different;
    }

    /** Holds the stack and reads the lower right of the view, where the main hand is drawn, above the hotbar. */
    private static int[] hand(ItemStack held, String name) {
        server(() -> { player().getInventory().setItem(8, held); return null; });
        selectSlot(8);
        untilClient("the held item", 5, () -> ItemStack.isSameItem(MC.player.getMainHandItem(), held));
        // The hand lowers and rises again when the item changes; that takes game ticks, not frames.
        sleep(1200);
        try (NativeImage image = capture(name)) {
            int left = image.getWidth() * 3 / 5;
            int top = image.getHeight() / 2;
            int height = image.getHeight() / 2 - 60;
            int[] pixels = new int[(image.getWidth() - left) * height];
            int index = 0;
            for (int y = top; y < top + height; y++) for (int x = left; x < image.getWidth(); x++) {
                int color = image.getPixel(x, y) & 0xFFFFFF;
                require(color != MISSING_TEXTURE, "Missing texture in the hand");
                pixels[index++] = color;
            }
            return pixels;
        }
    }

    private static NativeImage capture(String name) {
        var result = new CompletableFuture<NativeImage>();
        client(() -> { Screenshot.takeScreenshot(MC.gameRenderer.mainRenderTarget(), result::complete); return null; });
        try {
            NativeImage image = result.get(20, TimeUnit.SECONDS);
            if (name != null) {
                Files.createDirectories(Path.of(OUTPUT));
                image.writeToFile(Path.of(OUTPUT, name + ".png"));
            }
            return image;
        } catch (Exception failure) {
            throw new IllegalStateException("Capture failed", failure);
        }
    }

    // ----- threads, waits and report -----

    private static <T> T client(Callable<T> action) {
        return call(MC.submit(() -> attempt(action)));
    }

    private static <T> T server(Callable<T> action) {
        var server = MC.getSingleplayerServer();
        return server.isSameThread() ? attempt(action) : call(server.submit(() -> attempt(action)));
    }

    private static <T> T attempt(Callable<T> action) {
        try {
            return action.call();
        } catch (RuntimeException failure) {
            throw failure;
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
    }

    private static <T> T call(CompletableFuture<T> future) {
        try {
            return future.get(60, TimeUnit.SECONDS);
        } catch (java.util.concurrent.ExecutionException failure) {
            throw failure.getCause() instanceof RuntimeException cause ? cause : new IllegalStateException(failure.getCause());
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
    }

    private static void frames(int count) {
        int target = frames + count;
        until(count + " frames", 30, () -> frames >= target);
    }

    private static void untilClient(String what, int seconds, Callable<Boolean> condition) {
        until(what, seconds, () -> client(condition));
    }

    private static void untilServer(String what, int seconds, Callable<Boolean> condition) {
        until(what, seconds, () -> server(condition));
    }

    private static void until(String what, int seconds, Supplier<Boolean> condition) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
        while (!condition.get()) {
            if (System.nanoTime() > deadline) throw new IllegalStateException("Timed out waiting for " + what);
            sleep(20);
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException stopped) {
            throw new IllegalStateException(stopped);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }

    private static void check(String id, Callable<String> action) {
        try {
            RESULTS.put(id, new String[] {"true", action.call()});
        } catch (Throwable failure) {
            RESULTS.put(id, new String[] {"false", describe(failure)});
            try {
                capture("failed_" + id).close();
                closeScreen();
            } catch (RuntimeException unavailable) {
                // The first failure is the one worth reporting.
            }
        }
    }

    private static String describe(Throwable failure) {
        return failure + " at " + Arrays.stream(failure.getStackTrace()).filter(frame -> frame.getClassName().contains("radaeli"))
                .limit(4).map(frame -> frame.getFileName() + ":" + frame.getLineNumber()).toList();
    }

    private static synchronized void writeReport() {
        var checks = new JsonArray();
        RESULTS.forEach((id, result) -> {
            var check = new JsonObject();
            check.addProperty("id", id);
            check.addProperty("passed", Boolean.parseBoolean(result[0]));
            check.addProperty("detail", result[1]);
            checks.add(check);
        });
        var report = new JsonObject();
        report.add("checks", checks);
        try {
            Files.createDirectories(Path.of(OUTPUT));
            Files.writeString(Path.of(OUTPUT, "report.json"), new GsonBuilder().setPrettyPrinting().create().toJson(report));
        } catch (java.io.IOException failure) {
            LogManager.getLogger().error("Could not write the smoke report", failure);
        }
    }
}
