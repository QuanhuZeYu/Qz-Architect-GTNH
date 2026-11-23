package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Set;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBaseFacingProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 普通Tooltip控制器只读事实与正常front操作分别固定，不依赖extended API。 */
final class GregTechBaseFacingFacts {
    private static final String ROOT = "gregtech.common.tileentities.machines.multi.";
    static final String TOOLTIP = "gregtech.api.metatileentity.implementations.MTETooltipMultiBlockBase";
    static final String MULTI = "gregtech.api.metatileentity.implementations.MTEMultiBlockBase";
    private GregTechBaseFacingFacts() {}
    static final class Descriptor {
        final int id; final String type, canonical;
        Descriptor(int id, String type, String canonical) { this.id = id; this.type = ROOT + type; this.canonical = canonical; }
    }
    private static final Descriptor[] TYPES = {
        new Descriptor(1155, "MTECharcoalPit", "multimachine.charcoalpile"),
        new Descriptor(1172, "MTECleanroom", "multimachine.cleanroom")
    };
    static Descriptor descriptor(Object prototype) {
        if (prototype != null) for (Descriptor descriptor : TYPES) if (descriptor.type.equals(prototype.getClass().getName())) return descriptor;
        return null;
    }
    static final class SourceFacts {
        final Descriptor descriptor; final Class<?> type;
        final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final Method front, active, slots;
        final Field backing, running, receivers, progress, maximum, runningOnLoad, outputItems, outputFluids;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            descriptor = descriptor(prototype); if (descriptor == null) throw gap("未声明的精确原型");
            type = prototype.getClass();
            if (!TOOLTIP.equals(type.getSuperclass().getName()) || !MULTI.equals(type.getSuperclass().getSuperclass().getName())) throw gap("Tooltip/Multi精确父链变化");
            registry = GregTechMetaFacts.registry(prototype, descriptor.type, descriptor.id, descriptor.canonical, "普通front");
            carrier = GregTechMetaFacts.carrier(type);
            front = method(carrier.carrierType, "getFrontFacing", GregTechMetaFacts.BASE, ForgeDirection.class);
            active = method(carrier.carrierType, "isActive", GregTechMetaFacts.BASE, boolean.class);
            slots = GregTechInventoryAbi.size(type, GregTechMetaFacts.COMMON);
            backing = field(type, "mInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
            progress = field(type, "mProgresstime", MULTI, int.class); maximum = field(type, "mMaxProgresstime", MULTI, int.class);
            runningOnLoad = field(type, "mRunningOnLoad", MULTI, boolean.class);
            outputItems = field(type, "mOutputItems", MULTI, ItemStack[].class);
            outputFluids = field(type, "mOutputFluids", MULTI, nativeClass("[Lnet.minecraftforge.fluids.FluidStack;", type.getClassLoader()));
            running = descriptor.id == 1155 ? readonly(type, "running", descriptor.type, boolean.class) : null;
            receivers = descriptor.id == 1172 ? readonly(type, "cleanroomReceivers", descriptor.type, Set.class) : null;
            method(type, "saveNBTData", MULTI, void.class, NBTTagCompound.class);
            shape(prototype); idle(prototype);
        }
        void shape(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type || !Integer.valueOf(2).equals(call(slots, meta))) throw gap("精确类或两槽布局变化");
            Object array = read(backing, meta);
            if (!(array instanceof ItemStack[]) || ((ItemStack[]) array).length != 2) throw gap("两槽backing变化");
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            registry.published("普通front");
            if (definition == null || definition.prototype() != registry.prototype || definition.id != registry.id) throw gap("固定Definition身份变化");
            Object value = meta == null ? registry.prototype : meta; shape(value);
            if (!registry.canonical.equals(call(registry.name, value))) throw gap("canonical变化");
            carrier.present(value, registry.id, definition.baseType, true, "普通front");
        }
        SemanticValue source(NBTTagCompound raw) throws IOException {
            if (!raw.hasKey("mFacing", 2)) throw gap("mFacing必须保留完整SHORT来源");
            int side = raw.getShort("mFacing");
            if (side < 2 || side > 5) throw gap("mFacing不在水平四向");
            return GregTechBaseFacingProfile.facing(GregTechMetaState.SIDES.get(side));
        }
        SemanticValue checked(SemanticValue value) throws IOException {
            String problem = GregTechBaseFacingProfile.INSTANCE.validate(value); if (!problem.isEmpty()) throw gap(problem); return value;
        }
        TileEntity tile(Object meta) throws IOException {
            Object tile = call(carrier.base, meta);
            if (!(tile instanceof TileEntity) || tile.getClass() != carrier.carrierType) throw gap("普通front载体缺席或精确类变化");
            return (TileEntity) tile;
        }
        SemanticValue configuration(Object meta) throws IOException {
            shape(meta); TileEntity tile = tile(meta); SemanticValue result = source(full(tile));
            ForgeDirection direction = (ForgeDirection) call(front, tile);
            if (!direction.name().equalsIgnoreCase(SemanticFields.text(result, "forward"))) throw gap("front getter与完整Tile来源不符");
            return result;
        }
        void idle(Object meta) throws IOException {
            shape(meta);
            if (((Integer) read(progress, meta)).intValue() != 0 || ((Integer) read(maximum, meta)).intValue() != 0 || Boolean.TRUE.equals(read(runningOnLoad, meta)))
                throw gap("普通控制器仍有运行周期，不能转向、移除或重建");
            if (running != null && Boolean.TRUE.equals(read(running, meta))) throw gap("木炭堆仍持有世界燃烧流程，不能重新开始或删除");
            if (receivers != null) {
                Object links = read(receivers, meta);
                if (!(links instanceof Set) || !((Set<?>) links).isEmpty()) throw gap("洁净室仍有现场receiver关联，正常移除的解绑能力尚未证明");
            }
            for (Field field : new Field[] {outputItems, outputFluids}) {
                Object value = read(field, meta);
                if (value != null) for (Object pending : (Object[]) value) if (pending != null) throw gap("普通控制器仍有已付待产物，沿原资源边界保留");
            }
            Object tile = call(carrier.base, meta);
            if (tile != null && Boolean.TRUE.equals(call(active, tile))) throw gap("普通控制器仍在活动");
        }
    }
    static final class OperationFacts {
        final SourceFacts source; final Method allowed, setFront;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source;
            allowed = method(source.type, "isFacingValid", source.descriptor.type, boolean.class, ForgeDirection.class);
            setFront = method(source.carrier.carrierType, "setFrontFacing", GregTechMetaFacts.BASE, void.class, ForgeDirection.class);
            method(source.type, "onFacingChange", GregTechMetaFacts.META, void.class);
            method(source.type, "onRemoval", MULTI, void.class);
            method(source.type, "onBlockDestroyed", GregTechMetaFacts.META, void.class);
            method(source.type, "onFirstTick", GregTechMetaFacts.COMMON, void.class, nativeClass(GregTechMetaFacts.TILE, source.type.getClassLoader()));
            method(source.type, "loadNBTData", MULTI, void.class, NBTTagCompound.class);
            // 只核正常六方向的真实域；UNKNOWN不是可安装方向。
            for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS)
                if (!Boolean.valueOf(side.ordinal() >= 2 && side.ordinal() <= 5).equals(call(allowed, source.registry.prototype, side))) throw gap("原生front水平四向域变化");
        }
        void preflight(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue wanted) throws IOException {
            source.checked(wanted); source.require(definition, meta);
            Object value = meta == null ? source.registry.prototype : meta;
            if (!Boolean.TRUE.equals(call(allowed, value, direction(wanted)))) throw gap("原生叶拒绝目标front");
            if (meta != null) { source.idle(meta); source.configuration(meta); }
        }
        void apply(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue wanted) throws IOException {
            preflight(definition, meta, wanted);
            TileEntity tile = source.carrier.live(meta, source.registry.id, definition.baseType, false, "普通front");
            NBTTagCompound before = full(tile); ItemStack[] backing = (ItemStack[]) read(source.backing, meta); ItemStack[] items = backing.clone();
            // Generic可能已经正常设置front；同值只回证，不触发第二次原生回调。
            boolean changed = !wanted.equals(source.configuration(meta));
            if (changed) call(setFront, tile, direction(wanted));
            NBTTagCompound after = full(tile); before.removeTag("mFacing"); after.removeTag("mFacing");
            if (!wanted.equals(source.configuration(meta)) || !before.equals(after) || read(source.backing, meta) != backing
                || source.carrier.live(meta, source.registry.id, definition.baseType, false, "普通front回证") != tile) throw gap("正常front改变所属方位以外的完整载体状态");
            for (int slot = 0; slot < items.length; slot++) if (items[slot] != backing[slot]) throw gap("正常front替换库存实物引用");
            source.idle(meta); if (changed) tile.markDirty();
        }
    }
    static ForgeDirection direction(SemanticValue value) { return ForgeDirection.valueOf(SemanticFields.text(value, "forward").toUpperCase(java.util.Locale.ROOT)); }
    private static Field readonly(Class<?> type, String name, String owner, Class<?> expected) throws ReflectiveOperationException, IOException {
        for (Class<?> cursor = type; cursor != null; cursor = cursor.getSuperclass()) try {
            Field field = cursor.getDeclaredField(name);
            if (!owner.equals(cursor.getName()) || field.getType() != expected || Modifier.isStatic(field.getModifiers())) throw gap("只读字段最近owner或类型变化：" + name);
            field.setAccessible(true); return field;
        } catch (NoSuchFieldException absent) { /* 只沿精确父链寻找最近声明。 */ }
        throw new NoSuchFieldException(name);
    }
    static NBTTagCompound full(TileEntity tile) { NBTTagCompound raw = new NBTTagCompound(); tile.writeToNBT(raw); return raw; }
    static Object meta(TileEntity tile) throws IOException {
        if (tile == null) throw gap("载体缺席");
        try { return tile.getClass().getMethod("getMetaTileEntity").invoke(tile); }
        catch (ReflectiveOperationException failure) { throw new IOException("普通front载体读取失败", ForgeGregTechMachines.cause(failure)); }
    }
    static ForgeBlockContent.HostEncodingGap gap(String problem) { return new ForgeBlockContent.HostEncodingGap("普通front：" + problem); }
}
