package com.erawiki.core.nav;

import com.erawiki.core.model.WikiAnchor;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.Optional;

/**
 * True dual-stack browser-style navigation history storing {@link WikiAnchor} and scroll offsets.
 *
 * <p>Navigating to a new anchor pushes the previous state onto {@code backStack} and clears
 * {@code forwardStack}. Moving back pushes the current state onto {@code forwardStack}, and
 * moving forward restores it.
 */
public final class NavigationHistory {

    private static final int DEFAULT_MAX_DEPTH = 128;

    private final int maxDepth;
    private final Deque<HistoryEntry> backStack = new ArrayDeque<>();
    private final Deque<HistoryEntry> forwardStack = new ArrayDeque<>();
    private HistoryEntry current;

    /** Creates a history instance with default maximum depth (128). */
    public NavigationHistory() {
        this(DEFAULT_MAX_DEPTH);
    }

    /**
     * Creates a history instance with a custom maximum back-stack depth.
     *
     * @param maxDepth maximum number of entries retained in the back stack (at least 1)
     */
    public NavigationHistory(int maxDepth) {
        this.maxDepth = Math.max(1, maxDepth);
    }

    /**
     * Navigates to {@code target}, preserving the current page's stored scroll offset on the back stack
     * and clearing the forward stack.
     *
     * @param target destination anchor (must not be null)
     */
    public void navigate(WikiAnchor target) {
        navigate(target, current == null ? 0.0 : current.scrollOffset());
    }

    /**
     * Navigates to {@code target}, recording {@code currentScrollOffset} for the outgoing page
     * before pushing it onto the back stack.
     *
     * @param target destination anchor (must not be null)
     * @param currentScrollOffset scroll position of the page being left
     */
    public void navigate(WikiAnchor target, double currentScrollOffset) {
        Objects.requireNonNull(target, "target must not be null");
        if (current != null) {
            if (current.anchor().equals(target)) {
                current = current.withScroll(currentScrollOffset);
                return;
            }
            backStack.push(current.withScroll(currentScrollOffset));
            while (backStack.size() > maxDepth) {
                backStack.removeLast();
            }
            forwardStack.clear();
        }
        current = HistoryEntry.of(target);
    }

    /** Updates the scroll offset of the currently active history entry, if any. */
    public void updateCurrentScroll(double scrollOffset) {
        if (current != null) {
            current = current.withScroll(scrollOffset);
        }
    }

    /** Returns {@code true} if there is at least one entry in the back stack. */
    public boolean canGoBack() {
        return !backStack.isEmpty();
    }

    /** Returns {@code true} if there is at least one entry in the forward stack. */
    public boolean canGoForward() {
        return !forwardStack.isEmpty();
    }

    /**
     * Steps backward by one entry, pushing the current entry onto the forward stack.
     *
     * @return the restored previous entry, or empty if {@link #canGoBack()} is {@code false}
     */
    public Optional<HistoryEntry> goBack() {
        return goBack(current == null ? 0.0 : current.scrollOffset());
    }

    /**
     * Steps backward by one entry, saving {@code currentScrollOffset} on the forward stack first.
     *
     * @param currentScrollOffset current scroll offset to preserve for forward navigation
     * @return the restored previous entry, or empty if {@link #canGoBack()} is {@code false}
     */
    public Optional<HistoryEntry> goBack(double currentScrollOffset) {
        if (backStack.isEmpty()) {
            return Optional.empty();
        }
        if (current != null) {
            forwardStack.push(current.withScroll(currentScrollOffset));
        }
        current = backStack.pop();
        return Optional.of(current);
    }

    /**
     * Steps forward by one entry, pushing the current entry onto the back stack.
     *
     * @return the restored forward entry, or empty if {@link #canGoForward()} is {@code false}
     */
    public Optional<HistoryEntry> goForward() {
        return goForward(current == null ? 0.0 : current.scrollOffset());
    }

    /**
     * Steps forward by one entry, saving {@code currentScrollOffset} on the back stack first.
     *
     * @param currentScrollOffset current scroll offset to preserve for back navigation
     * @return the restored forward entry, or empty if {@link #canGoForward()} is {@code false}
     */
    public Optional<HistoryEntry> goForward(double currentScrollOffset) {
        if (forwardStack.isEmpty()) {
            return Optional.empty();
        }
        if (current != null) {
            backStack.push(current.withScroll(currentScrollOffset));
        }
        current = forwardStack.pop();
        return Optional.of(current);
    }

    /** Returns the currently active history entry, if any. */
    public Optional<HistoryEntry> current() {
        return Optional.ofNullable(current);
    }

    /** Number of entries currently in the back stack. */
    public int backSize() {
        return backStack.size();
    }

    /** Number of entries currently in the forward stack. */
    public int forwardSize() {
        return forwardStack.size();
    }

    /** Clears both stacks and the current entry. */
    public void clear() {
        backStack.clear();
        forwardStack.clear();
        current = null;
    }
}
