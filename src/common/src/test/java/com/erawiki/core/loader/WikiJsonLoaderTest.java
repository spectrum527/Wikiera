package com.erawiki.core.loader;

import static org.junit.jupiter.api.Assertions.*;

import com.erawiki.core.model.WikiAnchor;
import com.erawiki.core.model.WikiBlock;
import com.erawiki.core.model.WikiBook;
import com.erawiki.core.model.WikiEntry;
import java.util.List;
import org.junit.jupiter.api.Test;

class WikiJsonLoaderTest {

    @Test
    void parsesAllElevenContractBlockTypes() {
        String entryJson = """
                {
                  "id": "generators",
                  "category": "power",
                  "order": 10,
                  "title": "发电机与起步供电",
                  "summary": "从火力发电机到地热与太阳能的基础发电指南。",
                  "icon": "mhera:generator",
                  "tags": ["eu", "generator"],
                  "item_bindings": ["mhera:generator", "mhera:solar_panel"],
                  "sections": [
                    {
                      "id": "all_blocks",
                      "title": "全组件验证",
                      "blocks": [
                        { "type": "heading", "level": 2, "text": "二级标题" },
                        { "type": "paragraph", "text": "使用 §<link;mhera:getting_started#rubber;橡胶>。" },
                        { "type": "bullets", "items": ["条目一", "条目二"] },
                        { "type": "callout", "style": "warning", "title": "电压警告", "text": "防过压爆炸" },
                        {
                          "type": "table",
                          "headers": ["发电机", "输出"],
                          "rows": [["火力", "10 EU/t"], ["地热", "20 EU/t"]]
                        },
                        {
                          "type": "item_showcase",
                          "title": "核心设备",
                          "items": [
                            { "item": "mhera:generator", "label": "火力发电机", "target": "mhera:generators#thermal" }
                          ]
                        },
                        { "type": "recipe", "item": "mhera:generator", "title": "火力发电机合成" },
                        {
                          "type": "machine_recipe",
                          "machine": "mhera:macerator",
                          "machine_name": "打粉机",
                          "inputs": [{ "item": "minecraft:raw_iron", "count": 1 }],
                          "outputs": [{ "item": "mhera:crushed_iron_ore", "count": 2 }],
                          "energy_per_tick": 2,
                          "duration_ticks": 300,
                          "fluid_input": "1000 mB 水",
                          "fluid_output": "",
                          "progress_style": "macerate"
                        },
                        {
                          "type": "code",
                          "language": "python",
                          "title": "示例脚本",
                          "lines": ["for i in range(5):", "    log(i)"]
                        },
                        {
                          "type": "image",
                          "texture": "wikiera:textures/gui/illustrations/eu_network_diagram.png",
                          "width": 220,
                          "height": 90,
                          "caption": "接线示意"
                        },
                        { "type": "divider" }
                      ]
                    }
                  ]
                }
                """;

        WikiEntry entry = WikiJsonLoader.parseEntry("mhera", "zh_cn", "fallback", entryJson);
        assertEquals("mhera", entry.namespace());
        assertEquals("generators", entry.id());
        assertEquals("zh_cn", entry.language());
        assertEquals(1, entry.sections().size());

        List<WikiBlock> blocks = entry.sections().get(0).blocks();
        assertEquals(11, blocks.size());

        WikiBlock.Heading b0 = assertInstanceOf(WikiBlock.Heading.class, blocks.get(0));
        assertEquals(2, b0.level());
        assertEquals("二级标题", b0.text());

        WikiBlock.Paragraph b1 = assertInstanceOf(WikiBlock.Paragraph.class, blocks.get(1));
        assertTrue(b1.text().contains("mhera:getting_started#rubber"));

        WikiBlock.Bullets b2 = assertInstanceOf(WikiBlock.Bullets.class, blocks.get(2));
        assertEquals(List.of("条目一", "条目二"), b2.items());

        WikiBlock.Callout b3 = assertInstanceOf(WikiBlock.Callout.class, blocks.get(3));
        assertEquals(WikiBlock.CalloutStyle.WARNING, b3.style());
        assertEquals("电压警告", b3.title());

        WikiBlock.Table b4 = assertInstanceOf(WikiBlock.Table.class, blocks.get(4));
        assertEquals(List.of("发电机", "输出"), b4.headers());
        assertEquals(2, b4.rows().size());

        WikiBlock.ItemShowcase b5 = assertInstanceOf(WikiBlock.ItemShowcase.class, blocks.get(5));
        assertEquals(1, b5.items().size());
        assertEquals(
                WikiAnchor.of("mhera", "generators", "thermal"),
                b5.items().get(0).targetAnchor("mhera").orElseThrow());

        WikiBlock.Recipe b6 = assertInstanceOf(WikiBlock.Recipe.class, blocks.get(6));
        assertEquals("mhera:generator", b6.item());

        WikiBlock.MachineRecipe b7 = assertInstanceOf(WikiBlock.MachineRecipe.class, blocks.get(7));
        assertEquals("mhera:macerator", b7.machine());
        assertEquals(2, b7.energyPerTick());
        assertEquals(300, b7.durationTicks());
        assertEquals("1000 mB 水", b7.fluidInput());
        assertEquals(WikiBlock.ProgressStyle.MACERATE, b7.progressStyle());
        assertEquals(2, b7.outputs().get(0).count());

        WikiBlock.Code b8 = assertInstanceOf(WikiBlock.Code.class, blocks.get(8));
        assertEquals("python", b8.language());
        assertEquals(2, b8.lines().size());

        WikiBlock.Image b9 = assertInstanceOf(WikiBlock.Image.class, blocks.get(9));
        assertEquals(220, b9.width());
        assertEquals(90, b9.height());
        assertEquals("接线示意", b9.caption());

        assertInstanceOf(WikiBlock.Divider.class, blocks.get(10));
    }

    @Test
    void parsesBookMetadataAndAccentColor() {
        String bookJson = """
                {
                  "id": "mhera",
                  "required_mod": "mhera",
                  "order": 10,
                  "icon": "mhera:wrench",
                  "accent_color": "#38BDF8",
                  "title": { "zh_cn": "机电纪元", "en_us": "Machinera" },
                  "subtitle": { "zh_cn": "EU 电网指南", "en_us": "EU Power Guide" },
                  "landing_entry": "mhera:getting_started"
                }
                """;

        WikiBook book = WikiJsonLoader.parseBook("mhera", bookJson);
        assertEquals("mhera", book.id());
        assertEquals("mhera", book.requiredMod());
        assertEquals(10, book.order());
        assertEquals(0x38BDF8, book.accentRgb());
        assertEquals("机电纪元", book.resolveTitle("zh_cn"));
        assertEquals("Machinera", book.resolveTitle("en_us"));
        assertEquals("Machinera", book.resolveTitle("fr_fr"));
        assertEquals(WikiAnchor.of("mhera", "getting_started"), book.landingEntry());
    }
}
