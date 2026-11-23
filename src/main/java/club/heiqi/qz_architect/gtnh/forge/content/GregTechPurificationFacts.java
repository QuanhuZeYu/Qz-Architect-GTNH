package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPurificationProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 九个精确原型的只读来源、绑定意图和正常setter分别固定。 */
final class GregTechPurificationFacts {
    static final String PREFIX = "gregtech.common.tileentities.machines.multi.purification.", PLANT = PREFIX + "MTEPurificationPlant", UNIT = PREFIX + "MTEPurificationUnitBase";
    private GregTechPurificationFacts() {}
    static final class Descriptor {
        final int id; final String type, canonical, saveOwner; final boolean plant;
        Descriptor(int id, String leaf, String canonical, String saveOwner) {
            this.id = id; this.type = PREFIX + leaf; this.canonical = canonical; this.saveOwner = PREFIX + saveOwner; plant = id == 9402;
        }
    }
    private static final Descriptor[] TYPES = {
        new Descriptor(9402, "MTEPurificationPlant", "multimachine.purificationplant", "MTEPurificationPlant"),
        new Descriptor(9403, "MTEPurificationUnitClarifier", "multimachine.purificationunitclarifier", "MTEPurificationUnitBase"),
        new Descriptor(9404, "MTEPurificationUnitOzonation", "multimachine.purificationunitozonation", "MTEPurificationUnitBase"),
        new Descriptor(9405, "MTEPurificationUnitFlocculation", "multimachine.purificationunitflocculator", "MTEPurificationUnitFlocculation"),
        new Descriptor(9406, "MTEPurificationUnitPhAdjustment", "multimachine.purificationunitphadjustment", "MTEPurificationUnitPhAdjustment"),
        new Descriptor(9408, "MTEPurificationUnitPlasmaHeater", "multimachine.purificationunitplasmaheater", "MTEPurificationUnitPlasmaHeater"),
        new Descriptor(9409, "MTEPurificationUnitUVTreatment", "multimachine.purificationunituvtreatment", "MTEPurificationUnitUVTreatment"),
        new Descriptor(9412, "MTEPurificationUnitDegasser", "multimachine.purificationunitdegasifier", "MTEPurificationUnitDegasser"),
        new Descriptor(9414, "MTEPurificationUnitBaryonicPerfection", "multimachine.purificationunitextractor", "MTEPurificationUnitBaryonicPerfection")
    };
    static Descriptor descriptor(Object prototype) {
        if (prototype != null) for (Descriptor d : TYPES) if (d.type.equals(prototype.getClass().getName())) return d;
        return null;
    }
    static final class SourceFacts {
        final Descriptor descriptor; final Class<?> type;
        final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final Method save, getter, active, linked;
        final Field backing, controllerSet, controller;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            descriptor = descriptor(prototype); if (descriptor == null) throw gap("未声明的精确原型");
            type = prototype.getClass();
            String parent = descriptor.plant ? "gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase" : UNIT;
            if (!parent.equals(type.getSuperclass().getName())) throw gap("精确父链变化");
            registry = GregTechMetaFacts.registry(prototype, descriptor.type, descriptor.id, descriptor.canonical, "净水配置");
            carrier = GregTechMetaFacts.carrier(type);
            save = method(type, "saveNBTData", descriptor.saveOwner, void.class, NBTTagCompound.class);
            getter = descriptor.plant ? method(type, "isDebugMode", PLANT, boolean.class) : method(type, "getMaxParallel", UNIT, int.class);
            active = method(carrier.carrierType, "isActive", GregTechMetaFacts.BASE, boolean.class);
            linked = descriptor.plant ? method(type, "getLinkedUnits", PLANT, List.class) : null;
            controllerSet = descriptor.plant ? null : flag(type, "controllerSet", UNIT, boolean.class);
            controller = descriptor.plant ? null : flag(type, "controller", UNIT, nativeClass(PLANT, type.getClassLoader()));
            backing = field(type, "mInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
            Method slots = GregTechInventoryAbi.size(type, GregTechMetaFacts.COMMON);
            if (!Integer.valueOf(2).equals(call(slots, prototype))) throw gap("原型不是普通两槽");
            checked(configuration(prototype)); detached(prototype);
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            registry.published("净水配置");
            if (definition == null || definition.prototype() != registry.prototype || definition.id != registry.id) throw gap("固定Definition身份变化");
            Object value = meta == null ? registry.prototype : meta; shape(value);
            if (!registry.canonical.equals(call(registry.name, value))) throw gap("canonical变化");
            carrier.present(value, registry.id, definition.baseType, true, "净水配置");
        }
        void shape(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type) throw gap("精确运行类型变化");
            Object inventory = read(backing, meta);
            if (!(inventory instanceof ItemStack[]) || ((ItemStack[]) inventory).length != 2) throw gap("普通两槽backing变化");
        }
        NBTTagCompound saved(Object meta) throws IOException { shape(meta); NBTTagCompound raw = new NBTTagCompound(); call(save, meta, raw); return raw; }
        SemanticValue source(NBTTagCompound raw) throws IOException {
            if (descriptor.plant) { numeric(raw, "debugMode"); return GregTechPurificationProfile.plant(raw.getBoolean("debugMode")); }
            numeric(raw, "configuredParallel");
            int parallel = raw.hasKey("configuredParallel") ? raw.getInteger("configuredParallel") : 1;
            SemanticValue intent = GregTechPurificationProfile.unbound();
            if (raw.hasKey("controller")) {
                if (!raw.hasKey("controller", 10)) throw gap("controller不是COMPOUND，原根须保留");
                NBTTagCompound coordinates = raw.getCompoundTag("controller");
                for (String axis : new String[] {"x", "y", "z"}) numeric(coordinates, axis);
                intent = GregTechPurificationProfile.bound(coordinates.getInteger("x"), coordinates.getInteger("y"), coordinates.getInteger("z"), ForgeSemanticNbt.project(coordinates));
            }
            // 显式非法parallel仍交付原值，正常域资格由validate/requiredStateProblem独立裁决。
            return GregTechPurificationProfile.unit(parallel, intent);
        }
        SemanticValue configuration(Object meta) throws IOException {
            NBTTagCompound raw = saved(meta); SemanticValue result = source(raw);
            Object actual = call(getter, meta);
            if (descriptor.plant ? !Boolean.valueOf(raw.getBoolean("debugMode")).equals(actual) : !Integer.valueOf(raw.getInteger("configuredParallel")).equals(actual)) throw gap("公开getter与原生保存不符");
            if (!descriptor.plant && raw.hasKey("controller") != Boolean.TRUE.equals(read(controllerSet, meta))) throw gap("主控意图标志与原生保存不符");
            return result;
        }
        SemanticValue checked(SemanticValue value) throws IOException {
            String problem = GregTechPurificationProfile.INSTANCE.validate(value); if (!problem.isEmpty()) throw gap(problem);
            if (descriptor.plant != "plant".equals(SemanticFields.text(value, "kind"))) throw gap("配置kind与精确原型不符");
            if (GregTechPurificationProfile.bound(value)) throw gap("数据棒主控绑定意图已完整保留，当前缺少正常关系恢复合同");
            return value;
        }
        void detached(Object meta) throws IOException {
            shape(meta);
            if (descriptor.plant) {
                Object links = call(linked, meta);
                if (!(links instanceof List) || !((List<?>) links).isEmpty()) throw gap("净水主控仍有关联单元，不能移除、重载或重建");
            } else if (Boolean.TRUE.equals(read(controllerSet, meta)) || read(controller, meta) != null || saved(meta).hasKey("controller"))
                throw gap("净水单元仍持有主控绑定或选定意图，不能原位解绑、重载或重建");
        }
    }
    static final class OperationFacts {
        final SourceFacts source; final Method setter;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source;
            setter = source.descriptor.plant ? method(source.type, "setDebugMode", PLANT, boolean.class, boolean.class)
                : method(source.type, "setMaxParallel", UNIT, void.class, int.class);
            method(source.type, "loadNBTData", source.descriptor.saveOwner, void.class, NBTTagCompound.class);
        }
        void preflight(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue wanted, EntityPlayer actor) throws IOException {
            source.checked(wanted); source.require(definition, meta);
            if (meta == null) { GregTechActors.require(actor == null ? null : actor.worldObj, actor); return; }
            // 不允许局部单格配置借共同重载清除关联关系；只读capture不经过此门禁。
            source.detached(meta);
            if (wanted.equals(source.configuration(meta))) return;
            TileEntity tile = source.carrier.live(meta, source.registry.id, definition.baseType, false, "净水配置");
            GregTechActors.require(tile.getWorldObj(), actor);
            if (source.descriptor.plant && Boolean.TRUE.equals(call(source.active, tile))) throw gap("净水主控GUI活动门禁禁止切换debug");
        }
        void apply(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue wanted, EntityPlayer actor) throws IOException {
            preflight(definition, meta, wanted, actor); if (wanted.equals(source.configuration(meta))) return;
            TileEntity tile = source.carrier.live(meta, source.registry.id, definition.baseType, false, "净水配置");
            NBTTagCompound before = full(tile); ItemStack[] backing = (ItemStack[]) read(source.backing, meta); ItemStack[] items = backing.clone();
            boolean sneaking = actor.isSneaking(); float yaw = actor.rotationYaw, pitch = actor.rotationPitch;
            if (source.descriptor.plant) call(setter, meta, SemanticFields.flag(wanted, "debug"));
            else call(setter, meta, (int) SemanticFields.get(wanted, "parallel").bits());
            NBTTagCompound after = full(tile); String key = source.descriptor.plant ? "debugMode" : "configuredParallel";
            before.removeTag(key); after.removeTag(key);
            if (!wanted.equals(source.configuration(meta)) || !before.equals(after) || read(source.backing, meta) != backing
                || source.carrier.live(meta, source.registry.id, definition.baseType, false, "净水回证") != tile
                || actor.isSneaking() != sneaking || Float.compare(yaw, actor.rotationYaw) != 0 || Float.compare(pitch, actor.rotationPitch) != 0)
                throw gap("正常setter改变所属配置以外的载体、持久状态或玩家姿态");
            for (int slot = 0; slot < items.length; slot++) if (items[slot] != backing[slot]) throw gap("正常setter替换库存实物引用");
            ((IInventory) meta).markDirty();
        }
    }
    static Field flag(Class<?> type, String name, String owner, Class<?> value) throws ReflectiveOperationException, IOException {
        for (Class<?> cursor = type; cursor != null; cursor = cursor.getSuperclass()) try {
            Field field = cursor.getDeclaredField(name);
            if (!owner.equals(cursor.getName()) || field.getType() != value || Modifier.isStatic(field.getModifiers())) throw gap("只读字段最近owner或类型变化：" + name);
            field.setAccessible(true); return field;
        } catch (NoSuchFieldException absent) { /* 只沿精确父链寻找最近声明。 */ }
        throw new NoSuchFieldException(name);
    }
    static void numeric(NBTTagCompound raw, String key) throws IOException { if (raw.hasKey(key) && !raw.hasKey(key, 99)) throw gap(key + "不是原生数值类型，原根须保留"); }
    static NBTTagCompound full(TileEntity tile) { NBTTagCompound raw = new NBTTagCompound(); tile.writeToNBT(raw); return raw; }
    static Object meta(TileEntity tile) throws IOException {
        if (tile == null) throw gap("载体缺席");
        try { return tile.getClass().getMethod("getMetaTileEntity").invoke(tile); }
        catch (ReflectiveOperationException failure) { throw new IOException("净水载体读取失败", ForgeGregTechMachines.cause(failure)); }
    }
    static ForgeBlockContent.HostEncodingGap gap(String problem) { return new ForgeBlockContent.HostEncodingGap("净水：" + problem); }
}
