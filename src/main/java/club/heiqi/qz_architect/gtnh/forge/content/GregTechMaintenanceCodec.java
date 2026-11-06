package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAlignmentProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMaintenanceProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 维护四成品的来源认识与正常操作分别冻结；维修bool、vis和活动态不参与资格判定。 */
final class GregTechMaintenanceCodec {
    static final String MAINTENANCE = "gregtech.api.metatileentity.implementations.MTEHatchMaintenance",
        MAGIC = "gregtech.api.metatileentity.implementations.MTEMagicalMaintenanceHatch",
        CREATIVE = "tectech.thing.metaTileEntity.hatch.MTEHatchCreativeMaintenance",
        HATCH = "gregtech.api.metatileentity.implementations.MTEHatch", TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank",
        TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock", META = "gregtech.api.metatileentity.MetaTileEntity",
        COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity", BASE = "gregtech.api.metatileentity.BaseMetaTileEntity",
        TILE = "gregtech.api.interfaces.tileentity.IGregTechTileEntity", MTE = "gregtech.api.interfaces.metatileentity.IMetaTileEntity",
        ALIGNMENT = "com.gtnewhorizon.structurelib.alignment.IAlignment", LIMITS = "com.gtnewhorizon.structurelib.alignment.IAlignmentLimits",
        EXTENDED = "com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing";
    private static final GregTechAlignmentProfile ALIGNMENT_PROFILE = new GregTechAlignmentProfile();
    private GregTechMaintenanceCodec() {}
    static String type(int id) { return id == 90 || id == 111 ? MAINTENANCE : id == 15753 ? MAGIC : id == 15497 ? CREATIVE : null; }
    static Class<?> nativeClass(String name) throws ClassNotFoundException { return Class.forName(name, false, GregTechMaintenanceCodec.class.getClassLoader()); }
    static Method method(Class<?> type, String name, String owner, Class<?> result, Class<?>... args) throws ReflectiveOperationException, IOException {
        Method method = type.getMethod(name, args); int flags = method.getModifiers();
        if (!owner.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result || !Modifier.isPublic(flags) || Modifier.isStatic(flags)) throw gap("维护最近方法声明变化：" + name);
        return method;
    }
    private static Method minecraftMethod(Class<?> type, String mcp, String srg, String owner, Class<?> result, Class<?>... args) throws ReflectiveOperationException, IOException {
        // 反射字符串不受reobf改写；只在MCP名称不存在时查同方法SRG名，最近owner和完整签名仍严格固定。
        try { return method(type, mcp, owner, result, args); }
        catch (NoSuchMethodException developmentNameUnavailable) { return method(type, srg, owner, result, args); }
    }
    static Field field(Class<?> type, String name, String owner, Class<?> result, boolean isFinal) throws ReflectiveOperationException, IOException {
        Field field = type.getField(name); int flags = field.getModifiers();
        if (!owner.equals(field.getDeclaringClass().getName()) || field.getType() != result || !Modifier.isPublic(flags) || Modifier.isStatic(flags) || Modifier.isFinal(flags) != isFinal) throw gap("维护公开字段声明变化：" + name);
        return field;
    }
    static Object call(Method method, Object target, Object... args) throws IOException {
        try { return method.invoke(target, args); }
        catch (ReflectiveOperationException | RuntimeException failure) { throw new IOException("维护正常调用失败：" + method.getName(), ForgeGregTechMachines.cause(failure)); }
    }
    static Object read(Field field, Object target) throws IOException {
        try { return field.get(target); } catch (IllegalAccessException failure) { throw new IOException("维护字段读取失败：" + field.getName(), failure); }
    }
    static SemanticValue sourcePose(NBTTagCompound source) throws IOException {
        if (!source.hasKey("mFacing", 2) || source.getShort("mFacing") < 0 || source.getShort("mFacing") > 5
            || !source.hasKey("mRotation", 1) || source.getByte("mRotation") < 0 || source.getByte("mRotation") > 3
            || source.hasKey("eRotation") || source.hasKey("eFlip")) throw gap("维护来源须为SHORT正面和BYTE四向旋转，不能混合控制器编码");
        return GregTechAlignmentProfile.rotationPose(GregTechMetaState.SIDES.get(source.getShort("mFacing")), source.getByte("mRotation"), 0);
    }
    static final class SourceFacts {
        final Object prototype; final Class<?> type; final Field registry, tier, automatic, inventory; final Object[] table;
        final Method name, size, real; final int id, tierValue, slots;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass();
            if (!GregTechMaintenanceBinding.supported(prototype) || type != nativeClass(type.getName())) throw gap("维护exact classSpace变化");
            registry = nativeClass("gregtech.api.GregTechAPI").getField("METATILEENTITIES"); int flags = registry.getModifiers();
            if (!"gregtech.api.GregTechAPI".equals(registry.getDeclaringClass().getName()) || !Modifier.isPublic(flags) || !Modifier.isStatic(flags) || !Modifier.isFinal(flags)
                || registry.getType() != nativeClass("[Lgregtech.api.interfaces.metatileentity.IMetaTileEntity;")) throw gap("维护原生注册表声明变化");
            table = (Object[]) read(registry, null); int found = -1;
            for (int candidate : new int[] {90, 111, 15753, 15497}) if (candidate < table.length && table[candidate] == prototype) { if (found >= 0) throw gap("维护四型原型注册重复"); found = candidate; }
            id = found; if (id < 0 || !type.getName().equals(type(id))) throw gap("维护原型不属于四个已核注册");
            tierValue = GregTechMaintenanceProfile.tier(id); slots = GregTechMaintenanceProfile.slots(id);
            tier = field(type, "mTier", TIERED, byte.class, true); automatic = field(type, "mAuto", MAINTENANCE, boolean.class, false);
            inventory = field(type, "mInventory", COMMON, ItemStack[].class, true);
            name = method(type, "getMetaName", COMMON, String.class); size = GregTechInventoryAbi.size(type, COMMON); real = method(type, "getRealInventory", COMMON, ItemStack[].class);
            layout(prototype);
        }
        void published() throws IOException { if (read(registry, null) != table || table[id] != prototype) throw gap("维护固定注册代际变化"); }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            published(); if (definition == null || definition.prototype() != prototype || definition.id != id || definition.pipe || definition.circuitSlot != -1
                || !GregTechMaintenanceProfile.machine(id).equals(definition.nativeCanonical)) throw gap("维护不属于本用途固定Definition");
        }
        ItemStack[] layout(Object meta) throws IOException {
            published(); if (meta == null || meta.getClass() != type || !(meta instanceof IInventory) || !Integer.valueOf(slots).equals(call(size, meta))
                || !GregTechMaintenanceProfile.machine(id).equals(call(name, meta)) || ((Byte) read(tier, meta)).intValue() != tierValue
                || ((Boolean) read(automatic, meta)).booleanValue() != GregTechMaintenanceProfile.automatic(id)) throw gap("维护本地成品、固有自动规格或backing槽数变化");
            Object value = read(inventory, meta); if (!(value instanceof ItemStack[]) || ((ItemStack[]) value).length != slots || call(real, meta) != value) throw gap("维护真实backing与普通库存不一致");
            return (ItemStack[]) value;
        }
    }
    static final class NativePose {
        final Object value; final ForgeDirection forward; final int rotation;
        NativePose(Object value, ForgeDirection forward, int rotation) { this.value = value; this.forward = forward; this.rotation = rotation; }
    }
    static final class OperationFacts {
        final SourceFacts source; final Class<?> carrier;
        final Method base, baseMeta, baseId, baseType, getter, setter, stackLimit, stack, getAlignment, getExtended, checkedSet, allowed;
        final Method relativeForward, relativeUp, relativeRight; final Map<SemanticValue, NativePose> poses;
        final Item product; final int productId, metadata; final String productName;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; Class<?> type = source.type; Class<?> ancestor = type;
            String[] chain = source.id == 90 || source.id == 111 ? new String[] {MAINTENANCE, HATCH, TANK, TIERED, META, COMMON}
                : new String[] {type.getName(), MAINTENANCE, HATCH, TANK, TIERED, META, COMMON};
            for (String owner : chain) { if (ancestor != nativeClass(owner)) throw gap("维护exact父链变化：" + owner); ancestor = ancestor.getSuperclass(); }
            String persistenceOwner = source.id == 15753 ? MAGIC : MAINTENANCE;
            method(type, "saveNBTData", persistenceOwner, void.class, NBTTagCompound.class); method(type, "loadNBTData", persistenceOwner, void.class, NBTTagCompound.class);
            method(type, "newMetaEntity", type.getName(), nativeClass(META), nativeClass(TILE));
            method(type, "initDefaultModes", MAINTENANCE, void.class, NBTTagCompound.class);
            method(type, "isValidSlot", MAINTENANCE, boolean.class, int.class);
            minecraftMethod(type, "isItemValidForSlot", "func_94041_b", MAINTENANCE, boolean.class, int.class, ItemStack.class);
            method(type, "isItemValidForPhantomSlot", META, boolean.class, int.class, ItemStack.class);
            method(type, "IsAutoMaintenanceInput", MAINTENANCE, boolean.class, ItemStack.class);
            method(type, "getSlotLimit", MTE, int.class, int.class);
            stackLimit = method(type, "getStackSizeLimit", MTE, int.class, int.class, ItemStack.class);
            if (!Integer.valueOf(64).equals(call(minecraftMethod(type, "getInventoryStackLimit", "func_70297_j_", COMMON, int.class), source.prototype))) throw gap("维护普通库存限堆不再为64");
            getter = GregTechInventoryAbi.get(type, COMMON); setter = GregTechInventoryAbi.set(type, META);
            base = method(type, "getBaseMetaTileEntity", META, nativeClass(TILE)); carrier = nativeClass(BASE);
            baseMeta = method(carrier, "getMetaTileEntity", BASE, nativeClass(MTE)); baseId = method(carrier, "getMetaTileID", BASE, int.class);
            baseType = method(type, "getTileEntityBaseType", TIERED, byte.class);
            for (String key : new String[] {"doesFillContainers", "doesEmptyContainers", "canTankBeFilled", "canTankBeEmptied"})
                if (!Boolean.FALSE.equals(call(method(type, key, HATCH, boolean.class), source.prototype))) throw gap("维护继承罐出现未声明填排能力");
            Class<?> alignment = nativeClass(ALIGNMENT), extended = nativeClass(EXTENDED);
            getAlignment = method(type, "getAlignment", ALIGNMENT, alignment); getExtended = method(type, "getExtendedFacing", MAINTENANCE, extended);
            method(type, "setExtendedFacing", MAINTENANCE, void.class, extended); method(type, "getAlignmentLimits", MAINTENANCE, nativeClass(LIMITS));
            checkedSet = method(type, "checkedSetExtendedFacing", ALIGNMENT, boolean.class, extended); allowed = method(type, "isNewExtendedFacingValid", ALIGNMENT, boolean.class, extended);
            if (!Boolean.TRUE.equals(call(method(type, "isRotationChangeAllowed", MAINTENANCE, boolean.class), source.prototype))
                || !Boolean.FALSE.equals(call(method(type, "isFlipChangeAllowed", MAINTENANCE, boolean.class), source.prototype))) throw gap("维护原生旋转或无flip边界变化");
            relativeForward = extended.getMethod("getRelativeForwardInWorld"); relativeUp = extended.getMethod("getRelativeUpInWorld"); relativeRight = extended.getMethod("getRelativeRightInWorld");
            Method rotation = extended.getMethod("getRotation"), flip = extended.getMethod("getFlip");
            Method rotationIndex = rotation.getReturnType().getMethod("getIndex"), flipIndex = flip.getReturnType().getMethod("getIndex");
            Map<SemanticValue, NativePose> nativePoses = new HashMap<>(); Object[] values = extended.getEnumConstants();
            if (values == null || values.length != 96) throw gap("StructureLib姿态枚举数量变化");
            for (Object value : values) {
                if (((Number) call(flipIndex, call(flip, value))).intValue() != 0) continue;
                int ri = ((Number) call(rotationIndex, call(rotation, value))).intValue(); ForgeDirection forward = (ForgeDirection) call(relativeForward, value);
                SemanticValue pose = pose(value);
                if (ri < 0 || ri > 3 || forward.ordinal() > 5 || !pose.equals(GregTechAlignmentProfile.rotationPose(GregTechMetaState.SIDES.get(forward.ordinal()), ri, 0))) throw gap("维护姿态与既有物理语义不一致");
                if (nativePoses.put(pose, new NativePose(value, forward, ri)) != null) throw gap("维护原生姿态存在重复物理基底");
            }
            if (nativePoses.size() != 24) throw gap("维护六侧四向姿态域不完整"); poses = Collections.unmodifiableMap(nativePoses);
            stack = method(type, "getStackForm", META, ItemStack.class, long.class); ItemStack item = (ItemStack) call(stack, source.prototype, 1L);
            if (item == null || item.stackSize != 1 || item.getItemDamage() != source.id || item.hasTagCompound() || item.getItem() == null || item.getItem().getClass() != nativeClass("gregtech.common.blocks.ItemMachines")) throw gap("维护注册空机成品身份变化");
            product = item.getItem(); productName = (String) Item.itemRegistry.getNameForObject(product); productId = Item.getIdFromItem(product);
            metadata = ((Byte) call(baseType, source.prototype)).intValue(); shape(source.prototype, true);
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            source.definition(definition); if (definition.baseType != metadata || definition.stack().getItem() != product || definition.stack().getItemDamage() != source.id || definition.stack().hasTagCompound()) throw gap("维护固定成品Definition变化");
        }
        void shape(Object meta, boolean detached) throws IOException {
            ItemStack[] items = source.layout(meta);
            if (productName == null || Item.itemRegistry.getObject(productName) != product || Item.getItemById(productId) != product || ((Byte) call(baseType, meta)).intValue() != metadata) throw gap("维护固定物品注册或metadata变化");
            for (int slot = 0; slot < source.slots; slot++) if (call(getter, meta, slot) != items[slot]) throw gap("维护本地getter与backing不一致");
            Object linked = call(base, meta);
            if (linked == null || linked.getClass() != carrier || !(linked instanceof TileEntity) || call(baseMeta, linked) != meta || !Integer.valueOf(source.id).equals(call(baseId, linked)) || call(getAlignment, meta) != meta) throw gap("维护载体身份或alignment provider变化");
            TileEntity tile = (TileEntity) linked; World world = tile.getWorldObj();
            if (world == null) { if (!detached) throw gap("维护现场不在目标世界"); }
            else if (world.isRemote || tile.isInvalid() || world.getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile || world.getBlockMetadata(tile.xCoord, tile.yCoord, tile.zCoord) != metadata) throw gap("维护目标现场或metadata变化");
        }
        NativePose desired(SemanticValue pose) throws IOException {
            String invalid = ALIGNMENT_PROFILE.validate(pose); if (!invalid.isEmpty()) throw gap(invalid);
            if (SemanticFields.flag(pose, "mirrored")) throw gap("维护原生无flip姿态，镜像目标不可表达");
            NativePose wanted = poses.get(pose); if (wanted == null) throw gap("维护目标没有唯一正常原生姿态"); return wanted;
        }
        void preflightPose(SemanticValue pose, Object meta) throws IOException {
            NativePose wanted = desired(pose); if (meta != null) { shape(meta, false); if (!Boolean.TRUE.equals(call(allowed, meta, wanted.value))) throw gap("维护现场limits拒绝目标姿态"); }
        }
        SemanticValue currentPose(Object meta) throws IOException { shape(meta, false); SemanticValue pose = pose(call(getExtended, meta)); desired(pose); return pose; }
        void applyPose(SemanticValue pose, Object meta) throws IOException {
            preflightPose(pose, meta); NativePose wanted = desired(pose);
            if (!Boolean.TRUE.equals(call(checkedSet, meta, wanted.value)) || !pose.equals(currentPose(meta))) throw gap("维护公开姿态setter或完整姿态读回不符");
        }
        ItemStack[] inventory(Object meta, TileEntity tile) throws IOException { shape(meta, false); if (call(base, meta) != tile) throw gap("维护库存不属于目标载体"); return source.layout(meta); }
        int limit(Object meta, int slot, ItemStack item) throws IOException {
            int value = ((Integer) call(stackLimit, meta, slot, item)).intValue();
            if (value <= 0 || value > Math.min(64, item == null ? 64 : item.getMaxStackSize())) throw gap("维护正常槽限堆变化"); return value;
        }
        private SemanticValue pose(Object value) throws IOException {
            ForgeDirection forward = (ForgeDirection) call(relativeForward, value), up = (ForgeDirection) call(relativeUp, value), right = (ForgeDirection) call(relativeRight, value);
            int handed = right.offsetX * (forward.offsetY * up.offsetZ - forward.offsetZ * up.offsetY)
                + right.offsetY * (forward.offsetZ * up.offsetX - forward.offsetX * up.offsetZ)
                + right.offsetZ * (forward.offsetX * up.offsetY - forward.offsetY * up.offsetX);
            if (forward.ordinal() > 5 || up.ordinal() > 5 || Math.abs(handed) != 1) throw gap("维护物理姿态基底不正交");
            return GregTechAlignmentProfile.pose(GregTechMetaState.SIDES.get(forward.ordinal()), GregTechMetaState.SIDES.get(up.ordinal()), handed < 0);
        }
    }
    static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
