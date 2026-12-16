package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionDiagnosticsView;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionHealthResolver;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionHealthState;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageEndpoint;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageText;

/** Wording of the connection state, shared by the tab labels and the Remote Terminal. */
final class ConnectionDiagnosticsText {
    private static final String MOD = "sophisticated_backpacks_digital_storages_expansion";
    private static final String KEY = "gui." + MOD + ".diagnostics.";

    private ConnectionDiagnosticsText() {
    }

    static MutableComponent title(ConnectionDiagnosticsView view) {
        if (!view.synced()) return Component.translatable(KEY + "checking");
        if (view.state() == ConnectionHealthState.UNLINKED) return Component.translatable("gui." + MOD + ".not_linked");
        if (view.state() == ConnectionHealthState.PARTIAL) {
            return Component.translatable(KEY + "state.partial_"
                    + (view.has(ConnectionHealthResolver.FLAG_INSERT_OK) ? "insert" : "extract"));
        }
        return Component.translatable(KEY + "state." + name(view.state()));
    }

    /** Only failures have something for the player to do. */
    static Optional<MutableComponent> hint(ConnectionDiagnosticsView view) {
        return view.synced() && view.state().severity() == ConnectionHealthState.Severity.ERROR
                ? Optional.of(Component.translatable(KEY + "hint." + name(view.state()))) : Optional.empty();
    }

    static List<Component> tooltip(Optional<StorageEndpoint> endpoint, ConnectionDiagnosticsView view) {
        List<Component> lines = new ArrayList<>();
        if (endpoint.isEmpty()) {
            lines.add(Component.translatable("item." + MOD + ".linked_upgrade.hint"));
            lines.add(Component.translatable("gui." + MOD + ".not_linked").withStyle(ChatFormatting.GRAY));
            return lines;
        }
        lines.add(StorageText.endpoint("gui." + MOD + ".endpoint", endpoint.get()));
        lines.add(title(view).withStyle(color(view.severity(true))));
        hint(view).ifPresent(hint -> lines.add(hint.withStyle(ChatFormatting.GRAY)));
        if (view.has(ConnectionHealthResolver.FLAG_PENDING)) {
            lines.add(Component.translatable("message." + MOD + ".pending_reservation").withStyle(ChatFormatting.GOLD));
        }
        if (view.has(ConnectionHealthResolver.FLAG_DISABLED)) {
            lines.add(Component.translatable("message." + MOD + ".disabled").withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    private static ChatFormatting color(ConnectionHealthState.Severity severity) {
        return switch (severity) {
            case NONE -> ChatFormatting.GRAY;
            case OK -> ChatFormatting.GREEN;
            case WARN -> ChatFormatting.GOLD;
            case ERROR -> ChatFormatting.RED;
        };
    }

    private static String name(ConnectionHealthState state) {
        return state.name().toLowerCase(Locale.ROOT);
    }
}
