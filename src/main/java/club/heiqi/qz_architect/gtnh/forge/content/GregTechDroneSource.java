package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.Map;

import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagByte;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.IExtendedEntityProperties;

import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.construction.ForgeVehicleHosts;

/** 仅承认已核对的 Drone 原生来源默认附加资料，不解释非默认注入、油浸或梯子行为。 */
final class GregTechDroneSource implements ForgeVehicleHosts.Behavior {
    private static final float DRONE_SIZE = 0.2F;
    private static final int SIZE_BITS = Float.floatToRawIntBits(DRONE_SIZE);
    private static final NBTTagCompound DEFAULT_DATA = defaultData();
    private static final NBTTagCompound DEFAULT_INFUSION = defaultInfusion();
    // BuildCraftOilTweak 1.1.3 的 init 将 inOil 设为 false，保存为 BYTE0；非默认油浸仍须单独声明行为。
    private static final NBTTagByte DEFAULT_OIL = new NBTTagByte((byte) 0);

    GregTechDroneSource() {}

    private static boolean drone(Entity entity) {
        return entity != null && GregTechEntityRuntime.DRONE_CLASS.equals(entity.getClass().getName());
    }

    @Override public boolean extensions(Entity entity, Map<?, ?> properties) throws IOException {
        if (!drone(entity)) return false;
        for (Object property : properties.values()) {
            if (!(property instanceof IExtendedEntityProperties)) return false;
            String type = property.getClass().getName();
            if (type.equals("com.thecodewarrior.catwalks.util.CatwalkEntityProperties")) {
                if (!inactiveCatwalk(property)) return false;
                // 2.4.2-GTNH 的 save/load 均为空；空保存仅佐证，准入仍先核实际非活动字段。
                NBTTagCompound saved = new NBTTagCompound();
                ((IExtendedEntityProperties) property).saveNBTData(saved);
                if (!saved.hasNoTags()) return false;
                continue;
            }
            String key;
            if (type.equals("com.kentington.thaumichorizons.common.lib.EntityInfusionProperties")) key = "CreatureInfusion";
            else if (type.equals("buildcraft.oiltweak.OilTweakProperties")) key = "oiltweak.inOil";
            else return false;
            // 只调用已核对的精确实现；未知属性及子类不会触发其任意保存回调。
            NBTTagCompound saved = new NBTTagCompound();
            ((IExtendedEntityProperties) property).saveNBTData(saved);
            if (saved.func_150296_c().size() != 1 || !isDefaultField(key, saved.getTag(key))) return false;
        }
        return true;
    }

    private static boolean inactiveCatwalk(Object property) throws IOException {
        // Forge只初始化EntityConstructing时已有的EEP；Catwalk在LivingUpdate懒注册保留构造默认0，构造期init则为-10。
        int timeout = (Integer) catwalkField(property, "timeout", int.class);
        // Catwalk 2.4.2-GTNH 的高速/滑梯标志会改变运动与音效，只准入两条已证生命周期的非活动默认值。
        if ((timeout != 0 && timeout != -10)
            || Double.doubleToRawLongBits((Double) catwalkField(property, "multiplier", double.class)) != Double.doubleToRawLongBits(0.0D)
            || (Boolean) catwalkField(property, "isInList", boolean.class)
            || (Boolean) catwalkField(property, "highSpeedLadder", boolean.class)
            || (Boolean) catwalkField(property, "isSlidingDownLadder", boolean.class)) return false;
        // 坐标由初始化及 Living 更新记录；自动飞行随后可移位，历史记录不要求等于当前位置。
        for (String name : new String[] {"lastStepX", "lastStepY", "lastStepZ", "lastPosX", "lastPosY", "lastPosZ"})
            if (!Double.isFinite((Double) catwalkField(property, name, double.class))) return false;
        return true;
    }

    private static Object catwalkField(Object property, String name, Class<?> expected) throws IOException {
        try {
            Field field = property.getClass().getField(name);
            if (field.getType() != expected)
                throw new ForgeBlockContent.HostEncodingGap("Catwalk非活动属性公开字段类型不符：" + name);
            return field.get(property);
        } catch (ReflectiveOperationException failure) {
            throw new ForgeBlockContent.HostEncodingGap("Catwalk非活动属性公开字段ABI不可用：" + name + "（" + failure.getClass().getSimpleName() + "）");
        }
    }

    @Override public boolean derivedData(Entity entity, NBTTagCompound data) {
        if (!drone(entity) || data == null) return false;
        // 空资料沿用宿主基础资格；Witchery记录的初始尺寸必须仍是当前原生默认尺寸。
        if (data.hasNoTags()) return true;
        return DEFAULT_DATA.equals(data) && Float.floatToRawIntBits(entity.width) == SIZE_BITS
            && Float.floatToRawIntBits(entity.height) == SIZE_BITS;
    }

    private static NBTTagCompound defaultData() {
        // Witchery 0.24.1 在 Living 入世时记录尺寸，GT265 Drone 构造尺寸为 0.2F/0.2F。
        NBTTagCompound data = new NBTTagCompound();
        data.setFloat("WITCInitialWidth", DRONE_SIZE);
        data.setFloat("WITCInitialHeight", DRONE_SIZE);
        return data;
    }

    static boolean isDefaultField(String key, NBTBase value) {
        if ("CreatureInfusion".equals(key)) return DEFAULT_INFUSION.equals(value);
        return "oiltweak.inOil".equals(key) && DEFAULT_OIL.equals(value);
    }

    private static NBTTagCompound defaultInfusion() {
        // ThaumicHorizons 1.8.28 为新出生 Living 附加此默认值；非默认注入、归属和开关均属未声明行为。
        // 私有固定模板只作 equals 比较，精确保留类型、数组长度与键集合，来源自身继续由原捕获链保存。
        NBTTagCompound value = new NBTTagCompound();
        value.setIntArray("Infusions", new int[12]);
        value.setIntArray("PlayerInfusions", new int[12]);
        NBTTagCompound costs = new NBTTagCompound();
        costs.setTag("Aspects", new NBTTagList());
        value.setTag("InfusionCosts", costs);
        value.setBoolean("sitting", false);
        value.setBoolean("toggleClimb", false);
        value.setBoolean("toggleInvisible", false);
        value.setInteger("tumorWarp", 0);
        value.setInteger("tumorWarpTemp", 0);
        value.setInteger("tumorWarpPermanent", 0);
        return value;
    }
}
