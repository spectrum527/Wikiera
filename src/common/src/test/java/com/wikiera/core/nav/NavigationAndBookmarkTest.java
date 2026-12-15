package com.wikiera.core.nav;

import static org.junit.jupiter.api.Assertions.*;

import com.wikiera.core.loader.WikiRepository;
import com.wikiera.core.loader.WikiResource;
import com.wikiera.core.model.WikiAnchor;
import com.wikiera.core.model.WikiEntry;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NavigationAndBookmarkTest {

    @Test
    void dualStackHistoryPreservesAnchorsAndScrollPositions() {
        NavigationHistory history = new NavigationHistory();
        WikiAnchor a = WikiAnchor.of("mhera", "getting_started");
        WikiAnchor b = WikiAnchor.of("mhera", "generators", "overview");
        WikiAnchor c = WikiAnchor.of("mhera", "nuclear", "cooling");
        WikiAnchor d = WikiAnchor.of("cpera", "cluster");

        // Navigate A -> B -> C recording scroll offsets
        history.navigate(a);
        history.navigate(b, 120.5);
        history.navigate(c, 340.0);
        history.updateCurrentScroll(88.0);

        assertTrue(history.canGoBack());
        assertFalse(history.canGoForward());
        assertEquals(c, history.current().orElseThrow().anchor());

        // Back -> B (scroll 340.0), Forward stack holds C (scroll 88.0)
        HistoryEntry backToB = history.goBack().orElseThrow();
        assertEquals(b, backToB.anchor());
        assertEquals(340.0, backToB.scrollOffset());
        assertTrue(history.canGoBack());
        assertTrue(history.canGoForward());

        // Forward -> C (scroll 88.0)
        HistoryEntry forwardToC = history.goForward().orElseThrow();
        assertEquals(c, forwardToC.anchor());
        assertEquals(88.0, forwardToC.scrollOffset());
        assertFalse(history.canGoForward());

        // Back -> B, then navigate D clears forward stack
        history.goBack();
        assertTrue(history.canGoForward());
        history.navigate(d, 200.0);
        assertFalse(history.canGoForward());
        assertEquals(d, history.current().orElseThrow().anchor());
        assertEquals(2, history.backSize());
    }

    @Test
    void bookmarksSupportUnlimitedEntriesPersistenceAndZeroDriftAcrossLanguages(@TempDir Path tempDir)
            throws IOException {
        BookmarkStore store = new BookmarkStore();
        WikiAnchor targetAnchor = WikiAnchor.of("mhera", "generators", "overview");

        // Add 25 bookmarks (proving unlimited beyond legacy 14-slot cap)
        store.add(targetAnchor, "常用发电", 0x38BDF8);
        for (int i = 1; i <= 24; i++) {
            store.add(WikiAnchor.of("mhera", "entry_" + i), "书签 " + i, 0xF59E0B);
        }
        assertEquals(25, store.size());
        assertTrue(store.contains(targetAnchor));

        // Persist to disk and reload
        Path file = tempDir.resolve("wikiera_bookmarks.json");
        store.saveToFile(file);
        BookmarkStore reloaded = BookmarkStore.loadFromFile(file);

        assertEquals(25, reloaded.size());
        Bookmark loaded = reloaded.get(targetAnchor).orElseThrow();
        assertEquals("常用发电", loaded.customName());
        assertEquals(0x38BDF8, loaded.color());

        // Toggle removes then re-adds
        assertFalse(reloaded.toggle(targetAnchor, "", Bookmark.DEFAULT_COLOR));
        assertFalse(reloaded.contains(targetAnchor));
        assertTrue(reloaded.toggle(targetAnchor, "常用发电", 0x38BDF8));
        assertTrue(reloaded.contains(targetAnchor));

        // Verify zero drift across zh_cn <-> en_us language switch
        List<WikiResource> bilingual = List.of(
                new WikiResource("mhera", "book.json", """
                        { "id": "mhera", "title": { "zh_cn": "机电纪元", "en_us": "Machinera" } }
                        """),
                new WikiResource("mhera", "entries/zh_cn/generators.json", """
                        {
                          "id": "generators",
                          "title": "发电机指南",
                          "sections": [{ "id": "overview", "title": "发电概述", "blocks": [] }]
                        }
                        """),
                new WikiResource("mhera", "entries/en_us/generators.json", """
                        {
                          "id": "generators",
                          "title": "Generators Guide",
                          "sections": [{ "id": "overview", "title": "Power Overview", "blocks": [] }]
                        }
                        """));

        WikiRepository zhRepo = WikiRepository.load(bilingual, "zh_cn", mod -> true, List.of(), List.of());
        WikiRepository enRepo = WikiRepository.load(bilingual, "en_us", mod -> true, List.of(), List.of());

        WikiAnchor savedAnchor = reloaded.get(targetAnchor).orElseThrow().anchor();
        WikiEntry zhEntry = zhRepo.getEntry(savedAnchor).orElseThrow();
        WikiEntry enEntry = enRepo.getEntry(savedAnchor).orElseThrow();

        assertEquals("发电机指南", zhEntry.title());
        assertEquals("发电概述", zhEntry.findSection(savedAnchor.sectionId()).orElseThrow().title());
        assertEquals("Generators Guide", enEntry.title());
        assertEquals("Power Overview", enEntry.findSection(savedAnchor.sectionId()).orElseThrow().title());
    }

    @Test
    void malformedBookmarksAreRecoveredAndBackedUpBeforeFirstWrite(@TempDir Path root) throws IOException {
        assertEquals(0, BookmarkStore.fromJson("{").size());
        assertEquals(0, BookmarkStore.fromJson("""
                {"bookmarks":{}}
                """).size());
        String damaged = """
                {"bookmarks":[
                {"anchor":"mhera:generator","created_at":"yesterday","color":[]},
                {"anchor":null},null,
                {"anchor":"cpera:cluster","created_at":421,"name":"cluster"}
                ]}
                """;
        var file = root.resolve("saved.json");
        Files.writeString(file, damaged);
        var recovered = BookmarkStore.loadFromFile(file);
        assertEquals(2, recovered.size());
        var first = recovered.listForNamespace("mhera").get(0);
        assertEquals(0, first.createdAt());
        assertEquals(Bookmark.DEFAULT_COLOR, first.color());
        assertEquals(421, recovered.listForNamespace("cpera").get(0).createdAt());
        assertEquals(damaged, Files.readString(file));
        recovered.saveToFile(file);
        recovered.saveToFile(file);
        assertEquals(2, BookmarkStore.loadFromFile(file).size());
        try (var files = Files.list(root)) {
            var backups = files.filter(path -> path.toString().endsWith(".bak")).toList();
            assertEquals(1, backups.size());
            assertEquals(damaged, Files.readString(backups.get(0)));
        }
    }
}
