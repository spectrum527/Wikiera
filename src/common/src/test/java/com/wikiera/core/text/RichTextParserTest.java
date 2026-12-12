package com.wikiera.core.text;

import static org.junit.jupiter.api.Assertions.*;

import com.wikiera.core.model.WikiAnchor;

import org.junit.jupiter.api.Test;

import java.util.List;

class RichTextParserTest {

    @Test
    void parsesInlineDirectivesWithExtraWhitespace() {
        String raw =
                "使用 §< link ; mhera:getting_started#rubber ; 橡胶 > 制作导线，按 §< key ;"
                    + " key.wikiera.open_wiki > 查看 §< item ; mhera:wrench >。";
        List<RichTextSegment> segments = RichTextParser.parse(raw);

        assertEquals(7, segments.size());
        assertEquals(new RichTextSegment.Plain("使用 ", TextStyle.EMPTY), segments.get(0));

        RichTextSegment.Link link = assertInstanceOf(RichTextSegment.Link.class, segments.get(1));
        assertEquals("mhera:getting_started#rubber", link.target());
        assertEquals("橡胶", link.label());
        assertEquals(
                WikiAnchor.of("mhera", "getting_started", "rubber"),
                link.anchor("wikiera").orElseThrow());

        assertEquals(new RichTextSegment.Plain(" 制作导线，按 ", TextStyle.EMPTY), segments.get(2));

        RichTextSegment.Keybind key = assertInstanceOf(RichTextSegment.Keybind.class, segments.get(3));
        assertEquals("key.wikiera.open_wiki", key.keyName());

        assertEquals(new RichTextSegment.Plain(" 查看 ", TextStyle.EMPTY), segments.get(4));

        RichTextSegment.ItemRef item = assertInstanceOf(RichTextSegment.ItemRef.class, segments.get(5));
        assertEquals("mhera:wrench", item.itemId());

        assertEquals(new RichTextSegment.Plain("。", TextStyle.EMPTY), segments.get(6));
    }

    @Test
    void tableTextUsesVisibleLabelsWhileSearchRetainsIds() {
        String text = "§<item;mhera:tank> / §<key;key.wikiera.open_wiki> / §<link;mhera:pump;泵>";
        assertEquals("流体储存器 / H / 泵", RichTextParser.toPlainText(text, id -> "流体储存器", key -> "H"));
        assertEquals("mhera:tank / key.wikiera.open_wiki / 泵", RichTextParser.toPlainText(text));
    }

    @Test
    void tracksVanillaFormattingCodesAndResets() {
        String raw = "普通§c§l危险警告§r恢复§9蓝色§o斜体§6换色清斜体";
        List<RichTextSegment> segments = RichTextParser.parse(raw);

        assertEquals(6, segments.size());

        RichTextSegment.Plain s0 = assertInstanceOf(RichTextSegment.Plain.class, segments.get(0));
        assertEquals("普通", s0.text());
        assertTrue(s0.style().isEmpty());

        RichTextSegment.Plain s1 = assertInstanceOf(RichTextSegment.Plain.class, segments.get(1));
        assertEquals("危险警告", s1.text());
        assertEquals('c', s1.style().colorCode());
        assertTrue(s1.style().bold());

        RichTextSegment.Plain s2 = assertInstanceOf(RichTextSegment.Plain.class, segments.get(2));
        assertEquals("恢复", s2.text());
        assertTrue(s2.style().isEmpty());

        RichTextSegment.Plain s3 = assertInstanceOf(RichTextSegment.Plain.class, segments.get(3));
        assertEquals("蓝色", s3.text());
        assertEquals('9', s3.style().colorCode());
        assertFalse(s3.style().italic());

        RichTextSegment.Plain s4 = assertInstanceOf(RichTextSegment.Plain.class, segments.get(4));
        assertEquals("斜体", s4.text());
        assertEquals('9', s4.style().colorCode());
        assertTrue(s4.style().italic());

        // Color code '6' must reset italic per Minecraft rules
        RichTextSegment.Plain s5 = assertInstanceOf(RichTextSegment.Plain.class, segments.get(5));
        assertEquals("换色清斜体", s5.text());
        assertEquals('6', s5.style().colorCode());
        assertFalse(s5.style().italic());
    }

    @Test
    void handlesMalformedAndUnclosedDirectivesWithoutCorruptingContext() {
        String raw = "前缀 §<link;broken 无闭合 §<unknown;foo> 后面还有 §<key;key.jump> 正常文本";
        List<RichTextSegment> segments = RichTextParser.parse(raw);

        // Must not throw and must still parse the valid §<key;key.jump> directive
        boolean foundKey =
                segments.stream()
                        .anyMatch(
                                s ->
                                        s instanceof RichTextSegment.Keybind k
                                                && k.keyName().equals("key.jump"));
        assertTrue(foundKey);

        String plain = RichTextParser.toPlainText(raw);
        assertTrue(plain.contains("前缀"));
        assertTrue(plain.contains("正常文本"));
        assertTrue(plain.contains("key.jump"));
    }

    @Test
    void toPlainTextStripsFormattingAndExpandsLinks() {
        String raw = "§b点击 §<link;mhera:generators;发电机指南>§r 了解详情";
        assertEquals("点击 发电机指南 了解详情", RichTextParser.toPlainText(raw));
    }
}
