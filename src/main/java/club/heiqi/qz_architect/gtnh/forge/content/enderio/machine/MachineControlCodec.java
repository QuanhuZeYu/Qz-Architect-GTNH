package club.heiqi.qz_architect.gtnh.forge.content.enderio.machine;

import static club.heiqi.qz_architect.gtnh.content.enderio.machine.MachineControls.FACES;
import static club.heiqi.qz_architect.gtnh.content.enderio.machine.MachineControls.IO_MODES;
import static club.heiqi.qz_architect.gtnh.content.enderio.machine.MachineControls.REDSTONE_MODES;

import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.ForgeDirection;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.enderio.machine.MachineControls;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;
import crazypants.enderio.machine.AbstractMachineEntity;
import crazypants.enderio.machine.IoMode;
import crazypants.enderio.machine.RedstoneControlMode;

/** 只把命名控制量映射到原生 ABI。运行中的库存、能量及红石判定缓存不参与比较。 */
public final class MachineControlCodec {

    private MachineControlCodec() {}

    public static boolean compatible() {
        try {
            for (String face : FACES) {
                if (!ForgeDirection.getOrientation(FACES.indexOf(face)).name().equals(face.toUpperCase(Locale.ROOT))) {
                    return false;
                }
            }
            for (String mode : IO_MODES) {
                if (IoMode.valueOf(mode).ordinal() != IO_MODES.indexOf(mode)) {
                    return false;
                }
            }
            for (String mode : REDSTONE_MODES) {
                if (RedstoneControlMode.valueOf(mode).ordinal() != REDSTONE_MODES.indexOf(mode)) {
                    return false;
                }
            }
            return true;
        } catch (IllegalArgumentException | LinkageError missing) {
            return false;
        }
    }

    public static SemanticValue read(NBTTagCompound tag) throws IOException {
        if (tag == null || !tag.hasKey("facing", 2) || !tag.hasKey("redstoneControlMode", 3)) {
            throw new HostEncodingGap("Ender IO 机器缺少原生朝向或红石控制");
        }
        int control = tag.getInteger("redstoneControlMode");
        if (control < 0 || control >= REDSTONE_MODES.size()) {
            throw new HostEncodingGap("Ender IO 红石控制序号越界");
        }
        boolean configured = tag.hasKey("hasFaces");
        if (configured && (!tag.hasKey("hasFaces", 1) || tag.getByte("hasFaces") != 1)) {
            throw new HostEncodingGap("Ender IO 机器的六面配置标志无效");
        }
        Map<String, SemanticValue> io = new TreeMap<>();
        for (int i = 0; i < FACES.size(); i++) {
            String key = "face" + i;
            if (tag.hasKey(key) && (!configured || !tag.hasKey(key, 2))) {
                throw new HostEncodingGap("Ender IO 机器的面配置类型或标志无效：" + key);
            }
            int mode = tag.hasKey(key) ? tag.getShort(key) : IoMode.NONE.ordinal();
            if (mode < 0 || mode >= IO_MODES.size()) {
                throw new HostEncodingGap("Ender IO 机器的 I/O 序号越界：" + key);
            }
            io.put(FACES.get(i), SemanticValue.text(IO_MODES.get(mode)));
        }
        return controls(tag.getShort("facing"), REDSTONE_MODES.get(control), io);
    }

    /** 原生 writeCustomNBT 会复位同步标志，动态观察只能读公开控制量。 */
    public static SemanticValue read(AbstractMachineEntity tile) throws IOException {
        Map<String, SemanticValue> io = new TreeMap<>();
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            IoMode mode = tile.getIoMode(side);
            if (mode == null || !tile.supportsMode(side, mode)) {
                throw new HostEncodingGap("Ender IO 机器不支持当前面模式：" + side);
            }
            io.put(FACES.get(side.ordinal()), SemanticValue.text(mode.name()));
        }
        RedstoneControlMode redstone = tile.getRedstoneControlMode();
        if (redstone == null) {
            throw new HostEncodingGap("Ender IO 机器缺少红石控制模式");
        }
        return controls(tile.getFacing(), redstone.name(), io);
    }

    private static SemanticValue controls(int front, String redstone, Map<String, SemanticValue> io) throws IOException {
        if (front < 0 || front >= FACES.size()) {
            throw new HostEncodingGap("Ender IO 机器朝向超出合法范围");
        }
        SemanticValue result = SemanticValue.properties(
            SemanticValue.property("facing", SemanticValue.text(FACES.get(front))),
            SemanticValue.property("up", SemanticValue.text("up")),
            SemanticValue.property("redstone", SemanticValue.text(redstone)),
            SemanticValue.property("io", SemanticFields.value(io)));
        requireUpright(result);
        return result;
    }

    private static void requireUpright(SemanticValue state) throws IOException {
        String problem = MachineControls.placementProblem(state);
        if (!problem.isEmpty()) {
            throw new HostEncodingGap(problem);
        }
    }

    private static IoMode mode(SemanticValue state, ForgeDirection side) {
        return IoMode.valueOf(SemanticFields.text(SemanticFields.get(state, "io"), FACES.get(side.ordinal())));
    }

    public static void check(AbstractMachineEntity tile, SemanticValue state) throws IOException {
        requireUpright(state);
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            if (!tile.supportsMode(side, mode(state, side))) {
                throw new HostEncodingGap("Ender IO 机器拒绝目标 I/O 模式：" + side);
            }
        }
    }

    /** 主体阶段和最终挂载之间可能跨多个 tick。临时主体须停机并关闭原生允许关闭的面，避免吸入物资和电能。 */
    public static SemanticValue isolated(AbstractMachineEntity tile, SemanticValue state) {
        Map<String, SemanticValue> closed = new TreeMap<>();
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            IoMode quiet = tile.supportsMode(side, IoMode.DISABLED) ? IoMode.DISABLED : IoMode.NONE;
            closed.put(FACES.get(side.ordinal()), SemanticValue.text(quiet.name()));
        }
        SemanticValue stopped = SemanticFields.with(state, "redstone", SemanticValue.text(RedstoneControlMode.NEVER.name()));
        return SemanticFields.with(stopped, "io", SemanticFields.value(closed));
    }

    /**
     * 客户端按面合并更新。原生空表会省略 NONE，导致临时主体的禁用面残留在最终外观。
     * 在尚未挂载的新主体上先建立同样的隔离表，让最终配置显式覆盖每个可关闭的面。
     */
    public static void prepareRestore(AbstractMachineEntity tile) {
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            if (tile.supportsMode(side, IoMode.DISABLED)) {
                tile.setIoMode(side, IoMode.DISABLED);
            }
        }
    }

    public static void apply(AbstractMachineEntity tile, SemanticValue state) throws IOException {
        check(tile, state);
        tile.setFacing((short) FACES.indexOf(SemanticFields.text(state, "facing")));
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            IoMode desired = mode(state, side);
            if (tile.getIoMode(side) != desired) {
                tile.setIoMode(side, desired);
            }
        }
        // 读取原生配置不触发红石重算；即使枚举相等也要重新通知新主体。
        tile.setRedstoneControlMode(RedstoneControlMode.valueOf(SemanticFields.text(state, "redstone")));
    }

    public static void write(NBTTagCompound tag, SemanticValue state) throws IOException {
        requireUpright(state);
        tag.setShort("facing", (short) FACES.indexOf(SemanticFields.text(state, "facing")));
        tag.setInteger("redstoneControlMode", REDSTONE_MODES.indexOf(SemanticFields.text(state, "redstone")));
        tag.setByte("hasFaces", (byte) 1);
        // 原生读取不会清除旧的面映射，故 NONE 也必须逐面写入。
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            tag.setShort("face" + side.ordinal(), (short) mode(state, side).ordinal());
        }
    }
}
