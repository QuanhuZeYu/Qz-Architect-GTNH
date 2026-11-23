package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechOreFactoryProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 两精确叶共享语义，来源解释与正常配置操作分别冻结。 */
final class GregTechOreFactoryFacts {
    static final String PREFIX = "gregtech.common.tileentities.machines.multi.", MULTI = "gregtech.api.metatileentity.implementations.MTEMultiBlockBase";
    static final class Descriptor {
        final String type, modeRoot, stoneRoot, modeField, stoneField, middleField; final int id; final boolean modern;
        Descriptor(int id, boolean modern) {
            this.id = id; this.modern = modern; type = PREFIX + (modern ? "MTEIntegratedOreFactory" : "MTEIntegratedOreFactoryLegacy");
            modeRoot = modern ? "mode" : "ssMode"; stoneRoot = modern ? "doesVoidStone" : "ssStone";
            modeField = modern ? "mode" : "sMode"; stoneField = modern ? "doesVoidStone" : "sVoidStone"; middleField = modern ? "midProduct" : "sMidProduct";
        }
    }
    static final Descriptor LEGACY = new Descriptor(1132, false), MODERN = new Descriptor(15564, true);
    private GregTechOreFactoryFacts() {}
    static Descriptor descriptor(Object prototype) { if (prototype == null) return null; String type = prototype.getClass().getName(); return LEGACY.type.equals(type) ? LEGACY : MODERN.type.equals(type) ? MODERN : null; }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap("集成矿厂：" + message); }
    static int mode(SemanticValue value) { return (int) SemanticFields.get(value, "mode").bits(); }
    static boolean stone(SemanticValue value) { return SemanticFields.get(value, "void_stone").bits() != 0; }
    static final class SourceFacts {
        final Descriptor descriptor; final Class<?> type; final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final Method save, slots, capacity, getter; final Field mode, stone, middle, output, inventory, runtimeParallel;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            descriptor = descriptor(prototype); if (descriptor == null) throw gap("未声明精确叶"); type = prototype.getClass();
            if (!"gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase".equals(type.getSuperclass().getName())) throw gap("直接父链变化");
            registry = GregTechMetaFacts.registry(prototype, descriptor.type, descriptor.id, "multimachine.oreprocessor", "集成矿厂"); carrier = GregTechMetaFacts.carrier(type);
            save = method(type, "saveNBTData", descriptor.type, void.class, NBTTagCompound.class); slots = GregTechInventoryAbi.size(type, GregTechMetaFacts.COMMON);
            capacity = method(type, "maxEUStore", GregTechMetaFacts.META, long.class);
            getter = descriptor.modern ? method(type, "getMachineMode", descriptor.type, int.class) : null;
            Class<?> modeType = descriptor.modern ? Class.forName(descriptor.type + "$ProcessingMode", false, type.getClassLoader()) : int.class;
            mode = privateField(type, descriptor.modeField, modeType); stone = privateField(type, descriptor.stoneField, boolean.class); middle = privateField(type, descriptor.middleField, ItemStack[].class);
            output = publicField(Class.forName(MULTI, false, type.getClassLoader()), "mOutputItems", ItemStack[].class, false);
            inventory = publicField(Class.forName(GregTechMetaFacts.COMMON, false, type.getClassLoader()), "mInventory", ItemStack[].class, true);
            runtimeParallel = protectedInt(Class.forName(MULTI, false, type.getClassLoader()), "maxParallel");
            if (descriptor.modern) {
                Object[] values = modeType.getEnumConstants(); String[] expected = {"MAC_WASH_THERMAL_MAC", "MAC_WASH_MAC_CENTRI", "MAC_MAC_CENTRI", "MAC_WASH_SIFT", "MAC_CHEM_MAC_CENTRI", "MAC_CHEM_THERMAL_MAC", "FORGE_FORGE_SIMPLEWASH"};
                if (values == null || values.length != expected.length) throw gap("七模式枚举形状变化");
                for (int i = 0; i < expected.length; i++) if (!expected[i].equals(((Enum<?>) values[i]).name())) throw gap("七模式枚举顺序变化");
            }
            configuration(prototype);
        }
        void shape(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type || !Integer.valueOf(2).equals(call(slots, meta)) || !Long.valueOf(0L).equals(call(capacity, meta))) throw gap("运行类、普通两槽或Meta零能源容量变化");
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            registry.published("集成矿厂"); if (definition == null || definition.prototype() != registry.prototype || definition.id != registry.id) throw gap("固定原型身份变化");
            Object actual = meta == null ? registry.prototype : meta; shape(actual);
            if (!registry.canonical.equals(call(registry.name, actual))) throw gap("canonical变化"); carrier.present(actual, registry.id, definition.baseType, true, "集成矿厂");
        }
        SemanticValue checked(SemanticValue value) throws IOException { String error = GregTechOreFactoryProfile.INSTANCE.validate(value); if (!error.isEmpty()) throw gap(error); return value; }
        SemanticValue source(NBTTagCompound raw) throws IOException {
            if (raw == null) throw gap("来源NBT缺席");
            for (String root : new String[] {descriptor.modeRoot, descriptor.stoneRoot}) if (raw.hasKey(root) && !raw.hasKey(root, 99)) throw gap(root + "不是原生可读取数值根");
            int mode = raw.getInteger(descriptor.modeRoot); if (descriptor.modern && (mode < 0 || mode > 6)) mode = 0;
            return checked(GregTechOreFactoryProfile.values(mode, raw.getBoolean(descriptor.stoneRoot)));
        }
        SemanticValue configuration(Object meta) throws IOException {
            shape(meta); NBTTagCompound raw = new NBTTagCompound(); call(save, meta, raw); SemanticValue value = source(raw);
            Object stored = read(mode, meta); int actual = descriptor.modern && stored instanceof Enum<?> ? ((Enum<?>) stored).ordinal() : descriptor.modern ? -1 : (Integer) stored;
            if (actual != mode(value) || stone(value) != (Boolean) read(stone, meta) || getter != null && !Integer.valueOf(actual).equals(call(getter, meta))) throw gap("保存配置与只读字段/正常getter不符"); return value;
        }
        void target(SemanticValue value, SemanticValue state) throws IOException {
            checked(value); NBTTagCompound evidence = new NBTTagCompound(); SemanticValue props = SemanticFields.get(state, "properties");
            for (String root : new String[] {descriptor.modeRoot, descriptor.stoneRoot}) {
                SemanticValue raw = SemanticFields.get(props, root);
                if (raw != null) evidence.setTag(root, ForgeSemanticNbt.compound(SemanticValue.properties(SemanticValue.property(root, raw))).getTag(root));
            }
            // 保留原typed值，比较的是该精确叶原生load后的配置意义；新版越界归0，旧版保持gap。
            if (!value.equals(source(evidence))) throw gap("目标配置与保留来源原根的原生load意义不符");
        }
        void pending(Object meta) throws IOException {
            shape(meta); ItemStack[] mid = (ItemStack[]) read(middle, meta), outputs = (ItemStack[]) read(output, meta);
            if (mid == null || mid == outputs) return;
            for (ItemStack item : mid) if (item != null) throw gap("孤立中间实物未交共同pending输出，保留现场不清空");
        }
    }
    /** 现代并行是本次加工写的运行批量，不按原型零值当结构容量。 */
    static final class IndependentParallelFacts {
        final Descriptor descriptor; final Method maximum; final Field runtime;
        IndependentParallelFacts(Class<?> type) throws ReflectiveOperationException, IOException {
            descriptor = LEGACY.type.equals(type.getName()) ? LEGACY : MODERN.type.equals(type.getName()) ? MODERN : null;
            if (descriptor == null) throw gap("并行不是精确矿厂叶"); maximum = method(type, "getMaxParallelRecipes", descriptor.modern ? descriptor.type : MULTI, int.class);
            runtime = protectedInt(Class.forName(MULTI, false, type.getClassLoader()), "maxParallel");
        }
        int maximum(Object meta) throws IOException {
            if (!descriptor.type.equals(meta.getClass().getName())) throw gap("并行运行类变化");
            int expected = descriptor.modern ? (Integer) read(runtime, meta) : 1;
            if (expected < 0 || !Integer.valueOf(expected).equals(call(maximum, meta))) throw gap("运行批量并行独立回证不符"); return expected;
        }
    }
    static final class OperationFacts {
        final SourceFacts source; final Method screw, owner, setter, privateAccess;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; screw = method(source.type, "onScrewdriverRightClick", source.descriptor.type, void.class, ForgeDirection.class, EntityPlayer.class, float.class, float.class, float.class, ItemStack.class);
            owner = method(source.carrier.carrierType, "getOwnerUuid", GregTechMetaFacts.BASE, java.util.UUID.class);
            privateAccess = method(source.carrier.carrierType, "privateAccess", GregTechMetaFacts.BASE, boolean.class);
            setter = source.descriptor.modern ? method(source.type, "setMachineMode", source.descriptor.type, void.class, int.class) : null;
            method(source.type, "loadNBTData", source.descriptor.type, void.class, NBTTagCompound.class);
        }
        TileEntity live(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { source.require(definition, meta); return source.carrier.live(meta, source.registry.id, definition.baseType, false, "集成矿厂配置"); }
        void actor(ForgeGregTechMachines.Definition definition, Object meta, EntityPlayer actor) throws IOException {
            if (meta == null) { GregTechActors.require(actor == null ? null : actor.worldObj, actor); return; }
            TileEntity tile = live(definition, meta); GregTechActors.require(tile.getWorldObj(), actor);
            if ((Boolean) call(privateAccess, tile) && !actor.getUniqueID().equals(call(owner, tile))
                || !tile.getWorldObj().canMineBlock(actor, tile.xCoord, tile.yCoord, tile.zCoord)
                || !actor.canPlayerEdit(tile.xCoord, tile.yCoord, tile.zCoord, 1, actor.getHeldItem())) throw gap("配置需要满足原生私有访问规则及目标编辑权限");
        }
        void preflight(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue wanted, EntityPlayer actor) throws IOException {
            source.checked(wanted); if (meta == null || !wanted.equals(source.configuration(meta))) actor(definition, meta, actor);
        }
        void apply(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue wanted, EntityPlayer actor) throws IOException {
            preflight(definition, meta, wanted, actor); SemanticValue current = source.configuration(meta); if (wanted.equals(current)) return;
            TileEntity tile = live(definition, meta); Preserved preserved = new Preserved(source, meta); boolean sneak = actor.isSneaking(); float yaw = actor.rotationYaw, pitch = actor.rotationPitch;
            try {
                if (mode(current) != mode(wanted)) {
                    if (setter != null) { NBTTagCompound expected = full(tile); expected.setInteger(source.descriptor.modeRoot, mode(wanted)); call(setter, meta, mode(wanted)); verify(tile, meta, expected, preserved); }
                    else for (int step = 0; mode(source.configuration(meta)) != mode(wanted) && step < 7; step++) tool(definition, meta, actor, false, preserved);
                }
                if (stone(source.configuration(meta)) != stone(wanted)) tool(definition, meta, actor, true, preserved);
                if (!wanted.equals(source.configuration(meta))) throw gap("正常配置目标回证不符");
                if (actor.rotationYaw != yaw || actor.rotationPitch != pitch) throw gap("正常配置改变玩家朝向");
            } finally { actor.setSneaking(sneak); }
        }
        void tool(ForgeGregTechMachines.Definition definition, Object meta, EntityPlayer actor, boolean sneak, Preserved preserved) throws IOException {
            actor(definition, meta, actor); TileEntity tile = live(definition, meta); SemanticValue before = source.configuration(meta); NBTTagCompound expected = full(tile);
            if (sneak) expected.setBoolean(source.descriptor.stoneRoot, !stone(before)); else expected.setInteger(source.descriptor.modeRoot, (mode(before) + 1) % 7);
            actor.setSneaking(sneak); call(screw, meta, ForgeDirection.UP, actor, 0.5F, 0.5F, 0.5F, null); verify(tile, meta, expected, preserved);
        }
        void verify(TileEntity tile, Object meta, NBTTagCompound expected, Preserved preserved) throws IOException { preserved.verify(); source.configuration(meta); if (!expected.equals(full(tile))) throw gap("正常工具或setter改变规定两配置以外的完整NBT"); }
    }
    static final class Preserved {
        final SourceFacts source; final Object meta; final Object[] arrays; final Object[][] items;
        Preserved(SourceFacts source, Object meta) throws IOException { this.source = source; this.meta = meta; arrays = new Object[] {read(source.inventory, meta), read(source.middle, meta), read(source.output, meta)}; items = new Object[arrays.length][]; for (int i = 0; i < arrays.length; i++) items[i] = arrays[i] == null ? null : ((ItemStack[]) arrays[i]).clone(); }
        void verify() throws IOException {
            Field[] fields = {source.inventory, source.middle, source.output};
            for (int i = 0; i < fields.length; i++) {
                if (read(fields[i], meta) != arrays[i]) throw gap("配置替换普通库存或中间输出数组引用");
                if (arrays[i] != null) { ItemStack[] current = (ItemStack[]) arrays[i]; if (current.length != items[i].length) throw gap("配置改变数组布局"); for (int j = 0; j < current.length; j++) if (current[j] != items[i][j]) throw gap("配置替换实物引用"); }
            }
        }
    }
    static NBTTagCompound full(TileEntity tile) { NBTTagCompound raw = new NBTTagCompound(); tile.writeToNBT(raw); return raw; }
    private static Field privateField(Class<?> owner, String name, Class<?> type) throws ReflectiveOperationException, IOException { return checkedField(owner, name, type, Modifier.PRIVATE, false); }
    private static Field publicField(Class<?> owner, String name, Class<?> type, boolean immutable) throws ReflectiveOperationException, IOException { return checkedField(owner, name, type, Modifier.PUBLIC, immutable); }
    private static Field protectedInt(Class<?> owner, String name) throws ReflectiveOperationException, IOException { return checkedField(owner, name, int.class, Modifier.PROTECTED, false); }
    private static Field checkedField(Class<?> owner, String name, Class<?> type, int visibility, boolean immutable) throws ReflectiveOperationException, IOException {
        Field field = owner.getDeclaredField(name); int flags = field.getModifiers();
        if (field.getType() != type || (flags & (Modifier.PRIVATE | Modifier.PUBLIC | Modifier.PROTECTED)) != visibility || Modifier.isStatic(flags) || Modifier.isFinal(flags) != immutable) throw gap("只读字段形状变化：" + name); field.setAccessible(true); return field;
    }
}
