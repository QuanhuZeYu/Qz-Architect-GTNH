package club.heiqi.qz_architect.gtnh.forge.content;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagInt;
import net.minecraft.nbt.NBTTagList;
import org.junit.Test;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAutoChiselProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechInventoryLayout;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechInventoryLayout.Role;
import club.heiqi.qz_architect.gtnh.testing.ForgeTestRuntime;

public class GregTechAutoChiselCodecTest {
    @Test public void missingAndEmptyInventoryKeepEmptyTemplate() throws IOException {
        assertEmptyTemplate(new NBTTagCompound());
        assertEmptyTemplate(inventory());
    }

    @Test public void ordinarySlotsStayWithHostIncludingUnclassifiedBackingSlots() throws IOException {
        assertEmptyTemplate(inventory(slot(0), slot(1), slot(2), slot(4), slot(5), slot(6), slot(7)));
    }

    @Test public void wrongInventoryTypeIsRejected() throws IOException {
        NBTTagCompound source = new NBTTagCompound();
        source.setString("Inventory", "broken");
        assertCaptureProblem(source, "来源库存不是列表");
    }

    @Test public void nonCompoundInventoryListIsRejected() throws IOException {
        NBTTagList entries = new NBTTagList();
        entries.appendTag(new NBTTagInt(5));
        NBTTagCompound source = new NBTTagCompound();
        source.setTag("Inventory", entries);
        assertCaptureProblem(source, "来源库存项不是compound");
    }

    @Test public void missingAndNarrowSlotTypesAreRejected() throws IOException {
        assertCaptureProblem(inventory(new NBTTagCompound()), "来源库存缺少INT槽号");
        NBTTagCompound narrow = new NBTTagCompound();
        narrow.setByte("IntSlot", (byte) 5);
        assertCaptureProblem(inventory(narrow), "来源库存缺少INT槽号");
        narrow = new NBTTagCompound();
        narrow.setShort("IntSlot", (short) 5);
        assertCaptureProblem(inventory(narrow), "来源库存缺少INT槽号");
    }

    @Test public void outsideBackingSlotRangeIsRejected() throws IOException {
        assertCaptureProblem(inventory(slot(-1)), "来源库存槽号越界或重复");
        assertCaptureProblem(inventory(slot(8)), "来源库存槽号越界或重复");
    }

    @Test public void duplicateOrdinarySlotIsRejectedBeforeHostDecoding() throws IOException {
        assertCaptureProblem(inventory(slot(5), slot(5)), "来源库存槽号越界或重复");
    }

    @Test public void duplicateSpecialSlotIsDiagnosedBeforeTemplateDecoding() throws IOException {
        // 缺物品仅用于证明结构校验先行；只断言 IOException 会被物品缺失错误假绿。
        assertCaptureProblem(inventory(slot(3), slot(3)), "来源库存槽号越界或重复");
    }

    @Test public void malformedLaterSlotIsDiagnosedBeforeTemplateDecoding() throws IOException {
        assertCaptureProblem(inventory(slot(3), slot(8)), "来源库存槽号越界或重复");
    }

    @Test public void existingLayoutKeepsRoleAndCountFailureOrder() throws IOException {
        GregTechInventoryLayout layout = new GregTechInventoryLayout(true, Role.RESERVED, Role.REAL, Role.DISPLAY);
        assertLayoutProblem(inventory(slot(0), slot(0)), layout, false, "来源保留槽存在实物");
        assertLayoutProblem(inventory(slot(1), slot(1)), layout, false, "来源实物槽须为单件物品");
        assertLayoutProblem(inventory(slot(2), slot(2)), layout, false, "来源显示槽资料保留原文");
        assertLayoutProblem(inventory(slot(2), slot(2)), layout, true, "来源库存槽号越界或重复");
        NBTTagCompound single = slot(1);
        single.setByte("Count", (byte) 1);
        GregTechInventorySourceLayout.check(inventory(single, slot(2)), 3, layout, true, "原布局");
    }

    @Test public void completeTemplatePreservesTypedTagAndLegalCountBoundaries() throws Exception {
        ForgeTestRuntime.run(TemplateScenario.class, "verifyBoundaries");
    }

    @Test public void duplicateCompleteTemplatesAreRejected() throws Exception {
        ForgeTestRuntime.run(TemplateScenario.class, "verifyDuplicate");
    }

    /** 场景与 Codec 同由真实 Forge classloader 承载，不跨 loader 调外层私有 helper。 */
    public static class TemplateScenario {
        public static void verifyBoundaries() throws IOException {
            Item item = registerItem();
            for (int count : new int[] {1, 127, 128, 4096}) assertCompleteTemplate(templateEntry(item, count), count);
        }

        public static void verifyDuplicate() throws IOException {
            Item item = registerItem();
            NBTTagCompound first = templateEntry(item, 1), second = templateEntry(item, 128);
            // 两个条目分别完整合法，再证明重复槽拒绝；物品缺失不会替代结构诊断。
            assertCompleteTemplate(first, 1);
            assertCompleteTemplate(second, 128);
            NBTTagCompound source = source(first, second), before = (NBTTagCompound) source.copy();
            try {
                GregTechAutoChiselCodec.capture(source);
                fail("重复的完整 special 模板须拒绝");
            } catch (IOException expected) {
                assertEquals("AutoChisel：来源库存槽号越界或重复", expected.getMessage());
            } finally {
                assertEquals("重复模板拒绝须保持完整来源", before, source);
            }
        }

        private static Item registerItem() {
            Item item = new Item();
            Item.itemRegistry.addObject(30000, "qz_autochisel_template", item);
            assertEquals("minecraft:qz_autochisel_template", Item.itemRegistry.getNameForObject(item));
            return item;
        }

        private static NBTTagCompound templateEntry(Item item, int count) {
            NBTTagCompound nested = new NBTTagCompound();
            nested.setByte("flag", (byte) -7);
            nested.setShort("mode", (short) 300);
            nested.setByteArray("payload", new byte[] {0, -1, 127});
            NBTTagCompound data = new NBTTagCompound();
            data.setTag("nested", nested);
            data.setString("name", "模板资料");
            ItemStack stack = new ItemStack(item, count, 7);
            stack.setTagCompound(data);
            NBTTagCompound entry = stack.writeToNBT(new NBTTagCompound());
            if (count > 127) entry.setInteger("Count", count);
            entry.setInteger("IntSlot", 3);
            return entry;
        }

        private static void assertCompleteTemplate(NBTTagCompound entry, int count) throws IOException {
            NBTTagCompound source = source(entry), before = (NBTTagCompound) source.copy();
            SemanticValue expectedTag = SemanticValue.properties(
                SemanticValue.property("name", SemanticValue.text("模板资料")),
                SemanticValue.property("nested", SemanticValue.properties(
                    SemanticValue.property("flag", SemanticValue.byteValue((byte) -7)),
                    SemanticValue.property("mode", SemanticValue.shortValue((short) 300)),
                    SemanticValue.property("payload", SemanticValue.bytes(new byte[] {0, -1, 127})))));
            SemanticValue expectedTemplate = SemanticValue.properties(
                SemanticValue.property("identity", SemanticValue.text("minecraft:qz_autochisel_template")),
                SemanticValue.property("count", SemanticValue.intValue(count)),
                SemanticValue.property("damage", SemanticValue.intValue(7)),
                SemanticValue.property("has_nbt", SemanticValue.bool(true)),
                SemanticValue.property("properties", SemanticValue.properties(SemanticValue.property("tag", expectedTag))));
            try {
                assertEquals("完整模板须保持命名物品、数量与typed属性", SemanticValue.properties(
                    SemanticValue.property("template", expectedTemplate)), GregTechAutoChiselCodec.capture(source));
            } finally {
                assertEquals("完整模板捕获须保持来源", before, source);
            }
        }

        private static NBTTagCompound source(NBTTagCompound... entries) {
            NBTTagList inventory = new NBTTagList();
            for (NBTTagCompound entry : entries) inventory.appendTag(entry);
            NBTTagCompound source = new NBTTagCompound();
            source.setTag("Inventory", inventory);
            source.setLong("unrelated", 123456789L);
            return source;
        }
    }

    private static NBTTagCompound slot(int index) {
        NBTTagCompound entry = new NBTTagCompound();
        entry.setInteger("IntSlot", index);
        return entry;
    }

    private static NBTTagCompound inventory(NBTTagCompound... entries) {
        NBTTagList list = new NBTTagList();
        for (NBTTagCompound entry : entries) list.appendTag(entry);
        NBTTagCompound source = new NBTTagCompound();
        source.setTag("Inventory", list);
        return source;
    }

    private static void assertEmptyTemplate(NBTTagCompound source) throws IOException {
        NBTTagCompound before = (NBTTagCompound) source.copy();
        try {
            SemanticValue captured = GregTechAutoChiselCodec.capture(source);
            assertEquals(GregTechAutoChiselProfile.values(SemanticValue.properties()), captured);
            assertEquals(SemanticValue.properties(), SemanticFields.get(captured, "template"));
        } finally {
            assertEquals("捕获须保持完整来源", before, source);
        }
    }

    private static void assertCaptureProblem(NBTTagCompound source, String diagnostic) throws IOException {
        NBTTagCompound before = (NBTTagCompound) source.copy();
        try {
            GregTechAutoChiselCodec.capture(source);
            fail("应拒绝来源：" + diagnostic);
        } catch (IOException expected) {
            assertTrue("应报告结构错误，实际为：" + expected.getMessage(), expected.getMessage().contains(diagnostic));
        } finally {
            assertEquals("拒绝须保持完整来源", before, source);
        }
    }

    private static void assertLayoutProblem(NBTTagCompound source, GregTechInventoryLayout layout, boolean retainDisplay,
                                            String diagnostic) throws IOException {
        NBTTagCompound before = (NBTTagCompound) source.copy();
        try {
            GregTechInventorySourceLayout.check(source, 3, layout, retainDisplay, "原布局");
            fail("应拒绝来源：" + diagnostic);
        } catch (IOException expected) {
            assertTrue("应保留原首个诊断，实际为：" + expected.getMessage(), expected.getMessage().contains(diagnostic));
        } finally {
            assertEquals(before, source);
        }
    }
}
