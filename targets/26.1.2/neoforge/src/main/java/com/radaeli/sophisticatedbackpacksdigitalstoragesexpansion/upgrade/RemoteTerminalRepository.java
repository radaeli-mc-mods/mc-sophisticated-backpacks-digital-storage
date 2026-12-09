package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal.TerminalQuery;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal.TerminalViewPlanner;

/**
 * Client copy of an open terminal session, filled from {@link RemoteTerminalSyncPayload}. Search and sorting run
 * locally, like native terminals, so typing never round-trips to the server. Search facts are computed once per
 * identity; tags only when a {@code #tag} query first needs them.
 */
public final class RemoteTerminalRepository {
    private static final Map<String, String> MOD_NAMES = new HashMap<>();
    private final Map<Long, Entry> entries = new HashMap<>();
    private int revision;

    public void clear() {
        entries.clear();
        revision++;
    }

    public void apply(RemoteTerminalSyncPayload payload) {
        if (payload.full()) entries.clear();
        for (RemoteTerminalSyncPayload.Entry update : payload.entries()) {
            Entry existing = entries.get(update.serial());
            if (!update.stack().isEmpty()) {
                entries.put(update.serial(), new Entry(update.serial(), update.stack().copyWithCount(1), update.amount()));
            } else if (existing != null) {
                existing.amount = update.amount();
            }
        }
        for (long serial : payload.removed()) entries.remove(serial);
        revision++;
    }

    /** Changes whenever the content changes, so views rebuild only when needed. */
    public int revision() {
        return revision;
    }

    public int size() {
        return entries.size();
    }

    public Collection<Entry> entries() {
        return entries.values();
    }

    public List<Entry> view(TerminalQuery query, TerminalViewPlanner.Sort sort, boolean descending) {
        return TerminalViewPlanner.plan(entries.values(), query, sort, descending);
    }

    public static final class Entry implements TerminalViewPlanner.Entry {
        private final long serial;
        private final ItemStack stack;
        private final String name;
        private final String modId;
        private long amount;
        private List<String> tags;

        private Entry(long serial, ItemStack stack, long amount) {
            this.serial = serial;
            this.stack = stack;
            this.amount = amount;
            this.name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
            this.modId = BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace();
        }

        public ItemStack stack() {
            return stack;
        }

        @Override
        public long serial() {
            return serial;
        }

        @Override
        public long amount() {
            return amount;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public String modId() {
            return modId;
        }

        @Override
        public String modName() {
            return MOD_NAMES.computeIfAbsent(modId, id -> ModList.get().getModContainerById(id)
                    .map(container -> container.getModInfo().getDisplayName().toLowerCase(Locale.ROOT)).orElse(id));
        }

        @Override
        public Iterable<String> tags() {
            if (tags == null) {
                tags = stack.typeHolder().tags().map(tag -> tag.location().toString()).toList();
            }
            return tags;
        }
    }
}
