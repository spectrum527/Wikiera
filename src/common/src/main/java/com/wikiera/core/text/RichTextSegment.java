package com.wikiera.core.text;

import com.wikiera.core.model.WikiAnchor;
import java.util.Optional;

/**
 * Sealed hierarchy representing parsed inline segments produced by {@link RichTextParser}.
 */
public sealed interface RichTextSegment
        permits RichTextSegment.Plain,
                RichTextSegment.Link,
                RichTextSegment.Keybind,
                RichTextSegment.ItemRef {

    /** Active text styling for this segment. */
    TextStyle style();

    /** Plain styled text run. */
    record Plain(String text, TextStyle style) implements RichTextSegment {
        public Plain {
            text = text == null ? "" : text;
            style = style == null ? TextStyle.EMPTY : style;
        }
    }

    /**
     * Inline wiki hyperlink parsed from {@code §<link;target;label>}.
     *
     * @param target raw target anchor string (e.g. {@code mhera:getting_started#rubber})
     * @param label visible link text (defaults to {@code target} if omitted)
     * @param style active text styling at the link position
     */
    record Link(String target, String label, TextStyle style) implements RichTextSegment {
        public Link {
            target = target == null ? "" : target.trim();
            label = (label == null || label.isEmpty()) ? target : label;
            style = style == null ? TextStyle.EMPTY : style;
        }

        /** Attempts to parse {@link #target} into a {@link WikiAnchor}. */
        public Optional<WikiAnchor> anchor(String defaultNamespace) {
            return WikiAnchor.tryParse(target, defaultNamespace);
        }
    }

    /**
     * Dynamic keybinding chip parsed from {@code §<key;key.bind.name>}.
     *
     * @param keyName Minecraft key mapping translation key (e.g. {@code key.wikiera.open_wiki})
     * @param style active text styling
     */
    record Keybind(String keyName, TextStyle style) implements RichTextSegment {
        public Keybind {
            keyName = keyName == null ? "" : keyName.trim();
            style = style == null ? TextStyle.EMPTY : style;
        }
    }

    /**
     * Inline clickable item reference parsed from {@code §<item;ns:item_id>}.
     *
     * @param itemId item registry ID (e.g. {@code mhera:wrench})
     * @param style active text styling
     */
    record ItemRef(String itemId, TextStyle style) implements RichTextSegment {
        public ItemRef {
            itemId = itemId == null ? "" : itemId.trim();
            style = style == null ? TextStyle.EMPTY : style;
        }
    }
}
