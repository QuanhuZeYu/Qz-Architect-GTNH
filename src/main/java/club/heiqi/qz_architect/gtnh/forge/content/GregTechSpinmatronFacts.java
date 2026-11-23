package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechSpinmatronProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechSpinmatronResources;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 公开GUI配置、正常工具与八槽实物资源分开固定；绝不调用加工/结构探测或有副作用的并行getter。 */
final class GregTechSpinmatronFacts {
    static final String TYPE = "gregtech.common.tileentities.machines.multi.MTESpinmatron";
    static final String HOLDER = "com.cleanroommc.modularui.utils.item.LimitingItemStackHandler", HANDLER = "com.cleanroommc.modularui.utils.item.ItemStackHandler";
    private GregTechSpinmatronFacts() {}
    static boolean matches(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap("Spinmatron：" + message); }
    static double mode(SemanticValue value) { return Double.longBitsToDouble(SemanticFields.get(value, "multiMode").bits()); }
    static boolean flag(SemanticValue value, String key) { return SemanticFields.get(value, key).bits() != 0; }
    static NBTTagCompound emptyHolder() { NBTTagCompound raw = new NBTTagCompound(); raw.setInteger("Size", 8); raw.setTag("Items", new NBTTagList()); return raw; }
    static SemanticValue resource(NBTTagCompound raw) throws IOException {
        if (raw == null) throw gap("来源NBT缺席"); NBTTagCompound evidence = new NBTTagCompound();
        if (raw.hasKey("inventory")) evidence.setTag("inventory", raw.getTag("inventory").copy());
        return GregTechSpinmatronResources.resources(ForgeSemanticNbt.project(evidence));
    }
    static void requireEmptySource(NBTTagCompound raw) throws IOException {
        if (raw == null || !raw.hasKey("inventory", 10)) throw gap("独立转子inventory缺席或非compound，完整来源保留");
        NBTTagCompound inventory = raw.getCompoundTag("inventory");
        if (inventory.func_150296_c().size() != 2 || !inventory.hasKey("Size", 3) || inventory.getInteger("Size") != 8 || !inventory.hasKey("Items", 9)) throw gap("独立转子容器不是原生八槽完整形状");
        NBTTagList items = (NBTTagList) inventory.getTag("Items");
        if (items.tagCount() != 0) throw gap("独立转子有已付实物或残留条目，完整typed资源保留，尚无供给恢复能力");
    }
    static final class SourceFacts {
        final Class<?> type, handlerType; final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final Method save, ordinarySlots, capacity, serialize, holderSlots, stack, slotLimit;
        final Field mode, fluid, animation, holder, backing, ordinaryInventory, tier;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            if (!matches(prototype)) throw gap("不是精确叶"); type = prototype.getClass();
            if (!"gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase".equals(type.getSuperclass().getName())) throw gap("直接父链变化");
            registry = GregTechMetaFacts.registry(prototype, TYPE, 1033, "multimachine.spinmatron", "Spinmatron"); carrier = GregTechMetaFacts.carrier(type);
            save = method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class); ordinarySlots = GregTechInventoryAbi.size(type, GregTechMetaFacts.COMMON);
            capacity = method(type, "maxEUStore", "gregtech.api.metatileentity.MetaTileEntity", long.class);
            mode = publicField(type, "mode", double.class, false); fluid = publicField(type, "tier2Fluid", boolean.class, false);
            animation = privateField(type, "staticAnimations", boolean.class); tier = privateField(type, "tier", int.class);
            handlerType = Class.forName(HOLDER, false, type.getClassLoader()); holder = publicField(type, "turbineHolder", handlerType, true);
            if (!HANDLER.equals(handlerType.getSuperclass().getName())) throw gap("转子容器父类变化");
            serialize = method(handlerType, "serializeNBT", HANDLER, NBTTagCompound.class); holderSlots = method(handlerType, "getSlots", HANDLER, int.class);
            stack = method(handlerType, "getStackInSlot", HANDLER, ItemStack.class, int.class); slotLimit = method(handlerType, "getSlotLimit", HOLDER, int.class, int.class);
            backing = declaredField(handlerType.getSuperclass(), "stacks", List.class, Modifier.PROTECTED);
            ordinaryInventory = publicField(Class.forName(GregTechMetaFacts.COMMON, false, type.getClassLoader()), "mInventory", ItemStack[].class, true);
            shape(prototype);
            if (!GregTechSpinmatronProfile.values(1D, false, false).equals(configuration(prototype))) throw gap("原生构造GUI默认值变化");
        }
        void shape(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type || !Integer.valueOf(2).equals(call(ordinarySlots, meta)) || !Long.valueOf(0L).equals(call(capacity, meta))) throw gap("精确叶、普通两槽或Meta零能源容量变化");
            Object inventory = read(holder, meta);
            if (inventory == null || inventory.getClass() != handlerType || !Integer.valueOf(8).equals(call(holderSlots, inventory))) throw gap("独立转子容器不是精确八槽");
            for (int i = 0; i < 8; i++) if (!Integer.valueOf(1).equals(call(slotLimit, inventory, i))) throw gap("转子槽限额变化");
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            registry.published("Spinmatron"); if (definition == null || definition.prototype() != registry.prototype || definition.id != registry.id) throw gap("固定原型变化");
            Object actual = meta == null ? registry.prototype : meta; shape(actual);
            if (!registry.canonical.equals(call(registry.name, actual))) throw gap("canonical变化");
            carrier.present(actual, registry.id, definition.baseType, true, "Spinmatron");
        }
        SemanticValue checked(SemanticValue value) throws IOException { String error = GregTechSpinmatronProfile.INSTANCE.validate(value); if (!error.isEmpty()) throw gap(error); return value; }
        SemanticValue source(NBTTagCompound raw) throws IOException {
            for (String root : new String[] {"multiMode", "tier2FluidOn", "turbineAnimationsStatic"}) if (raw.hasKey(root) && !raw.hasKey(root, 99)) throw gap(root + "不是数值原根");
            return checked(GregTechSpinmatronProfile.values(raw.getDouble("multiMode"), raw.getBoolean("tier2FluidOn"), raw.getBoolean("turbineAnimationsStatic")));
        }
        SemanticValue configuration(Object meta) throws IOException {
            shape(meta); NBTTagCompound raw = new NBTTagCompound(); call(save, meta, raw); SemanticValue value = source(raw);
            if (Double.doubleToRawLongBits(mode(value)) != Double.doubleToRawLongBits((Double) read(mode, meta)) || flag(value, "tier2FluidOn") != (Boolean) read(fluid, meta) || flag(value, "turbineAnimationsStatic") != (Boolean) read(animation, meta)) throw gap("保存配置与公开/私有只读字段不符");
            return value;
        }
        NBTTagCompound snapshot(Object meta) throws IOException {
            shape(meta); NBTTagCompound raw = new NBTTagCompound(); call(save, meta, raw);
            if (!raw.hasKey("inventory", 10) || !raw.getCompoundTag("inventory").equals(call(serialize, read(holder, meta)))) throw gap("独立转子保存与正常serialize不符"); return raw;
        }
        void requireZeroLive(Object meta) throws IOException {
            requireEmptySource(snapshot(meta)); Object inventory = read(holder, meta);
            for (int i = 0; i < 8; i++) if (call(stack, inventory, i) != null) throw gap("独立转子现场有实物，不能清空");
        }
        void requireTarget(SemanticValue state) throws IOException {
            SemanticValue resources = SemanticFields.get(SemanticFields.get(state, "resources"), GregTechSpinmatronResources.ROTORS);
            if (resources == null) throw gap("目标缺少独立转子资源"); NBTTagCompound raw = ForgeSemanticNbt.compound(resources);
            if (!resources.equals(ForgeSemanticNbt.project(raw)) || raw.func_150296_c().size() != 1) throw gap("目标独立转子typed资源不能完整往返"); requireEmptySource(raw);
            SemanticValue source = SemanticFields.get(SemanticFields.get(state, "properties"), "inventory"); if (source == null) throw gap("目标缺独立转子原证据");
            requireEmptySource(ForgeSemanticNbt.compound(SemanticValue.properties(SemanticValue.property("inventory", source))));
        }
    }
    /** 只在全八槽空态独立得出并行1；native getter会写RP，固定ABI但不调用。 */
    static final class IndependentParallelFacts {
        final SourceFacts source;
        IndependentParallelFacts(SourceFacts source) throws ReflectiveOperationException, IOException { this.source = source; method(source.type, "getMaxParallelRecipes", TYPE, int.class); method(source.type, "getRP", TYPE, int.class); }
        int maximum(Object meta) throws IOException {
            source.requireZeroLive(meta); int tier = (Integer) read(source.tier, meta); if (tier < 0 || tier > 4) throw gap("结构tier不在原生0..4域");
            source.configuration(meta); return 1;
        }
    }
    static final class ResourceOperations {
        final SourceFacts source;
        ResourceOperations(SourceFacts source) throws ReflectiveOperationException, IOException { this.source = source; method(source.type, "loadNBTData", TYPE, void.class, NBTTagCompound.class); source.requireZeroLive(source.registry.prototype); }
        void requireZero(Object meta) throws IOException { source.requireZeroLive(meta); }
    }
    static final class PreservedInventory {
        final SourceFacts source; final Object meta, holder, backing, ordinary; final Object[] holderItems, ordinaryItems;
        PreservedInventory(SourceFacts source, Object meta) throws IOException {
            this.source = source; this.meta = meta; holder = read(source.holder, meta); backing = read(source.backing, holder); ordinary = read(source.ordinaryInventory, meta);
            holderItems = ((List<?>) backing).toArray(); ordinaryItems = ((ItemStack[]) ordinary).clone();
        }
        void verify() throws IOException {
            if (read(source.holder, meta) != holder || read(source.backing, holder) != backing || read(source.ordinaryInventory, meta) != ordinary) throw gap("配置改变库存容器引用");
            List<?> current = (List<?>) backing; if (current.size() != holderItems.length) throw gap("配置改变转子槽布局");
            for (int i = 0; i < holderItems.length; i++) if (current.get(i) != holderItems[i]) throw gap("配置替换转子ItemStack引用");
            ItemStack[] items = (ItemStack[]) ordinary; if (items.length != ordinaryItems.length) throw gap("配置改变普通库存布局");
            for (int i = 0; i < items.length; i++) if (items[i] != ordinaryItems[i]) throw gap("配置替换普通库存ItemStack引用");
        }
    }
    static final class OperationFacts {
        static final String HATCH = "gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.MTEHatchTurbine";
        final SourceFacts source; final Method screw, owner, validHatches, hatchBase, privateAccess; final Field hatches, hatchAnimation, hatchInventory;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; screw = method(source.type, "onScrewdriverRightClick", TYPE, void.class, ForgeDirection.class, EntityPlayer.class, float.class, float.class, float.class, ItemStack.class);
            owner = method(source.carrier.carrierType, "getOwnerUuid", GregTechMetaFacts.BASE, java.util.UUID.class);
            privateAccess = method(source.carrier.carrierType, "privateAccess", GregTechMetaFacts.BASE, boolean.class);
            hatches = publicField(source.type, "turbineRotorHatchList", ArrayList.class, false);
            Class<?> hatch = Class.forName(HATCH, false, source.type.getClassLoader()); hatchAnimation = publicField(hatch, "mUsingAnimation", boolean.class, false);
            hatchBase = method(hatch, "getBaseMetaTileEntity", "gregtech.api.metatileentity.MetaTileEntity", Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity", false, source.type.getClassLoader()));
            hatchInventory = source.ordinaryInventory;
            Class<?> utility = Class.forName("gregtech.api.util.GTUtility", false, source.type.getClassLoader()); Class<?> valid = Class.forName("gregtech.api.util.ValidMTEList", false, source.type.getClassLoader());
            validHatches = staticMethod(utility, "validMTEList", utility.getName(), valid, Collection.class);
        }
        TileEntity live(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { source.require(definition, meta); return source.carrier.live(meta, source.registry.id, definition.baseType, false, "Spinmatron配置"); }
        void actor(ForgeGregTechMachines.Definition definition, Object meta, EntityPlayer actor) throws IOException {
            if (meta == null) { GregTechActors.require(actor == null ? null : actor.worldObj, actor); return; }
            TileEntity tile = live(definition, meta); GregTechActors.require(tile.getWorldObj(), actor); if (Boolean.TRUE.equals(call(privateAccess, tile)) && !actor.getUniqueID().equals(call(owner, tile))) throw gap("操作者不是当前所有者");
        }
        void preflight(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue wanted, EntityPlayer actor) throws IOException {
            source.checked(wanted);
            if (meta == null) { actor(definition, null, actor); return; }
            SemanticValue current = source.configuration(meta);
            if (!wanted.equals(current)) {
                actor(definition, meta, actor); new PreservedInventory(source, meta);
                if (flag(wanted, "turbineAnimationsStatic") != flag(current, "turbineAnimationsStatic")) observeHatches(meta, flag(wanted, "turbineAnimationsStatic"));
            }
        }
        void apply(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue wanted, EntityPlayer actor) throws IOException {
            preflight(definition, meta, wanted, actor); SemanticValue current = source.configuration(meta); if (wanted.equals(current)) return;
            TileEntity tile = live(definition, meta); PreservedInventory inventory = new PreservedInventory(source, meta); NBTTagCompound expected = full(tile);
            boolean oldSneak = actor.isSneaking(); float yaw = actor.rotationYaw, pitch = actor.rotationPitch;
            try {
                // 与生产GUI C2S setter相同的精确public非final配置数据ABI；私有缓存不写。
                if (Double.doubleToRawLongBits(mode(wanted)) != Double.doubleToRawLongBits(mode(current))) set(source.mode, meta, mode(wanted));
                if (flag(wanted, "tier2FluidOn") != flag(current, "tier2FluidOn")) set(source.fluid, meta, flag(wanted, "tier2FluidOn"));
                expected.setDouble("multiMode", mode(wanted)); expected.setBoolean("tier2FluidOn", flag(wanted, "tier2FluidOn"));
                if (flag(wanted, "turbineAnimationsStatic") != flag(current, "turbineAnimationsStatic")) {
                    List<HatchObservation> observations = observeHatches(meta, flag(wanted, "turbineAnimationsStatic"));
                    Object beforeList = read(hatches, meta); Object[] beforeRefs = ((List<?>) beforeList).toArray();
                    actor.setSneaking(false); call(screw, meta, ForgeDirection.UP, actor, 0.5F, 0.5F, 0.5F, null);
                    if (read(hatches, meta) != beforeList || !sameReferences(beforeRefs, ((List<?>) beforeList).toArray())) throw gap("正常动画工具改变外部转子舱列表引用");
                    for (HatchObservation observation : observations) observation.verify();
                    expected.setBoolean("turbineAnimationsStatic", flag(wanted, "turbineAnimationsStatic"));
                }
                inventory.verify(); if (!wanted.equals(source.configuration(meta)) || !expected.equals(full(tile))) throw gap("正常配置改变目标三字段以外的完整NBT");
                if (actor.rotationYaw != yaw || actor.rotationPitch != pitch) throw gap("配置改变玩家朝向");
            } finally { actor.setSneaking(oldSneak); }
        }
        List<HatchObservation> observeHatches(Object meta, boolean animation) throws IOException {
            Object values = read(hatches, meta); if (!(values instanceof Collection)) throw gap("转子舱列表缺席"); List<HatchObservation> result = new ArrayList<>();
            for (Object hatch : (Iterable<?>) call(validHatches, null, values)) {
                if (hatch == null || !HATCH.equals(hatch.getClass().getName())) throw gap("有效转子舱不是精确公开叶");
                Object tile = call(hatchBase, hatch); if (!(tile instanceof TileEntity)) throw gap("有效转子舱载体缺席");
                result.add(new HatchObservation(hatch, (TileEntity) tile, animation));
            }
            return result;
        }
        final class HatchObservation {
            final Object hatch, inventory; final Object[] items; final TileEntity tile; final NBTTagCompound expected; final boolean animation;
            HatchObservation(Object hatch, TileEntity tile, boolean animation) throws IOException { this.hatch = hatch; this.tile = tile; this.animation = animation; inventory = read(hatchInventory, hatch); items = ((ItemStack[]) inventory).clone(); expected = full(tile); expected.setBoolean("mUsingAnimation", animation); }
            void verify() throws IOException {
                if (call(hatchBase, hatch) != tile || read(hatchInventory, hatch) != inventory || !sameReferences(items, ((ItemStack[]) inventory)) || !Boolean.valueOf(animation).equals(read(hatchAnimation, hatch)) || !expected.equals(full(tile))) throw gap("正常外部转子舱动画改变资源、载体或其他NBT");
            }
        }
    }
    static boolean sameReferences(Object[] first, Object[] second) { if (first.length != second.length) return false; for (int i = 0; i < first.length; i++) if (first[i] != second[i]) return false; return true; }
    static NBTTagCompound full(TileEntity tile) { NBTTagCompound raw = new NBTTagCompound(); tile.writeToNBT(raw); return raw; }
    private static Field publicField(Class<?> owner, String name, Class<?> type, boolean immutable) throws ReflectiveOperationException, IOException {
        Field field = owner.getDeclaredField(name); int flags = field.getModifiers();
        if (field.getDeclaringClass() != owner || field.getType() != type || !Modifier.isPublic(flags) || Modifier.isStatic(flags) || Modifier.isFinal(flags) != immutable) throw gap("公开字段ABI变化：" + name); return field;
    }
    private static Field privateField(Class<?> owner, String name, Class<?> type) throws ReflectiveOperationException, IOException { return declaredField(owner, name, type, Modifier.PRIVATE); }
    private static Field declaredField(Class<?> owner, String name, Class<?> type, int visibility) throws ReflectiveOperationException, IOException {
        Field field = owner.getDeclaredField(name); int flags = field.getModifiers();
        if (field.getType() != type || (flags & (Modifier.PUBLIC | Modifier.PROTECTED | Modifier.PRIVATE)) != visibility || Modifier.isStatic(flags) || Modifier.isFinal(flags)) throw gap("只读字段ABI变化：" + name);
        field.setAccessible(true); return field;
    }
    private static void set(Field field, Object target, Object value) throws IOException { try { field.set(target, value); } catch (IllegalAccessException failure) { throw new IOException("Spinmatron公开配置ABI不可写", failure); } }
}
