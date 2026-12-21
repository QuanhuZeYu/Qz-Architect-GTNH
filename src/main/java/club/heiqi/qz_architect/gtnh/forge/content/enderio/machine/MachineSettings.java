package club.heiqi.qz_architect.gtnh.forge.content.enderio.machine;

import static club.heiqi.qz_architect.gtnh.content.enderio.machine.MachineSemantics.QUADRANTS;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.enderio.machine.MachineSemantics;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;
import crazypants.enderio.machine.AbstractMachineEntity;
import crazypants.enderio.machine.alloy.TileAlloySmelter;
import crazypants.enderio.machine.buffer.TileBuffer;
import crazypants.enderio.machine.crafter.TileCrafter;
import crazypants.enderio.machine.farm.TileFarmStation;
import crazypants.enderio.machine.monitor.TilePowerMonitor;
import crazypants.enderio.machine.obelisk.weather.TileWeatherObelisk;
import crazypants.enderio.machine.tank.TileTank;

/** 同一白名单服务来源、现场和安装。仅在宿主边界使用原生序号、槽号与元数据。 */
final class MachineSettings {

    private static final List<String> TANKS = Arrays.asList("STANDARD", "ENHANCED");
    private static final List<String> BUFFERS = Arrays.asList("ITEM", "POWER", "OMNI");
    private static final List<String> VOID_MODES = Arrays.asList("ALWAYS", "IF_NOT_CONTAINER", "NEVER");

    private static final Method WEATHER_CONTROL = weatherControl();

    private MachineSettings() {}

    // 早期天气方尖碑没有红石触发模式。仅停用这一机型，不能把缺失字段当成关闭。
    private static Method weatherControl() {
        try {
            Method getter = TileWeatherObelisk.class.getMethod("getLaunchOnRedstone");
            return getter.getReturnType() == boolean.class ? getter : null;
        } catch (NoSuchMethodException unavailable) {
            return null;
        }
    }

    static String problem(MachineSemantics machine) {
        return machine == MachineSemantics.WEATHER && WEATHER_CONTROL == null
            ? "当前 Ender IO 天气方尖碑不支持红石触发模式" : "";
    }

    private static boolean launchOnRedstone(AbstractMachineEntity tile) throws IOException {
        if (WEATHER_CONTROL == null) throw new HostEncodingGap(problem(MachineSemantics.WEATHER));
        try {
            return (Boolean) WEATHER_CONTROL.invoke(tile);
        } catch (ReflectiveOperationException failure) {
            throw new IOException("无法读取天气方尖碑的红石触发模式", failure);
        }
    }

    private static List<String> variants(MachineSemantics kind) {
        switch (kind) {
            case TANK:
                return TANKS;
            case BUFFER:
                return BUFFERS;
            default:
                return java.util.Collections.emptyList();
        }
    }

    static int metadata(MachineSemantics kind, SemanticValue state) {
        List<String> variants = variants(kind);
        return variants.isEmpty() ? 0 : variants.indexOf(SemanticFields.text(state, "variant"));
    }

    static SemanticValue base(MachineSemantics kind, int metadata) {
        List<String> variants = variants(kind);
        if (metadata < 0 || metadata >= Math.max(1, variants.size())) {
            return null;
        }
        SemanticValue state = SemanticValue.properties(SemanticValue.property("block_entity", SemanticValue.bool(true)));
        if (variants.isEmpty()) {
            return state;
        }
        return SemanticFields.with(state, "variant", SemanticValue.text(variants.get(metadata)));
    }

    /** 库存模板是另一份业务资料，不把它当成机器配置或静默降级为空配方。 */
    private static void requireEmptyGrid(NBTTagCompound tag) throws IOException {
        if (tag.hasKey("craftingGrid")) {
            NBTTagCompound grid = tag.getCompoundTag("craftingGrid");
            if (!grid.hasKey("Items", 9) || ((NBTTagList) grid.getTag("Items")).tagCount() != 0) {
                throw new HostEncodingGap("Ender IO 自动合成器暂不支持非空配方模板");
            }
        }
    }

    static SemanticValue read(MachineSemantics kind, int metadata, AbstractMachineEntity tile, NBTTagCompound tag)
        throws IOException {
        SemanticValue base = base(kind, metadata);
        if (base == null) {
            throw new HostEncodingGap("Ender IO 机器未声明该成品变体");
        }
        SemanticValue controls = tile == null ? MachineControlCodec.read(tag) : MachineControlCodec.read(tile);
        Map<String, SemanticValue> state = new TreeMap<>(controls.propertyValues());
        state.putAll(base.propertyValues());
        state.put("semantic_complete", SemanticValue.bool(true));
        switch (kind) {
            case ALLOY:
                String mode = tile == null ? alloyMode(tag) : ((TileAlloySmelter) tile).getMode().name();
                state.put("alloy_mode", SemanticValue.text(mode));
                break;
            case TANK:
                String policy = tile == null ? voidMode(tag, metadata) : ((TileTank) tile).getVoidMode().name();
                state.put("void_mode", SemanticValue.text(policy));
                break;
            case BUFFER:
                readBuffer(state, metadata, (TileBuffer) tile, tag);
                break;
            case CRAFTER:
                if (tag == null) {
                    // 原生只公开配方的共同存档接口，不能用会修改同步标志的 writeToNBT。
                    tag = new NBTTagCompound();
                    tile.writeCommon(tag);
                }
                requireEmptyGrid(tag);
                boolean stacks = tile == null ? flag(tag, "bufferStacks") : ((TileCrafter) tile).isBufferStacks();
                state.put("buffer_stacks", SemanticValue.bool(stacks));
                break;
            case FARM:
                state.put("supply_locks", locks((TileFarmStation) tile, tag));
                break;
            case WEATHER:
                boolean launch = tile == null ? flag(tag, "weatherobeliskcontrolmode")
                    : launchOnRedstone(tile);
                state.put("launch_on_redstone", SemanticValue.bool(launch));
                break;
            case MONITOR:
                TilePowerMonitor monitor = (TilePowerMonitor) tile;
                boolean enabled = monitor == null ? flag(tag, "engineControlEnabled") : monitor.isEngineControlEnabled();
                float start = monitor == null ? level(tag, "startLevel") : monitor.getStartLevel();
                float stop = monitor == null ? level(tag, "stopLevel") : monitor.getStopLevel();
                state.put("engine_control", SemanticValue.bool(enabled));
                state.put("start_level", SemanticValue.floatBits(Float.floatToRawIntBits(start)));
                state.put("stop_level", SemanticValue.floatBits(Float.floatToRawIntBits(stop)));
                break;
            default:
                break;
        }
        SemanticValue result = SemanticFields.value(state);
        String problem = MachineSemantics.problem(kind.identity, result);
        if (!problem.isEmpty()) {
            throw new HostEncodingGap(problem);
        }
        return result;
    }

    private static boolean flag(NBTTagCompound tag, String key) throws IOException {
        if (!tag.hasKey(key, 1) || tag.getByte(key) < 0 || tag.getByte(key) > 1) {
            throw new HostEncodingGap("Ender IO 机器的开关字段无效：" + key);
        }
        return tag.getBoolean(key);
    }

    private static float level(NBTTagCompound tag, String key) throws IOException {
        if (!tag.hasKey(key, 5)) {
            throw new HostEncodingGap("Ender IO 功率监控缺少原生阈值：" + key);
        }
        return tag.getFloat(key);
    }

    private static String alloyMode(NBTTagCompound tag) throws IOException {
        int mode = tag.getShort("mode");
        TileAlloySmelter.Mode[] modes = TileAlloySmelter.Mode.values();
        if (!tag.hasKey("mode", 2) || mode < 0 || mode >= modes.length) {
            throw new HostEncodingGap("Ender IO 合金炉模式无效");
        }
        return modes[mode].name();
    }

    private static String voidMode(NBTTagCompound tag, int metadata) throws IOException {
        if (!tag.hasKey("tankType", 3) || tag.getInteger("tankType") != metadata) {
            throw new HostEncodingGap("Ender IO 储罐类型与成品不符");
        }
        int mode = tag.getInteger("voidMode");
        if (!tag.hasKey("voidMode", 3) || mode < 0 || mode >= VOID_MODES.size()) {
            throw new HostEncodingGap("Ender IO 储罐销毁模式无效");
        }
        return VOID_MODES.get(mode);
    }

    private static void readBuffer(Map<String, SemanticValue> state, int metadata, TileBuffer tile, NBTTagCompound tag)
        throws IOException {
        boolean creative = tile == null ? flag(tag, "creative") : tile.isCreative();
        boolean inventory = tile == null ? flag(tag, "hasInv") : tile.hasInventory();
        boolean power = tile == null ? flag(tag, "hasPower") : tile.hasPower();
        boolean painted = tile == null ? tag.hasKey("sourceBlockId") : tile.getSourceBlock() != null;
        if (creative || painted || inventory != (metadata != 1) || power != (metadata != 0)) {
            throw new HostEncodingGap("Ender IO 仅支持类型匹配且未涂装的普通缓冲器");
        }
        if (tile == null && (!tag.hasKey("maxIn", 3) || !tag.hasKey("maxOut", 3))) {
            throw new HostEncodingGap("Ender IO 缓冲器缺少输入输出限制");
        }
        state.put("max_input", SemanticValue.intValue(tile == null ? tag.getInteger("maxIn") : tile.getMaxInput()));
        state.put("max_output", SemanticValue.intValue(tile == null ? tag.getInteger("maxOut") : tile.getMaxOutput()));
    }

    private static SemanticValue locks(TileFarmStation farm, NBTTagCompound tag) throws IOException {
        boolean[] locked = new boolean[QUADRANTS.size()];
        if (tag != null && tag.hasKey("lockedSlots")) {
            if (!tag.hasKey("lockedSlots", 11) || tag.getIntArray("lockedSlots").length > locked.length) {
                throw new HostEncodingGap("Ender IO 农场锁定槽表无效");
            }
            for (int slot : tag.getIntArray("lockedSlots")) {
                int index = slot - TileFarmStation.minSupSlot;
                if (index < 0 || index >= locked.length || locked[index]) {
                    throw new HostEncodingGap("Ender IO 农场锁定槽越界或重复");
                }
                locked[index] = true;
            }
        }
        Map<String, SemanticValue> result = new TreeMap<>();
        for (int i = 0; i < locked.length; i++) {
            boolean value = farm == null ? locked[i] : farm.isSlotLocked(TileFarmStation.minSupSlot + i);
            result.put(QUADRANTS.get(i), SemanticValue.bool(value));
        }
        return SemanticFields.value(result);
    }

    static void write(MachineSemantics kind, SemanticValue state, int metadata, NBTTagCompound tag) throws IOException {
        MachineControlCodec.write(tag, state);
        switch (kind) {
            case ALLOY:
                TileAlloySmelter.Mode mode = TileAlloySmelter.Mode.valueOf(SemanticFields.text(state, "alloy_mode"));
                tag.setShort("mode", (short) mode.ordinal());
                break;
            case TANK:
                tag.setInteger("slotLayoutVersion", 1);
                tag.setInteger("tankType", metadata);
                tag.setInteger("voidMode", VOID_MODES.indexOf(SemanticFields.text(state, "void_mode")));
                break;
            case BUFFER:
                tag.setBoolean("creative", false);
                tag.setBoolean("hasInv", metadata != 1);
                tag.setBoolean("hasPower", metadata != 0);
                tag.setInteger("maxIn", SemanticFields.integer(state, "max_input", -1));
                tag.setInteger("maxOut", SemanticFields.integer(state, "max_output", -1));
                break;
            case CRAFTER:
                requireEmptyGrid(tag);
                tag.setBoolean("bufferStacks", SemanticFields.flag(state, "buffer_stacks"));
                break;
            case FARM:
                tag.setInteger("slotLayoutVersion", 3);
                SemanticValue locks = SemanticFields.get(state, "supply_locks");
                int[] slots = new int[QUADRANTS.size()];
                int count = 0;
                for (int i = 0; i < slots.length; i++) {
                    if (SemanticFields.flag(locks, QUADRANTS.get(i))) {
                        slots[count++] = TileFarmStation.minSupSlot + i;
                    }
                }
                tag.setIntArray("lockedSlots", Arrays.copyOf(slots, count));
                break;
            case WEATHER:
                tag.setBoolean("weatherobeliskcontrolmode", SemanticFields.flag(state, "launch_on_redstone"));
                break;
            case MONITOR:
                tag.setBoolean("engineControlEnabled", SemanticFields.flag(state, "engine_control"));
                tag.setFloat("startLevel", Float.intBitsToFloat((int) SemanticFields.get(state, "start_level").bits()));
                tag.setFloat("stopLevel", Float.intBitsToFloat((int) SemanticFields.get(state, "stop_level").bits()));
                break;
            default:
                break;
        }
    }
}
