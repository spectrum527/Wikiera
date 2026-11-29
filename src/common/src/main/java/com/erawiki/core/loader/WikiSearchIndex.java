package com.erawiki.core.loader;

import com.erawiki.core.model.WikiAnchor;
import com.erawiki.core.model.WikiBlock;
import com.erawiki.core.model.WikiEntry;
import com.erawiki.core.model.WikiItemStack;
import com.erawiki.core.model.WikiSection;
import com.erawiki.core.text.RichTextParser;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Full-text search index over all loaded {@link WikiEntry} instances in a {@link WikiRepository}.
 *
 * <p>Searches titles, tags, {@code item_bindings}, entry IDs, summaries, section titles, and
 * block body content (paragraphs, headings, bullets, callouts, tables, code, showcases, and
 * machine recipes), ranking hits by match specificity and field weight.
 */
public final class WikiSearchIndex {

    private static final int DEFAULT_LIMIT = 50;

    private final List<IndexedEntry> indexedEntries;

    WikiSearchIndex(List<WikiEntry> entries, Map<String, Integer> bookOrderMap) {
        List<IndexedEntry> list = new ArrayList<>(entries.size());
        for (WikiEntry entry : entries) {
            int bookOrder = bookOrderMap.getOrDefault(entry.namespace(), 100);
            list.add(buildIndex(entry, bookOrder));
        }
        this.indexedEntries = List.copyOf(list);
    }

    /** Searches the index with a default limit of 50 results. */
    public List<SearchResult> search(String query) {
        return search(query, DEFAULT_LIMIT);
    }

    /**
     * Searches the index and returns results sorted by descending relevance score.
     *
     * @param query user search string (may contain multiple space-separated tokens)
     * @param limit maximum number of results to return
     * @return immutable ranked list of {@link SearchResult}
     */
    public List<SearchResult> search(String query, int limit) {
        if (query == null || query.isBlank() || limit <= 0) {
            return List.of();
        }
        String normalizedQuery = query.trim().toLowerCase(Locale.ROOT);
        String[] rawTokens = normalizedQuery.split("\\s+");
        List<String> tokens = new ArrayList<>(rawTokens.length);
        for (String tok : rawTokens) {
            if (!tok.isEmpty()) {
                tokens.add(tok);
            }
        }
        if (tokens.isEmpty()) {
            return List.of();
        }

        List<ScoredCandidate> matches = new ArrayList<>();
        for (IndexedEntry idx : indexedEntries) {
            ScoredCandidate candidate = scoreEntry(idx, normalizedQuery, tokens);
            if (candidate != null) {
                matches.add(candidate);
            }
        }
        matches.sort(Comparator.comparingInt((ScoredCandidate c) -> c.result.score())
                .reversed()
                .thenComparingInt(c -> c.bookOrder)
                .thenComparingInt(c -> c.result.entry().order())
                .thenComparing(c -> c.result.entry().title()));

        int count = Math.min(limit, matches.size());
        List<SearchResult> results = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            results.add(matches.get(i).result);
        }
        return List.copyOf(results);
    }

    private static ScoredCandidate scoreEntry(IndexedEntry idx, String fullQuery, List<String> tokens) {
        // Every token must appear somewhere in the entry's combined searchable text
        for (String token : tokens) {
            if (!idx.allTextLower.contains(token)) {
                return null;
            }
        }

        int score = 0;
        String snippet = idx.entry.summary();
        WikiAnchor bestAnchor = idx.entry.anchor();
        String bestSectionTitle = "";

        // 1. Entry title (highest priority)
        if (idx.titleLower.equals(fullQuery)) {
            score += 1000;
        } else if (idx.titleLower.startsWith(fullQuery)) {
            score += 750;
        } else if (idx.titleLower.contains(fullQuery)) {
            score += 550;
        }
        for (String token : tokens) {
            if (idx.titleLower.contains(token)) {
                score += 180;
            }
        }

        // 2. Item bindings & tags
        for (String binding : idx.bindingsLower) {
            if (binding.equals(fullQuery)) {
                score += 900;
            } else if (binding.contains(fullQuery)) {
                score += 450;
            } else {
                for (String token : tokens) {
                    if (binding.contains(token)) {
                        score += 140;
                    }
                }
            }
        }
        for (String tag : idx.tagsLower) {
            if (tag.equals(fullQuery)) {
                score += 600;
            } else if (tag.contains(fullQuery)) {
                score += 320;
            } else {
                for (String token : tokens) {
                    if (tag.contains(token)) {
                        score += 110;
                    }
                }
            }
        }

        // 3. Entry ID & summary
        if (idx.idLower.equals(fullQuery)) {
            score += 500;
        } else if (idx.idLower.contains(fullQuery)) {
            score += 220;
        }
        if (idx.summaryLower.contains(fullQuery)) {
            score += 200;
        } else {
            for (String token : tokens) {
                if (idx.summaryLower.contains(token)) {
                    score += 65;
                }
            }
        }

        // 4. Sections (titles + body)
        int bestSectionScore = 0;
        IndexedSection winningSection = null;
        for (IndexedSection sec : idx.sections) {
            int secScore = 0;
            if (sec.titleLower.equals(fullQuery)) {
                secScore += 420;
            } else if (sec.titleLower.contains(fullQuery)) {
                secScore += 260;
            }
            for (String token : tokens) {
                if (sec.titleLower.contains(token)) {
                    secScore += 90;
                }
                if (sec.bodyLower.contains(token)) {
                    secScore += 45;
                }
            }
            if (sec.bodyLower.contains(fullQuery)) {
                secScore += 120;
            }
            if (secScore > bestSectionScore) {
                bestSectionScore = secScore;
                winningSection = sec;
            }
        }
        score += bestSectionScore;

        if (winningSection != null && !winningSection.sectionId.isEmpty()) {
            // Point directly to the matched section if title didn't already exact-match
            if (!idx.titleLower.equals(fullQuery)) {
                bestAnchor = idx.entry.sectionAnchor(winningSection.sectionId);
                bestSectionTitle = winningSection.sectionTitle;
            }
            String extracted = extractSnippet(winningSection.bodyOriginal, tokens.get(0));
            if (!extracted.isEmpty()) {
                snippet = extracted;
            }
        }

        if (score <= 0) {
            score = 10;
        }
        SearchResult result = new SearchResult(bestAnchor, idx.entry, bestSectionTitle, snippet, score);
        return new ScoredCandidate(result, idx.bookOrder);
    }

    private static String extractSnippet(String body, String token) {
        if (body == null || body.isEmpty()) {
            return "";
        }
        String lower = body.toLowerCase(Locale.ROOT);
        int pos = lower.indexOf(token);
        if (pos < 0) {
            return body.length() <= 80 ? body : body.substring(0, 80) + "...";
        }
        int start = Math.max(0, pos - 24);
        int end = Math.min(body.length(), pos + token.length() + 56);
        String slice = body.substring(start, end).trim().replaceAll("\\s+", " ");
        if (start > 0) {
            slice = "..." + slice;
        }
        if (end < body.length()) {
            slice = slice + "...";
        }
        return slice;
    }

    private static IndexedEntry buildIndex(WikiEntry entry, int bookOrder) {
        StringBuilder all = new StringBuilder();
        String titleLower = entry.title().toLowerCase(Locale.ROOT);
        String idLower = (entry.namespace() + ":" + entry.id()).toLowerCase(Locale.ROOT);
        String summaryLower = entry.summary().toLowerCase(Locale.ROOT);

        all.append(titleLower).append(' ').append(idLower).append(' ').append(summaryLower).append(' ');

        List<String> tagsLower = new ArrayList<>(entry.tags().size());
        for (String tag : entry.tags()) {
            String lower = tag.toLowerCase(Locale.ROOT);
            tagsLower.add(lower);
            all.append(lower).append(' ');
        }

        List<String> bindingsLower = new ArrayList<>(entry.itemBindings().size());
        for (String binding : entry.itemBindings()) {
            String lower = binding.toLowerCase(Locale.ROOT);
            bindingsLower.add(lower);
            all.append(lower).append(' ');
        }

        List<IndexedSection> sections = new ArrayList<>(entry.sections().size());
        for (WikiSection section : entry.sections()) {
            StringBuilder body = new StringBuilder();
            for (WikiBlock block : section.blocks()) {
                appendBlockText(body, block);
            }
            String bodyOriginal = body.toString().trim();
            String secTitleLower = section.title().toLowerCase(Locale.ROOT);
            String secBodyLower = bodyOriginal.toLowerCase(Locale.ROOT);
            all.append(secTitleLower).append(' ').append(secBodyLower).append(' ');
            sections.add(new IndexedSection(section.id(), section.title(), secTitleLower, bodyOriginal, secBodyLower));
        }

        return new IndexedEntry(
                entry, bookOrder, titleLower, idLower, summaryLower, tagsLower, bindingsLower, sections, all.toString());
    }

    private static void appendBlockText(StringBuilder sb, WikiBlock block) {
        if (block instanceof WikiBlock.Heading h) {
            sb.append(RichTextParser.toPlainText(h.text())).append(' ');
        } else if (block instanceof WikiBlock.Paragraph p) {
            sb.append(RichTextParser.toPlainText(p.text())).append(' ');
        } else if (block instanceof WikiBlock.Bullets b) {
            for (String item : b.items()) {
                sb.append(RichTextParser.toPlainText(item)).append(' ');
            }
        } else if (block instanceof WikiBlock.Callout c) {
            sb.append(c.title()).append(' ').append(RichTextParser.toPlainText(c.text())).append(' ');
        } else if (block instanceof WikiBlock.Table t) {
            for (String h : t.headers()) {
                sb.append(h).append(' ');
            }
            for (List<String> row : t.rows()) {
                for (String cell : row) {
                    sb.append(RichTextParser.toPlainText(cell)).append(' ');
                }
            }
        } else if (block instanceof WikiBlock.ItemShowcase s) {
            sb.append(s.title()).append(' ');
            for (WikiBlock.ShowcaseItem item : s.items()) {
                sb.append(item.item()).append(' ').append(item.label()).append(' ');
            }
        } else if (block instanceof WikiBlock.Recipe r) {
            sb.append(r.title()).append(' ').append(r.item()).append(' ');
        } else if (block instanceof WikiBlock.MachineRecipe m) {
            sb.append(m.machine()).append(' ').append(m.machineName()).append(' ');
            for (WikiItemStack stack : m.inputs()) {
                sb.append(stack.item()).append(' ').append(stack.label()).append(' ');
            }
            for (WikiItemStack stack : m.outputs()) {
                sb.append(stack.item()).append(' ').append(stack.label()).append(' ');
            }
            if (!m.fluidInput().isEmpty()) {
                sb.append(m.fluidInput()).append(' ');
            }
            if (!m.fluidOutput().isEmpty()) {
                sb.append(m.fluidOutput()).append(' ');
            }
        } else if (block instanceof WikiBlock.Code c) {
            sb.append(c.title()).append(' ').append(c.language()).append(' ');
            for (String line : c.lines()) {
                sb.append(line).append(' ');
            }
        } else if (block instanceof WikiBlock.Image img) {
            sb.append(img.caption()).append(' ');
        }
    }

    private record IndexedSection(
            String sectionId,
            String sectionTitle,
            String titleLower,
            String bodyOriginal,
            String bodyLower) {}

    private record IndexedEntry(
            WikiEntry entry,
            int bookOrder,
            String titleLower,
            String idLower,
            String summaryLower,
            List<String> tagsLower,
            List<String> bindingsLower,
            List<IndexedSection> sections,
            String allTextLower) {}

    private record ScoredCandidate(SearchResult result, int bookOrder) {}
}
