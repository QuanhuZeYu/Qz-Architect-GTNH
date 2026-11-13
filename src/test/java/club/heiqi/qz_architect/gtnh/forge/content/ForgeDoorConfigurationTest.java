package club.heiqi.qz_architect.gtnh.forge.content;

import static org.junit.Assert.*;
import static club.heiqi.qz_architect.core.content.SemanticValue.property;

import java.util.Collections;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.gtnh.testing.ForgeTestRuntime;

public class ForgeDoorConfigurationTest {
    @Test public void writesExplicitValuesAndPreservesMissingFields() throws Exception {
        ForgeTestRuntime.run(Scenario.class, "writeValues");
    }

    @Test public void wrongTypesKeepEachOutputFallbackPolicy() throws Exception {
        ForgeTestRuntime.run(Scenario.class, "writeWrongTypes");
    }

    @Test public void sourceReadsTypedFieldsAndLooseCentered() throws Exception {
        ForgeTestRuntime.run(Scenario.class, "readSource");
    }

    @Test public void existingFormalValuesWinIncludingFalseZeroAndWrongType() throws Exception {
        ForgeTestRuntime.run(Scenario.class, "existingFormal");
    }

    @Test public void adapterChecksFormalTypesAndEntityRoles() throws Exception {
        ForgeTestRuntime.run(Scenario.class, "formalProblems");
    }

    @Test public void adapterMatchesAliasesWithByteOnlyBooleanSources() throws Exception {
        ForgeTestRuntime.run(Scenario.class, "sourceAliases");
    }

    @Test public void adapterKeepsSourceBoundariesAndFirstProblem() throws Exception {
        ForgeTestRuntime.run(Scenario.class, "sourceProblems");
    }

    /** 场景与真实生产类在既有 Forge 承载中运行，期待独立给定。 */
    public static class Scenario {
        public static void writeValues() {
            NBTTagCompound tag = nativeValues();
            NBTTagCompound original = (NBTTagCompound) tag.copy();
            ForgeDoorConfiguration.write(tag, SemanticValue.properties());
            assertEquals(original, tag);
            ForgeDoorConfiguration.write(tag, null);
            assertEquals(original, tag);
            SemanticValue state = formalValues();
            ForgeDoorConfiguration.write(tag, state);
            assertTrue(tag.hasKey("centered", 1));
            assertFalse(tag.getBoolean("centered"));
            assertEquals("slide", tag.getString("movement"));
            assertTrue(tag.hasKey("openingTime", 3));
            assertEquals(0, tag.getInteger("openingTime"));
            assertEquals("quiet", tag.getString("sound"));
            assertFalse(tag.getBoolean("redstone"));
            assertTrue(tag.getBoolean("doubleDoor"));
            assertEquals(13, tag.getInteger("autoCloseTime"));
            assertEquals(original.getTag("unrelated"), tag.getTag("unrelated"));
            assertField(state, "door_opening_time", SemanticValue.intValue(0));
        }

        public static void writeWrongTypes() {
            // BYTE=1 与 TEXT=true 都不是正式 BOOLEAN；各类错型均应写 false。
            SemanticValue[] wrong = { SemanticValue.nullValue(), SemanticValue.byteValue((byte) 1),
                SemanticValue.shortValue((short) 1), SemanticValue.intValue(1), SemanticValue.longValue(1),
                SemanticValue.floatBits(0x3f800000), SemanticValue.doubleBits(0x3ff0000000000000L),
                SemanticValue.text("true"), SemanticValue.bytes(new byte[] {1}),
                SemanticValue.list(Collections.emptyList()), SemanticValue.properties() };
            for (SemanticValue value : wrong) {
                NBTTagCompound tag = nativeValues();
                ForgeDoorConfiguration.write(tag, SemanticValue.properties(
                    property("door_centered", value), property("door_redstone", value),
                    property("door_double_door", value)));
                assertFalse(value.type.toString(), tag.getBoolean("centered"));
                assertFalse(value.type.toString(), tag.getBoolean("redstone"));
                assertFalse(value.type.toString(), tag.getBoolean("doubleDoor"));
            }
            NBTTagCompound tag = nativeValues();
            tag.setInteger("movement", 23);
            tag.setTag("sound", new NBTTagCompound());
            NBTTagCompound before = (NBTTagCompound) tag.copy();
            ForgeDoorConfiguration.write(tag, SemanticValue.properties(
                property("door_movement", SemanticValue.bool(true)),
                property("door_sound", SemanticValue.intValue(0)),
                property("door_opening_time", SemanticValue.text("9")),
                property("door_auto_close_time", SemanticValue.longValue(9))));
            assertEquals(before.getTag("movement"), tag.getTag("movement"));
            assertEquals(before.getTag("sound"), tag.getTag("sound"));
            assertEquals(6, tag.getInteger("openingTime"));
            assertEquals(0, tag.getInteger("autoCloseTime"));
        }

        public static void readSource() {
            SemanticValue empty = SemanticValue.properties();
            assertSame(empty, GtnhSourceInput.doorConfiguration(empty, null));
            SemanticValue missing = GtnhSourceInput.doorConfiguration(empty, new NBTTagCompound());
            assertField(missing, "door_centered", SemanticValue.bool(false));
            assertEquals(1, missing.propertyValues().size());
            NBTTagCompound data = nativeValues();
            NBTTagCompound before = (NBTTagCompound) data.copy();
            SemanticValue state = GtnhSourceInput.doorConfiguration(empty, data);
            assertField(state, "door_centered", SemanticValue.bool(true));
            assertField(state, "door_movement", SemanticValue.text("rotate"));
            assertField(state, "door_opening_time", SemanticValue.intValue(21));
            assertField(state, "door_sound", SemanticValue.text("loud"));
            assertField(state, "door_redstone", SemanticValue.bool(true));
            assertField(state, "door_double_door", SemanticValue.bool(false));
            assertField(state, "door_auto_close_time", SemanticValue.intValue(34));
            assertEquals(before, data);
            data.setInteger("centered", 1);
            data.setInteger("movement", 1);
            data.setByte("openingTime", (byte) 1);
            data.setInteger("sound", 1);
            data.setInteger("redstone", 1);
            data.setString("doubleDoor", "true");
            data.setLong("autoCloseTime", 1);
            before = (NBTTagCompound) data.copy();
            state = GtnhSourceInput.doorConfiguration(empty, data);
            assertField(state, "door_centered", SemanticValue.bool(true));
            assertEquals(1, state.propertyValues().size());
            assertEquals(before, data);
            data.setString("centered", "true");
            assertField(GtnhSourceInput.doorConfiguration(empty, data), "door_centered", SemanticValue.bool(false));
            assertTrue(empty.propertyValues().isEmpty());
        }

        public static void existingFormal() {
            SemanticValue declared = SemanticValue.properties(
                property("door_centered", SemanticValue.bool(false)),
                property("door_movement", SemanticValue.intValue(4)),
                property("door_opening_time", SemanticValue.intValue(0)),
                property("door_sound", SemanticValue.nullValue()),
                property("door_redstone", SemanticValue.bool(false)),
                property("door_double_door", SemanticValue.text("kept")),
                property("door_auto_close_time", SemanticValue.intValue(0)));
            NBTTagCompound data = nativeValues();
            NBTTagCompound before = (NBTTagCompound) data.copy();
            assertEquals(declared, GtnhSourceInput.doorConfiguration(declared, data));
            assertEquals(before, data);
            NBTTagCompound output = nativeValues();
            ForgeDoorConfiguration.write(output, declared);
            assertFalse(output.getBoolean("centered"));
            assertEquals(0, output.getInteger("openingTime"));
            assertFalse(output.getBoolean("redstone"));
            assertEquals(0, output.getInteger("autoCloseTime"));
        }

        public static void formalProblems() {
            MalisisBlockAdapter adapter = new MalisisBlockAdapter("minecraft:wooden_door", true);
            SemanticValue good = formalValues();
            assertEquals("", problem(adapter, good, true, 0));
            assertEquals("目标门配置缺少可承载的实体成员", problem(adapter, good, false, 0));
            assertEquals("目标门配置缺少可承载的实体成员", problem(adapter, good, true, 8));
            assertEquals("", problem(adapter, SemanticValue.properties(), false, 8));
            assertEquals("目标门配置字段类型不符：door_centered", problem(adapter,
                SemanticFields.with(good, "door_centered", SemanticValue.byteValue((byte) 1)), true, 0));
            assertEquals("目标门配置字段类型不符：door_opening_time", problem(adapter,
                SemanticFields.with(good, "door_opening_time", SemanticValue.longValue(0)), true, 0));
            assertEquals("目标门配置字段类型不符：door_sound", problem(adapter,
                SemanticFields.with(good, "door_sound", SemanticValue.bool(false)), true, 0));
            // 两个独立坏字段同时存在，按实际属性迭代顺序先 movement 后 sound。
            SemanticValue bad = SemanticFields.with(good, "door_sound", SemanticValue.bool(false));
            bad = SemanticFields.with(bad, "door_movement", SemanticValue.intValue(1));
            assertEquals("目标门配置字段类型不符：door_movement", problem(adapter, bad, true, 0));
            assertEquals("替换宿主门尚未声明此目标数据能力：a_unknown", problem(adapter,
                SemanticFields.with(bad, "a_unknown", SemanticValue.bool(false)), true, 0));
            MalisisBlockAdapter projected = new MalisisBlockAdapter("minecraft:wooden_door", true, true);
            assertEquals("", problem(projected, good, true, 0));
        }

        public static void sourceAliases() {
            MalisisBlockAdapter adapter = new MalisisBlockAdapter("minecraft:wooden_door", true);
            SemanticValue declared = SemanticValue.properties(
                property("door_centered", SemanticValue.bool(true)),
                property("door_movement", SemanticValue.text("slide")),
                property("door_opening_time", SemanticValue.intValue(0)),
                property("door_sound", SemanticValue.text("quiet")),
                property("door_redstone", SemanticValue.bool(true)),
                property("door_double_door", SemanticValue.bool(true)),
                property("door_auto_close_time", SemanticValue.intValue(13)));
            SemanticValue raw = SemanticValue.properties(
                property("centered", SemanticValue.byteValue((byte) -128)),
                property("movement", SemanticValue.text("slide")),
                property("openingTime", SemanticValue.intValue(0)),
                property("sound", SemanticValue.text("quiet")),
                property("redstone", SemanticValue.byteValue((byte) 2)),
                property("doubleDoor", SemanticValue.byteValue((byte) 127)),
                property("autoCloseTime", SemanticValue.intValue(13)));
            assertEquals("", problem(adapter, SemanticFields.with(declared, "properties", raw), true, 0));
            for (SemanticValue wrong : new SemanticValue[] { SemanticValue.intValue(1), SemanticValue.bool(true) }) {
                assertEquals("目标门布尔来源类型不符：centered", problem(adapter,
                    SemanticFields.with(declared, "properties", SemanticFields.with(raw, "centered", wrong)), true, 0));
            }
            assertEquals("目标门来源配置尚未归入正式语义：openingTime", problem(adapter,
                SemanticFields.with(declared, "properties", SemanticFields.with(raw, "openingTime", SemanticValue.longValue(0))), true, 0));
            assertEquals("目标门来源配置尚未归入正式语义：movement", problem(adapter,
                SemanticFields.with(declared, "properties", SemanticFields.with(raw, "movement", SemanticValue.intValue(1))), true, 0));
            assertEquals("目标门来源配置尚未归入正式语义：sound", problem(adapter,
                SemanticFields.with(declared, "properties", SemanticFields.with(raw, "sound", SemanticValue.text("other"))), true, 0));
            assertEquals("目标门来源配置尚未归入正式语义：centered", problem(adapter,
                SemanticValue.properties(property("properties", SemanticValue.properties(
                    property("centered", SemanticValue.byteValue((byte) 0))))), true, 0));
            assertEquals("", problem(adapter, SemanticValue.properties(
                property("door_centered", SemanticValue.bool(false)), property("properties", SemanticValue.properties(
                    property("centered", SemanticValue.byteValue((byte) 0))))), true, 0));
        }

        public static void sourceProblems() {
            MalisisBlockAdapter adapter = new MalisisBlockAdapter("minecraft:wooden_door", true);
            SemanticValue raw = SemanticValue.properties(
                property("id", SemanticValue.text("doorTileEntity")), property("x", SemanticValue.intValue(-3)),
                property("y", SemanticValue.intValue(64)), property("z", SemanticValue.intValue(8)),
                property("block", SemanticValue.intValue(77)), property("item", SemanticValue.intValue(42)),
                property("state", SemanticValue.intValue(5)), property("powered", SemanticValue.byteValue((byte) -1)));
            assertEquals("", rawProblem(adapter, raw));
            assertEquals("目标门来源属性不是正式字段集", rawProblem(adapter, SemanticValue.text("bad")));
            assertEquals("目标门来源实体类型尚未声明", rawProblem(adapter,
                SemanticFields.with(raw, "id", SemanticValue.text("trapDoorTileEntity"))));
            for (String key : new String[] { "x", "y", "z", "block", "item", "state" }) {
                assertEquals("目标门来源字段类型不符：" + key, rawProblem(adapter,
                    SemanticFields.with(raw, key, SemanticValue.byteValue((byte) 1))));
            }
            assertEquals("目标门供电来源类型不符", rawProblem(adapter,
                SemanticFields.with(raw, "powered", SemanticValue.bool(true))));
            // id、powered、x 均有错；逐步移除首错，验证实际多错场景的优先级。
            SemanticValue bad = SemanticFields.with(raw, "x", SemanticValue.text("bad"));
            bad = SemanticFields.with(bad, "powered", SemanticValue.bool(true));
            bad = SemanticFields.with(bad, "id", SemanticValue.text("wrong"));
            assertEquals("目标门来源实体类型尚未声明", rawProblem(adapter, bad));
            bad = SemanticFields.with(bad, "id", SemanticValue.text("doorTileEntity"));
            assertEquals("目标门供电来源类型不符", rawProblem(adapter, bad));
            bad = SemanticFields.with(bad, "powered", SemanticValue.byteValue((byte) 0));
            assertEquals("目标门来源字段类型不符：x", rawProblem(adapter, bad));
            bad = SemanticFields.with(bad, "a_unknown", SemanticValue.intValue(0));
            assertEquals("目标门来源配置尚无安装声明：a_unknown", rawProblem(adapter, bad));
        }

        private static NBTTagCompound nativeValues() {
            NBTTagCompound data = new NBTTagCompound();
            data.setBoolean("centered", true);
            data.setString("movement", "rotate");
            data.setInteger("openingTime", 21);
            data.setString("sound", "loud");
            data.setBoolean("redstone", true);
            data.setBoolean("doubleDoor", false);
            data.setInteger("autoCloseTime", 34);
            NBTTagCompound other = new NBTTagCompound();
            other.setLong("marker", 91);
            data.setTag("unrelated", other);
            return data;
        }

        private static SemanticValue formalValues() {
            return SemanticValue.properties(
                property("door_centered", SemanticValue.bool(false)), property("door_movement", SemanticValue.text("slide")),
                property("door_opening_time", SemanticValue.intValue(0)), property("door_sound", SemanticValue.text("quiet")),
                property("door_redstone", SemanticValue.bool(false)), property("door_double_door", SemanticValue.bool(true)),
                property("door_auto_close_time", SemanticValue.intValue(13)));
        }

        private static void assertField(SemanticValue value, String key, SemanticValue expected) {
            assertEquals(key, expected, SemanticFields.get(value, key));
        }

        private static String problem(MalisisBlockAdapter adapter, SemanticValue state, boolean tile, int metadata) {
            Interpretation target = new Interpretation("minecraft:wooden_door", state, tile,
                Collections.emptyList(), Collections.emptyList(), "", null, false, "");
            return adapter.configurationProblem(target, metadata);
        }

        private static String rawProblem(MalisisBlockAdapter adapter, SemanticValue raw) {
            return problem(adapter, SemanticValue.properties(property("properties", raw)), true, 0);
        }
    }
}
