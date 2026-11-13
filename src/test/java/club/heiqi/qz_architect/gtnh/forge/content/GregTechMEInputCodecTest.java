package club.heiqi.qz_architect.gtnh.forge.content;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagInt;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import org.junit.Test;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMEInputProfile;
import club.heiqi.qz_architect.gtnh.testing.ForgeTestRuntime;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

public class GregTechMEInputCodecTest {
    @Test public void registeredTemplatesPreserveTypedTagsAndNormalizeOnlyQuantity() throws Exception {
        ForgeTestRuntime.run(Scenario.class, "registeredTemplates");
    }

    @Test public void automaticModeSkipsEverySlotsShape() throws Exception {
        ForgeTestRuntime.run(Scenario.class, "automaticSlots");
    }

    @Test public void manualSlotsReserveEmptyIndexesAndSortCompleteTemplates() throws Exception {
        ForgeTestRuntime.run(Scenario.class, "manualSlots");
    }

    @Test public void malformedManualInputKeepsFirstDiagnostic() throws Exception {
        ForgeTestRuntime.run(Scenario.class, "manualProblems");
    }

    @Test public void fluidInputKeepsRootAndTagFailureOrder() throws Exception {
        ForgeTestRuntime.run(Scenario.class, "fluidProblems");
    }

    @Test public void useCodecKeepsRegistrationFactsAcrossLateRegistration() throws Exception {
        ForgeTestRuntime.run(Scenario.class, "lateRegistration");
    }

    /** 场景与生产 Codec 共同由真实 Forge classloader 承载，注册表由原生 Bootstrap 建立。 */
    public static class Scenario {
        public static void registeredTemplates() throws IOException {
            Item item = registerItem(30000, "qz_me_template");
            Fluid fluid = registerFluid("qz_me_template_fluid");
            GregTechMEInputCodec codec = codec();
            for (boolean isItem : new boolean[] {true, false}) {
                NBTTagCompound raw = isItem ? itemRaw(item) : fluidRaw(fluid);
                NBTTagCompound before = (NBTTagCompound) raw.copy();
                SemanticValue template = isItem ? codec.item(raw) : codec.fluid(raw);
                if (isItem) {
                    assertEquals("minecraft:qz_me_template", SemanticFields.text(template, "identity"));
                    assertEquals(7, SemanticFields.integer(template, "damage", -1));
                    assertEquals(1, SemanticFields.integer(template, "count", -1));
                    assertEquals(typedValue(), SemanticFields.get(SemanticFields.get(template, "properties"), "tag"));
                } else {
                    assertEquals("qz_me_template_fluid", SemanticFields.text(template, "fluid"));
                    assertEquals(1, SemanticFields.integer(template, "amount", -1));
                    assertEquals(typedValue(), SemanticFields.get(template, "tag"));
                }
                NBTTagCompound normalized = (NBTTagCompound) raw.copy();
                if (isItem) normalized.setByte("Count", (byte) 1); else normalized.setInteger("Amount", 1);
                assertEquals(normalized, nativeRaw(isItem, codec.template(isItem, template)));
                assertRoundTrip(codec, isItem, raw, template);
                assertEquals(before, raw);
                assertNull(codec.template(isItem, null));

                // 原数量是镜像；缺席、错型与负值都在模板入口归一为单件。
                for (int variant = 0; variant < 3; variant++) {
                    NBTTagCompound quantity = (NBTTagCompound) raw.copy();
                    String key = isItem ? "Count" : "Amount";
                    if (variant == 0) quantity.removeTag(key);
                    else if (variant == 1) quantity.setString(key, "镜像");
                    else quantity.setInteger(key, -7);
                    assertEquals(template, isItem ? codec.item(quantity) : codec.fluid(quantity));
                }
            }
            NBTTagCompound absent = fluidRaw(fluid); absent.removeTag("Tag");
            NBTTagCompound empty = (NBTTagCompound) absent.copy(); empty.setTag("Tag", new NBTTagCompound());
            SemanticValue noTag = codec.fluid(absent), emptyTag = codec.fluid(empty);
            assertNull(SemanticFields.get(noTag, "tag"));
            assertEquals(SemanticValue.properties(), SemanticFields.get(emptyTag, "tag"));
            assertNull(((FluidStack) codec.template(false, noTag)).tag);
            assertEquals(new NBTTagCompound(), ((FluidStack) codec.template(false, emptyTag)).tag);
            NBTTagCompound extra = itemRaw(item); extra.setString("unowned", "原生不能保留");
            gap("ME物品模板含原生ItemStack不能保留的资料", () -> codec.item(extra));
        }

        public static void automaticSlots() throws IOException {
            GregTechMEInputCodec codec = codec();
            for (boolean item : new boolean[] {true, false}) {
                for (int shape = 0; shape < 4; shape++) {
                    NBTTagCompound source = source(item);
                    source.setBoolean(GregTechMEInputCodec.automaticKey(item), true);
                    if (shape == 0) source.removeTag("slots");
                    else if (shape == 1) source.setString("slots", "坏列表");
                    else {
                        NBTTagList slots = new NBTTagList();
                        for (int at = 0; at < (shape == 2 ? 1 : 17); at++) slots.appendTag(new NBTTagInt(at));
                        source.setTag("slots", slots);
                    }
                    NBTTagCompound before = (NBTTagCompound) source.copy();
                    SemanticValue value = codec.read(profile(item), item, source);
                    assertEquals(GregTechMEInputProfile.value(item ? "item" : "fluid", true, 3, 5, true,
                        Collections.<SemanticValue>emptyList()), value);
                    NBTTagCompound written = new NBTTagCompound(); codec.write(item, value, written);
                    assertEquals(0, written.getTagList("slots", 10).tagCount());
                    assertEquals(value, codec.read(profile(item), item, written));
                    assertEquals(before, source);
                }
            }
        }

        public static void manualSlots() throws IOException {
            Item item = registerItem(30000, "qz_me_manual"); Fluid fluid = registerFluid("qz_me_manual_fluid");
            GregTechMEInputCodec codec = codec();
            for (boolean isItem : new boolean[] {true, false}) {
                NBTTagCompound first = isItem ? itemRaw(item) : fluidRaw(fluid);
                NBTTagCompound second = (NBTTagCompound) first.copy();
                second.getCompoundTag(isItem ? "tag" : "Tag").setInteger("choice", 2);
                SemanticValue a = isItem ? codec.item(first) : codec.fluid(first);
                SemanticValue b = isItem ? codec.item(second) : codec.fluid(second);
                NBTTagCompound source = source(isItem, entry(7, first), entry(3, null), entry(2, second), entry(5, new NBTTagCompound()));
                NBTTagCompound before = (NBTTagCompound) source.copy();
                SemanticValue expected = GregTechMEInputProfile.value(isItem ? "item" : "fluid", false, 3, 5, true,
                    Arrays.asList(GregTechMEInputProfile.entry(2, b), GregTechMEInputProfile.entry(7, a)));
                assertEquals(expected, codec.read(profile(isItem), isItem, source));
                SemanticValue[] templates = GregTechMEInputCodec.templates(expected);
                assertEquals(16, templates.length); assertNull(templates[3]); assertNull(templates[5]);
                assertEquals(b, templates[2]); assertEquals(a, templates[7]);
                NBTTagCompound written = new NBTTagCompound(); codec.write(isItem, expected, written);
                NBTTagList slots = written.getTagList("slots", 10);
                assertEquals(2, slots.tagCount()); assertEquals(2, slots.getCompoundTagAt(0).getInteger("index"));
                assertEquals(7, slots.getCompoundTagAt(1).getInteger("index"));
                assertEquals(expected, codec.read(profile(isItem), isItem, written));
                assertEquals(before, source);
                readGap(codec, isItem, source(isItem, entry(3, null), entry(3, first)), "ME手动模板index缺失/重复/越界");
                readGap(codec, isItem, source(isItem, entry(5, new NBTTagCompound()), entry(5, first)), "ME手动模板index缺失/重复/越界");
            }
        }

        public static void manualProblems() throws IOException {
            GregTechMEInputCodec codec = codec();
            NBTTagCompound missing = source(true); missing.removeTag("slots");
            readGap(codec, true, missing, "ME手动模板来源缺slots列表");
            NBTTagCompound wrong = source(true); wrong.setString("slots", "坏列表");
            readGap(codec, true, wrong, "ME手动模板来源缺slots列表");
            NBTTagList numbers = new NBTTagList(); numbers.appendTag(new NBTTagInt(0));
            NBTTagCompound nonCompound = source(true); nonCompound.setTag("slots", numbers);
            readGap(codec, true, nonCompound, "ME手动slots不是compound列表");
            NBTTagCompound[] tooMany = new NBTTagCompound[17]; Arrays.fill(tooMany, new NBTTagCompound());
            readGap(codec, true, source(true, tooMany), "ME手动模板超出原生布局");
            for (NBTTagCompound index : new NBTTagCompound[] {new NBTTagCompound(), entry(-1, null), entry(16, null)})
                readGap(codec, true, source(true, index), "ME手动模板index缺失/重复/越界");
            for (boolean narrow : new boolean[] {true, false}) {
                NBTTagCompound index = entry(1, null);
                if (narrow) index.setByte("index", (byte) 1); else index.setShort("index", (short) 1);
                readGap(codec, true, source(true, index), "ME手动模板index缺失/重复/越界");
            }
            NBTTagCompound config = entry(1, null); config.setString("config", "坏模板");
            readGap(codec, true, source(true, config, entry(1, null)), "ME手动模板config不是compound");
            config.setByte("index", (byte) 1);
            readGap(codec, true, source(true, config), "ME手动模板index缺失/重复/越界");
            NBTTagCompound broken = new NBTTagCompound(); broken.setString("invalid", "非空坏模板");
            readGap(codec, true, source(true, entry(1, broken), entry(1, null)), "ME物品模板缺完整命名键");
            readGap(codec, false, source(false, entry(1, broken), entry(1, null)), "ME流体模板缺FluidName");
        }

        public static void fluidProblems() throws IOException {
            Fluid fluid = registerFluid("qz_me_diagnostic_fluid");
            GregTechMEInputCodec codec = codec();
            NBTTagCompound missing = new NBTTagCompound(); missing.setInteger("Tag", 3);
            gap("ME流体模板缺FluidName", () -> codec.fluid(missing));
            NBTTagCompound unknownRoot = fluidRaw(fluid); unknownRoot.setInteger("Tag", 3); unknownRoot.setInteger("unknown", 1);
            gap("ME流体模板含原生不能保留的字段：unknown", () -> codec.fluid(unknownRoot));
            NBTTagCompound unknownFluid = fluidRaw(fluid); unknownFluid.setString("FluidName", "qz_me_absent"); unknownFluid.setInteger("Tag", 3);
            gap("固定流体事实没有命名流体：qz_me_absent", () -> codec.fluid(unknownFluid));
            NBTTagCompound badTag = fluidRaw(fluid); badTag.setInteger("Tag", 3);
            gap("ME流体模板Tag不是compound", () -> codec.fluid(badTag));
        }

        public static void lateRegistration() throws IOException {
            Item existing = registerItem(30000, "qz_me_existing"); Fluid existingFluid = registerFluid("qz_me_existing_fluid");
            GregTechItemNames oldItems = GregTechItemNames.capture(); GregTechFluidFacts oldFluids = GregTechFluidFacts.capture();
            GregTechMEInputCodec oldCodec = new GregTechMEInputCodec(oldItems, oldFluids);
            SemanticValue existingItem = oldCodec.item(itemRaw(existing)), existingLiquid = oldCodec.fluid(fluidRaw(existingFluid));
            Item late = registerItem(30001, "qz_me_late_item"); Fluid lateFluid = registerFluid("qz_me_late_fluid");
            String itemProblem = "GT物品不在本次固定命名发布内：minecraft:qz_me_late_item";
            String fluidProblem = "固定流体事实没有命名流体：qz_me_late_fluid";
            gap(itemProblem, () -> oldItems.requireReference("minecraft:qz_me_late_item"));
            gap(fluidProblem, () -> oldFluids.fluid("qz_me_late_fluid"));
            gap(itemProblem, () -> oldCodec.item(itemRaw(late)));
            gap(fluidProblem, () -> oldCodec.fluid(fluidRaw(lateFluid)));
            gap(fluidProblem, () -> GregTechMEInputCodec.fluid(fluidRaw(lateFluid), oldFluids));
            GregTechMEInputCodec codec = codec();
            SemanticValue item = codec.item(itemRaw(late)), fluid = codec.fluid(fluidRaw(lateFluid));
            assertEquals("minecraft:qz_me_late_item", SemanticFields.text(item, "identity"));
            assertEquals("qz_me_late_fluid", SemanticFields.text(fluid, "fluid"));
            assertSame(late, ((ItemStack) codec.template(true, item)).getItem());
            assertSame(lateFluid, ((FluidStack) codec.template(false, fluid)).getFluid());
            gap(itemProblem, () -> oldCodec.template(true, item));
            gap(fluidProblem, () -> oldCodec.template(false, fluid));
            readGap(oldCodec, true, source(true, entry(4, itemRaw(late))), itemProblem);
            readGap(oldCodec, false, source(false, entry(4, fluidRaw(lateFluid))), fluidProblem);
            SemanticValue itemConfig = GregTechMEInputProfile.value("item", false, 3, 5, true,
                Collections.singletonList(GregTechMEInputProfile.entry(4, item)));
            SemanticValue fluidConfig = GregTechMEInputProfile.value("fluid", false, 3, 5, true,
                Collections.singletonList(GregTechMEInputProfile.entry(4, fluid)));
            gap(itemProblem, () -> oldCodec.write(true, itemConfig, new NBTTagCompound()));
            gap(fluidProblem, () -> oldCodec.write(false, fluidConfig, new NBTTagCompound()));
            assertRoundTrip(codec, true, itemRaw(late), item); assertRoundTrip(codec, false, fluidRaw(lateFluid), fluid);
            // 新注册只进入新用途；旧用途仍完整往返原有带typed标签的模板。
            assertRoundTrip(oldCodec, true, itemRaw(existing), existingItem);
            assertRoundTrip(oldCodec, false, fluidRaw(existingFluid), existingLiquid);
            assertSame(existing, oldItems.requireReference("minecraft:qz_me_existing"));
            assertSame(existingFluid, oldFluids.fluid("qz_me_existing_fluid"));
        }

        private static void assertRoundTrip(GregTechMEInputCodec codec, boolean item, NBTTagCompound raw, SemanticValue template) throws IOException {
            SemanticValue expected = GregTechMEInputProfile.value(item ? "item" : "fluid", false, 3, 5, true,
                Collections.singletonList(GregTechMEInputProfile.entry(4, template)));
            NBTTagCompound source = source(item, entry(4, raw)), before = (NBTTagCompound) source.copy();
            assertEquals(expected, codec.read(profile(item), item, source));
            NBTTagCompound written = new NBTTagCompound(); codec.write(item, expected, written);
            assertTrue(written.hasKey("version", 3)); assertEquals(1, written.getInteger("version"));
            assertEquals(expected, codec.read(profile(item), item, written));
            assertEquals(before, source);
        }

        private static GregTechMEInputCodec codec() throws IOException {
            return new GregTechMEInputCodec(GregTechItemNames.capture(), GregTechFluidFacts.capture());
        }
        private static Item registerItem(int id, String name) {
            Item item = new Item(); Item.itemRegistry.addObject(id, name, item);
            assertEquals("minecraft:" + name, Item.itemRegistry.getNameForObject(item)); return item;
        }
        private static Fluid registerFluid(String name) {
            Fluid fluid = new Fluid(name); assertTrue(FluidRegistry.registerFluid(fluid)); return fluid;
        }
        private static NBTTagCompound itemRaw(Item item) {
            ItemStack stack = new ItemStack(item, 37, 7); stack.setTagCompound(typedTag());
            return stack.writeToNBT(new NBTTagCompound());
        }
        private static NBTTagCompound fluidRaw(Fluid fluid) {
            FluidStack stack = new FluidStack(fluid, 37); stack.tag = typedTag(); return stack.writeToNBT(new NBTTagCompound());
        }
        private static NBTTagCompound nativeRaw(boolean item, Object stack) {
            return item ? ((ItemStack) stack).writeToNBT(new NBTTagCompound()) : ((FluidStack) stack).writeToNBT(new NBTTagCompound());
        }
        private static NBTTagCompound typedTag() {
            NBTTagCompound nested = new NBTTagCompound(); nested.setShort("mode", (short) 300); nested.setLong("total", 3000000000L);
            NBTTagCompound tag = new NBTTagCompound(); tag.setByte("flag", (byte) -7); tag.setInteger("choice", 1);
            tag.setByteArray("payload", new byte[] {0, -1, 127}); tag.setTag("nested", nested); return tag;
        }
        private static SemanticValue typedValue() {
            return SemanticValue.properties(SemanticValue.property("flag", SemanticValue.byteValue((byte) -7)),
                SemanticValue.property("choice", SemanticValue.intValue(1)),
                SemanticValue.property("payload", SemanticValue.bytes(new byte[] {0, -1, 127})),
                SemanticValue.property("nested", SemanticValue.properties(SemanticValue.property("mode", SemanticValue.shortValue((short) 300)),
                    SemanticValue.property("total", SemanticValue.longValue(3000000000L)))));
        }
        private static GregTechMEInputProfile profile(boolean item) { return item ? GregTechMEInputProfile.ITEM : GregTechMEInputProfile.FLUID; }
        private static NBTTagCompound entry(int index, NBTTagCompound config) {
            NBTTagCompound entry = new NBTTagCompound(); entry.setInteger("index", index);
            if (config != null) entry.setTag("config", config); return entry;
        }
        private static NBTTagCompound source(boolean item, NBTTagCompound... entries) {
            NBTTagList slots = new NBTTagList(); for (NBTTagCompound entry : entries) slots.appendTag(entry);
            NBTTagCompound source = new NBTTagCompound(); source.setTag("slots", slots);
            source.setBoolean(GregTechMEInputCodec.automaticKey(item), false);
            source.setInteger(GregTechMEInputCodec.minimumKey(item), 3); source.setInteger("refreshTime", 5);
            source.setBoolean("additionalConnection", true); source.setString("proxy", "运行态不属于模板"); return source;
        }
        private static void readGap(GregTechMEInputCodec codec, boolean item, NBTTagCompound source, String expected) throws IOException {
            NBTTagCompound before = (NBTTagCompound) source.copy();
            try { gap(expected, () -> codec.read(profile(item), item, source)); }
            finally { assertEquals(before, source); }
        }
        private static void gap(String expected, Action action) throws IOException {
            try { action.run(); fail("应拒绝：" + expected); }
            catch (IOException failure) {
                assertTrue(failure instanceof ForgeBlockContent.HostEncodingGap); assertEquals(expected, failure.getMessage());
            }
        }
        private interface Action { void run() throws IOException; }
    }
}
