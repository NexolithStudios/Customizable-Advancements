package com.nexolith.customizableadvancements.client.screen;

import com.nexolith.customizableadvancements.client.CriterionNames;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.DisplayInfo;

/**
 * A parsed search: every term must match. Plain words match the title, description or a
 * criterion name; "quoted phrases" match as a whole. Filters: is:done, is:todo, is:started,
 * is:pinned, is:new, type:task/goal/challenge, tab:name, id:text. A leading "-" negates a
 * term. Filter values match by prefix, so "is:d" already means is:done.
 */
final class SearchQuery {
  /** What a query needs to know about advancements beyond their display. */
  interface Context {
    boolean done(AdvancementNode node);

    /** Some criteria done, but not all. */
    boolean started(AdvancementNode node);

    boolean pinned(AdvancementNode node);

    boolean isNew(AdvancementNode node);

    /** The node's tab title and id, lowercase. */
    String tabText(AdvancementNode node);
  }

  private enum Key {
    TEXT,
    IS,
    TYPE,
    TAB,
    ID,
  }

  private record Term(Key key, String value, boolean negated) {}

  private static final List<String> STATES = List.of(
    "done",
    "todo",
    "started",
    "pinned",
    "new"
  );
  private static final List<String> TYPES = List.of(
    "task",
    "goal",
    "challenge"
  );

  static final SearchQuery EMPTY = new SearchQuery(List.of());

  private final List<Term> terms;

  private SearchQuery(List<Term> terms) {
    this.terms = terms;
  }

  boolean isEmpty() {
    return terms.isEmpty();
  }

  static SearchQuery parse(String raw) {
    List<Term> terms = new ArrayList<>();
    for (String token : tokenize(raw.toLowerCase(Locale.ROOT))) {
      boolean negated = token.length() > 1 && token.startsWith("-");
      if (negated) token = token.substring(1);
      int colon = token.indexOf(':');
      Key key = Key.TEXT;
      String value = token;
      if (colon > 0) {
        switch (token.substring(0, colon)) {
          case "is" -> key = Key.IS;
          case "type" -> key = Key.TYPE;
          case "tab" -> key = Key.TAB;
          case "id" -> key = Key.ID;
          default -> {
          }
        }
        if (key != Key.TEXT) value = token.substring(colon + 1);
      }
      if (key == Key.IS) {
        if (value.equals("incomplete")) value = "todo";
        value = byPrefix(STATES, value);
      } else if (key == Key.TYPE) {
        value = byPrefix(TYPES, value);
      }
      // Half-typed or unknown filters ("is:", "type:x") don't filter anything yet
      if (value == null || value.isEmpty()) continue;
      terms.add(new Term(key, value, negated));
    }
    return terms.isEmpty() ? EMPTY : new SearchQuery(List.copyOf(terms));
  }

  boolean matches(AdvancementNode node, Context context) {
    for (Term term : terms) {
      if (test(term, node, context) == term.negated()) return false;
    }
    return true;
  }

  private static boolean test(
    Term term,
    AdvancementNode node,
    Context context
  ) {
    DisplayInfo d = node.holder().value().display().orElseThrow();
    String value = term.value();
    return switch (term.key()) {
      case IS -> switch (value) {
        case "done" -> context.done(node);
        case "todo" -> !context.done(node);
        case "started" -> context.started(node);
        case "pinned" -> context.pinned(node);
        case "new" -> context.isNew(node);
        default -> true;
      };
      case TYPE -> d.getType().getSerializedName().equals(value);
      case TAB -> context.tabText(node).contains(value);
      case ID -> node.holder().id().toString().contains(value);
      case TEXT -> text(node, d, value);
    };
  }

  private static boolean text(
    AdvancementNode node,
    DisplayInfo d,
    String value
  ) {
    if (d.getTitle().getString().toLowerCase(Locale.ROOT).contains(value)) {
      return true;
    }
    if (
      d.getDescription().getString().toLowerCase(Locale.ROOT).contains(value)
    ) return true;
    for (String criterion : node.holder().value().criteria().keySet()) {
      if (
        CriterionNames.get(node, criterion)
          .toLowerCase(Locale.ROOT)
          .contains(value)
      ) return true;
    }
    return false;
  }

  private static String byPrefix(List<String> options, String value) {
    if (value.isEmpty()) return null;
    for (String option : options) {
      if (option.startsWith(value)) return option;
    }
    return null;
  }

  /** Splits on spaces, keeping "quoted phrases" together. */
  private static List<String> tokenize(String raw) {
    List<String> tokens = new ArrayList<>();
    StringBuilder current = new StringBuilder();
    boolean quoted = false;
    for (int i = 0; i < raw.length(); i++) {
      char c = raw.charAt(i);
      if (c == '"') {
        quoted = !quoted;
      } else if (Character.isWhitespace(c) && !quoted) {
        if (!current.isEmpty()) tokens.add(current.toString());
        current.setLength(0);
      } else {
        current.append(c);
      }
    }
    if (!current.isEmpty()) tokens.add(current.toString());
    return tokens;
  }
}
