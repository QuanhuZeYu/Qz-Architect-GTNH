package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPollutionDetectorProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 固定公开NBT编解码；同MTE只替换阈值，完整载体和另外两个持久观察作前后回证。 */
final class GregTechPollutionDetectorCodec {
    static final String TYPE = "gtPlusPlus.xmod.gregtech.common.tileentities.machines.basic.MTEPollutionDetector";
    static final String TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock";
    static final String ROOT = "mRedstoneLevel", LABEL = "污染探测器";
    private static final Set<String> SAVED = new LinkedHashSet<>(Arrays.asList(ROOT, "mCurrentPollution", "mAveragePollution"));
    private static final GregTechSensorBindingBase.Sensor SENSOR = new GregTechSensorBindingBase.Sensor(TYPE,
        GregTechPollutionDetectorProfile.NATIVE_ID, GregTechPollutionDetectorProfile.MACHINE, GregTechPollutionDetectorProfile.TIER,
        GregTechPollutionDetectorProfile.ID, GregTechPollutionDetectorProfile.INSTANCE, LABEL);
    private GregTechPollutionDetectorCodec() {}
    static GregTechSensorBindingBase.Source source(Object prototype) throws ReflectiveOperationException, IOException {
        return new GregTechSensorBindingBase.Source(SENSOR, prototype);
    }
    static final class Facts {
        final GregTechSensorBindingBase.Source source;
        final Object prototype; final Class<?> type;
        final GregTechMetaFacts.ZeroSlotTiered layout; final GregTechMetaFacts.Carrier carrier;
        final Method save, load, real, create, energy, steam, capacity;
        final Method[] zeros; final Method electric, enetIn, enetOut, facing;
        Facts(GregTechSensorBindingBase.Source source) throws ReflectiveOperationException, IOException {
            this.source = source; prototype = source.prototype; type = source.type;
            Class<?> parent = type;
            for (String expected : new String[] {TYPE, TIERED, GregTechMetaFacts.META, GregTechMetaFacts.COMMON}) {
                if (parent != nativeClass(expected)) throw gap("精确父链变化"); parent = parent.getSuperclass();
            }
            // 本叶公开size归TYPE，其余零槽backing、等级、Access沿共同事实。
            layout = new GregTechMetaFacts.ZeroSlotTiered(prototype, TYPE); carrier = GregTechMetaFacts.carrier(type);
            if (layout.level != GregTechPollutionDetectorProfile.TIER || layout.metadata != GregTechPollutionDetectorProfile.METADATA)
                throw gap("等级或载体metadata变化");
            save = method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
            load = method(type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
            real = method(type, "getRealInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
            create = method(type, "newMetaEntity", TYPE, nativeClass(GregTechMetaFacts.MTE), nativeClass(GregTechMetaFacts.TILE));
            method(type, "initDefaultModes", GregTechMetaFacts.COMMON, void.class, NBTTagCompound.class);
            method(type, "onRemoval", GregTechMetaFacts.COMMON, void.class);
            method(type, "onBlockDestroyed", GregTechMetaFacts.META, void.class);
            electric = method(type, "isElectric", GregTechMetaFacts.META, boolean.class);
            enetIn = method(type, "isEnetInput", TYPE, boolean.class);
            enetOut = method(type, "isEnetOutput", GregTechMetaFacts.META, boolean.class);
            facing = method(type, "isFacingValid", TYPE, boolean.class, ForgeDirection.class);
            zeros = new Method[] {method(type, "maxEUStore", GregTechMetaFacts.META, long.class),
                method(type, "maxSteamStore", GregTechMetaFacts.META, long.class),
                method(type, "maxEUInput", GregTechMetaFacts.META, long.class),
                method(type, "maxEUOutput", GregTechMetaFacts.META, long.class),
                method(type, "maxAmperesIn", TYPE, long.class), method(type, "maxAmperesOut", TYPE, long.class),
                method(type, "getMinimumStoredEU", TYPE, long.class)};
            capacity = method(type, "getCapacity", GregTechMetaFacts.COMMON, int.class);
            Class<?> tile = nativeClass(GregTechMetaFacts.TILE);
            method(type, "allowPullStack", TYPE, boolean.class, tile, int.class, ForgeDirection.class, ItemStack.class);
            method(type, "allowPutStack", TYPE, boolean.class, tile, int.class, ForgeDirection.class, ItemStack.class);
            energy = method(type, "getEUVar", GregTechMetaFacts.META, long.class);
            steam = method(type, "getSteamVar", GregTechMetaFacts.META, long.class);
            Object fresh = call(create, prototype, (Object) null);
            shape(fresh, false);
            NBTTagCompound initial = saved(fresh);
            if (initial.getLong(ROOT) != 0 || initial.getInteger("mCurrentPollution") != 0 || initial.getInteger("mAveragePollution") != 0)
                throw gap("正常新机默认配置或观察变化");
            shape(prototype, true);
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            source.definition(definition);
            if (!layout.matchesDefinition(definition.baseType, definition.circuitSlot)) throw gap("固定用途零槽布局变化");
        }
        void shape(Object meta, boolean linked) throws IOException {
            source.published();
            if (meta == null || meta.getClass() != type || !GregTechPollutionDetectorProfile.MACHINE.equals(call(source.name, meta)))
                throw gap("精确MTE身份变化");
            layout.shape(meta, GregTechPollutionDetectorProfile.TIER, LABEL);
            if (!Integer.valueOf(0).equals(call(capacity, meta))) throw gap("零流体容量变化");
            if (!Boolean.TRUE.equals(call(electric, meta)) || !Boolean.TRUE.equals(call(enetIn, meta)) || !Boolean.FALSE.equals(call(enetOut, meta)))
                throw gap("原生电气开关变化");
            for (Method zero : zeros) if (!Long.valueOf(0).equals(call(zero, meta))) throw gap("零容量或电气额度变化：" + zero.getName());
            for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) if (!Boolean.TRUE.equals(call(facing, meta, side))) throw gap("六侧front资格变化");
            if (linked) {
                carrier.present(meta, GregTechPollutionDetectorProfile.NATIVE_ID, layout.metadata, true, LABEL);
                if (!Long.valueOf(0).equals(call(energy, meta)) || !Long.valueOf(0).equals(call(steam, meta))) throw gap("现场含未承担的EU或蒸汽");
            }
        }
        NBTTagCompound saved(Object meta) throws IOException {
            NBTTagCompound tag = new NBTTagCompound(); call(save, meta, tag);
            if (!tag.func_150296_c().equals(SAVED) || !tag.hasKey(ROOT, 4) || !tag.hasKey("mCurrentPollution", 3) || !tag.hasKey("mAveragePollution", 3))
                throw gap("公开save须精确返回LONG阈值与两个INT污染观察");
            return tag;
        }
        SemanticValue configuration(Object meta) throws IOException { shape(meta, true); return value(saved(meta)); }
        void apply(Object meta, SemanticValue wanted) throws IOException {
            checked(wanted); shape(meta, true);
            TileEntity tile = carrier.live(meta, GregTechPollutionDetectorProfile.NATIVE_ID, layout.metadata, false, LABEL);
            NBTTagCompound current = saved(meta);
            if (current.getLong(ROOT) == GregTechPollutionDetectorProfile.threshold(wanted)) return;
            Object inventory = call(real, meta);
            NBTTagCompound before = new NBTTagCompound(); tile.writeToNBT(before);
            NBTTagCompound expected = (NBTTagCompound) before.copy(); encode(wanted, expected);
            NBTTagCompound modified = (NBTTagCompound) current.copy(); encode(wanted, modified);
            // 265的load仅赋值这三根，不调用super，也不写采样数组/游标/时钟；保留同一运行MTE。
            call(load, meta, modified);
            shape(meta, true);
            NBTTagCompound after = new NBTTagCompound(); tile.writeToNBT(after);
            if (carrier.live(meta, GregTechPollutionDetectorProfile.NATIVE_ID, layout.metadata, false, LABEL) != tile
                || call(real, meta) != inventory || !modified.equals(saved(meta)) || !expected.equals(after))
                throw new IOException("污染探测器同MTE阈值更新改变了观察、载体NBT或库存引用");
            tile.markDirty();
        }
    }
    static void resources(NBTTagCompound raw) throws IOException {
        GregTechMetaFacts.zeroSteamNoFluid(raw, LABEL);
        if (raw.hasKey("mStoredEnergy") && (!raw.hasKey("mStoredEnergy", 4) || raw.getLong("mStoredEnergy") != 0)) throw gap("来源能源须为LONG0");
        GregTechMetaFacts.emptyInventory(raw, "污染探测器库存须为列表", "污染探测器零槽来源含库存");
    }
    static SemanticValue capture(NBTTagCompound raw, int slots) throws IOException {
        resources(raw);
        if (slots != 0 || !raw.hasKey("Inventory", 9)) throw gap("来源缺完整零槽Inventory");
        for (String observation : new String[] {"mCurrentPollution", "mAveragePollution"})
            if (raw.hasKey(observation) && !raw.hasKey(observation, 3)) throw gap("污染观察须为INT：" + observation);
        if (raw.hasKey(ROOT) && !raw.hasKey(ROOT, 4)) throw gap("原生阈值须为LONG");
        return value(raw);
    }
    private static SemanticValue value(NBTTagCompound raw) { return GregTechPollutionDetectorProfile.value(raw.getLong(ROOT)); }
    static void checked(SemanticValue value) throws IOException {
        String invalid = GregTechPollutionDetectorProfile.INSTANCE.validate(value); if (!invalid.isEmpty()) throw gap(invalid);
    }
    static void encode(SemanticValue value, NBTTagCompound tag) { tag.setLong(ROOT, GregTechPollutionDetectorProfile.threshold(value)); }
    static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(LABEL + reason); }
}
