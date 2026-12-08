package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Client-side search, following the syntax players know from native terminals: plain words match the display
 * name, {@code @mod} matches the mod id or name and {@code #tag} matches item tags. Every term must match.
 */
public final class TerminalQuery {
    public static final TerminalQuery ALL = new TerminalQuery(List.of());

    private final List<Term> terms;

    private TerminalQuery(List<Term> terms) {
        this.terms = List.copyOf(terms);
    }

    public static TerminalQuery parse(String raw) {
        if (raw == null || raw.isBlank()) return ALL;
        List<Term> terms = new ArrayList<>();
        for (String token : raw.strip().toLowerCase(Locale.ROOT).split("\\s+")) {
            if (token.startsWith("@")) {
                if (token.length() > 1) terms.add(new Term(Kind.MOD, token.substring(1)));
            } else if (token.startsWith("#")) {
                if (token.length() > 1) terms.add(new Term(Kind.TAG, token.substring(1)));
            } else {
                terms.add(new Term(Kind.NAME, token));
            }
        }
        return terms.isEmpty() ? ALL : new TerminalQuery(terms);
    }

    public boolean isEmpty() {
        return terms.isEmpty();
    }

    /** Lets callers skip computing tag facts, which are the most expensive to collect. */
    public boolean usesTags() {
        return terms.stream().anyMatch(term -> term.kind() == Kind.TAG);
    }

    public List<Term> terms() {
        return terms;
    }

    public boolean matches(Facts facts) {
        for (Term term : terms) {
            boolean matched = switch (term.kind()) {
                case NAME -> facts.name().contains(term.text());
                case MOD -> facts.modId().contains(term.text()) || facts.modName().contains(term.text());
                case TAG -> anyContains(facts.tags(), term.text());
            };
            if (!matched) return false;
        }
        return true;
    }

    private static boolean anyContains(Iterable<String> values, String text) {
        for (String value : values) {
            if (value.contains(text)) return true;
        }
        return false;
    }

    public enum Kind { NAME, MOD, TAG }

    public record Term(Kind kind, String text) {
    }

    /** Lower-case search facts of one entry. Implementations may compute tags lazily. */
    public interface Facts {
        String name();

        String modId();

        String modName();

        Iterable<String> tags();
    }
}
