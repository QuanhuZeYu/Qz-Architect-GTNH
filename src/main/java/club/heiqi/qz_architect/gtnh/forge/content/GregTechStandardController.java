package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.UUID;
import java.util.function.IntUnaryOperator;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.ForgeDirection;

/** 标准控制器的精确来源与生命周期事实；配置与姿态复用已有所属绑定。 */
final class GregTechStandardController {
    static final String MULTI = GregTechStandardControllerType.MULTI;
    private static final String ENHANCED = GregTechStandardControllerType.ENHANCED,
        EXTENDED = GregTechStandardControllerType.EXTENDED;
    final Object prototype;
    private final GregTechStandardControllerType descriptor;
    private final Class<?> type;
    private final GregTechMetaFacts.Registry registry;
    private final Method slots, inventory, ownerName, ownerUuid, setOwnerName, setOwnerUuid;
    private final GregTechMetaFacts.Carrier carrier;

    static boolean supported(Object prototype) { return GregTechStandardControllerType.find(prototype) != null; }
    boolean horizontalAlignment() { return descriptor.horizontalAlignment(); }
    String initialAlignmentOwner() { return horizontalAlignment() ? descriptor.type : ENHANCED; }
    boolean supportsInputSeparation() { return descriptor.inputSeparation; }
    String inputSeparationOwner() { return descriptor.inputSeparation ? descriptor.type : MULTI; }
    String maxParallelOwner() { return descriptor.maxParallelOwner; }
    IntUnaryOperator parallelCapacityByTier() { return descriptor.parallelCapacityByTier; }
    String maxInputVoltageOwner() { return descriptor.parent; }
    String configurationOwner(String name) { return descriptor.configurationOwner(name); }
    boolean hasMachineModes() { return !descriptor.machineModes.isEmpty(); }
    boolean inputSeparation(NBTTagCompound source) throws IOException {
        // EBF的旧字段在原生load中后写覆盖inputSeparation；捕获遵循同一优先级，写出只保正式根。
        if (descriptor == GregTechStandardControllerType.BLAST && source.hasKey("isBussesSeparate")) {
            if (!source.hasKey("isBussesSeparate", 1)) throw gap("电力高炉历史输入分离开关不是BYTE");
            return source.getBoolean("isBussesSeparate");
        }
        return source.getBoolean("inputSeparation");
    }
    GregTechStandardController(Object prototype) throws ReflectiveOperationException, IOException {
        if (!supported(prototype)) throw gap("未声明该精确原型");
        this.prototype = prototype; type = prototype.getClass();
        descriptor = GregTechStandardControllerType.find(prototype);
        if (!descriptor.parent.equals(type.getSuperclass().getName())) throw gap("精确父链变化");
        if (descriptor == GregTechStandardControllerType.BLAST && !EXTENDED.equals(type.getSuperclass().getSuperclass().getName()))
            throw gap("电力高炉公共炉体父链变化");
        registry = GregTechMetaFacts.registry(prototype, type.getName(), descriptor.id, descriptor.machine, "标准控制器");
        // 库存接口的部署名为SRG；反射字符串不随生产reobf改写，沿共同库存ABI保留owner和完整签名。
        slots = GregTechInventoryAbi.size(type, GregTechMetaFacts.COMMON);
        inventory = method(type, "getRealInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
        method(type, "isValidSlot", descriptor.validSlotOwner(), boolean.class, int.class);
        method(type, "initDefaultModes", GregTechMetaFacts.COMMON, void.class, NBTTagCompound.class);
        method(type, "setItemNBT", GregTechMetaFacts.COMMON, void.class, NBTTagCompound.class);
        method(type, "allowCoverOnSide", MULTI, boolean.class, ForgeDirection.class, ItemStack.class);
        method(type, "saveNBTData", descriptor.saveOwner, void.class, NBTTagCompound.class);
        method(type, "loadNBTData", descriptor.loadOwner, void.class, NBTTagCompound.class);
        carrier = GregTechMetaFacts.carrier(type);
        Class<?> base = carrier.carrierType;
        ownerName = method(base, "getOwnerName", GregTechMetaFacts.BASE, String.class);
        ownerUuid = method(base, "getOwnerUuid", GregTechMetaFacts.BASE, UUID.class);
        setOwnerName = method(base, "setOwnerName", GregTechMetaFacts.BASE, String.class, String.class);
        setOwnerUuid = method(base, "setOwnerUuid", GregTechMetaFacts.BASE, void.class, UUID.class);
        shape(prototype);
    }
    void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        registry.published("标准控制器");
        if (definition.prototype() != prototype || definition.id != registry.id) throw gap("固定Definition身份不符");
        shape(meta == null ? prototype : meta);
        if (hasMachineModes()) GregTechMachineModeBinding.requireBound(definition);
    }
    void preflightRemoval(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        Object meta = meta(definition, tile);
        carrier.live(meta, registry.id, definition.baseType, false, "标准控制器移除");
        requireOwner(tile);
    }
    void prepareNew(ForgeGregTechMachines.Definition definition, TileEntity tile, EntityPlayer actor) throws IOException {
        // 原生NBT缺ownerUuid会读成null，拆机powerfail回调必需它；新机沿正常物品放置规则绑定本次真实操作者。
        if (tile == null || tile.getWorldObj() != null || tile.isInvalid()) throw gap("新机归属初始化仅允许脱离世界的独立载体");
        Object meta = meta(definition, tile);
        carrier.live(meta, registry.id, definition.baseType, true, "标准控制器新机");
        if (actor == null || actor.worldObj == null || actor.worldObj.isRemote || actor.getUniqueID() == null) throw gap("新机归属缺少真实服务端操作者");
        String name = actor.getDisplayName();
        if (name == null || name.trim().isEmpty()) throw gap("新机归属缺少有效操作者名");
        call(setOwnerName, tile, name);
        call(setOwnerUuid, tile, actor.getUniqueID());
        if (!name.equals(call(ownerName, tile)) || !actor.getUniqueID().equals(call(ownerUuid, tile))) throw gap("新机正常归属setter读回不符");
        requireOwner(tile);
    }
    private Object meta(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        if (tile == null || tile.getClass() != carrier.carrierType) throw gap("归属载体精确类变化");
        Object meta = call(carrier.meta, tile);
        require(definition, meta);
        if (!carrier.identity(meta, tile, registry.id)) throw gap("归属载体与固定原型双向身份不符");
        return meta;
    }
    private void requireOwner(TileEntity tile) throws IOException {
        Object name = call(ownerName, tile);
        if (!(call(ownerUuid, tile) instanceof UUID) || !(name instanceof String) || ((String) name).trim().isEmpty())
            throw gap("原生载体缺少合法owner，不能安全执行拆机生命周期");
    }
    private void shape(Object meta) throws IOException {
        if (meta == null || meta.getClass() != type || !Integer.valueOf(2).equals(call(slots, meta))) throw gap("精确类或两槽布局变化");
        Object items = call(inventory, meta);
        if (!(items instanceof ItemStack[]) || ((ItemStack[]) items).length != 2) throw gap("两槽backing变化");
        if (descriptor == GregTechStandardControllerType.INDUSTRIAL_CHISEL)
            for (ItemStack item : (ItemStack[]) items) if (item != null) throw gap("工业复印机的两个保留槽不能重建或移除实物");
    }
    private static IOException gap(String detail) { return GregTechMetaFacts.gap("GT标准控制器：" + detail); }
}
