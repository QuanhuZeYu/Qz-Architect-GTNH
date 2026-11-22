package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.content.gregtech.GregTechRotorAssemblyProfile.*;
import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 原型的 16 个 backing 与真实 clone 的 1 个私有转子位必须区分。 */
final class GregTechRotorAssemblyCodec {
    static final String TYPE = "gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.MTEHatchTurbine";
    static final String LABEL = "转子组件", ANIMATION = "mUsingAnimation", CONTROLLER = "mHasController";
    private static final String ROOT = "gregtech.api.metatileentity.implementations.", TIERED = ROOT + "MTETieredMachineBlock";
    private static final String COMMON = GregTechMetaFacts.COMMON;
    private static final int PROTOTYPE_SLOTS = 16, CARRIER_SLOTS = 1;
    final Object prototype;
    final int metadata;
    final GregTechMetaFacts.Carrier carrier;
    private final Class<?> type;
    private final GregTechMetaFacts.Registry registry;
    private final Method size, real, validSlot, limit, enabled, baseType, save;
    private final Field tier, backing, linked;

    GregTechRotorAssemblyCodec(Object prototype) throws ReflectiveOperationException, IOException {
        this.prototype = prototype;
        type = prototype.getClass();
        Class<?> parent = type.getSuperclass();
        for (String owner : new String[] {ROOT + "MTEHatch", ROOT + "MTEBasicTank", TIERED, GregTechMetaFacts.META, COMMON}) {
            if (parent != nativeClass(owner, type.getClassLoader())) throw gap("原生父链变化");
            parent = parent.getSuperclass();
        }
        registry = GregTechMetaFacts.registry(prototype, TYPE, NATIVE_ID, MACHINE, LABEL);
        carrier = GregTechMetaFacts.carrier(type);
        size = GregTechInventoryAbi.size(type, COMMON);
        real = method(type, "getRealInventory", COMMON, ItemStack[].class);
        validSlot = method(type, "isValidSlot", TYPE, boolean.class, int.class);
        limit = mapped(type, "getInventoryStackLimit", "func_70297_j_", TYPE, int.class);
        enabled = method(type, "usingAnimations", TYPE, boolean.class);
        baseType = method(type, "getTileEntityBaseType", TIERED, byte.class);
        save = method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
        method(type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
        method(type, "newMetaEntity", TYPE, nativeClass(GregTechMetaFacts.META), nativeClass(GregTechMetaFacts.TILE));
        tier = field(type, "mTier", TIERED, byte.class);
        backing = field(type, "mInventory", COMMON, ItemStack[].class);
        linked = field(type, CONTROLLER, TYPE, boolean.class);
        metadata = ((Byte) call(baseType, prototype)).intValue();
        if (!defaults().equals(configuration(prototype, true)) || controller(prototype)) throw gap("原生空载构造缺省变化");
    }

    void definition(ForgeGregTechMachines.Definition definition) throws IOException {
        registry.published(LABEL);
        if (definition == null || definition.prototype() != prototype || definition.pipe || definition.id != NATIVE_ID
            || definition.baseType != metadata || definition.circuitSlot != -1 || !MACHINE.equals(definition.nativeCanonical))
            throw gap("原型、等级或无普通电路槽合同变化");
    }

    ItemStack[] layout(Object meta, boolean detached) throws IOException {
        registry.published(LABEL);
        int normal = meta == prototype ? PROTOTYPE_SLOTS : CARRIER_SLOTS;
        if (meta == null || meta.getClass() != type || !MACHINE.equals(call(registry.name, meta))
            || !Byte.valueOf((byte) TIER).equals(read(tier, meta)) || !Byte.valueOf((byte) metadata).equals(call(baseType, meta))
            || !Integer.valueOf(normal).equals(call(size, meta)) || !Integer.valueOf(1).equals(call(limit, meta))
            || !Boolean.FALSE.equals(call(validSlot, meta, 0))) throw gap("原生单转子布局变化");
        carrier.present(meta, NATIVE_ID, metadata, detached, LABEL);
        ItemStack[] items = (ItemStack[]) call(real, meta);
        if (items == null || items != read(backing, meta) || items.length != normal) throw gap("原生 backing 布局变化");
        return items;
    }

    void empty(Object meta, boolean detached) throws IOException {
        for (ItemStack stack : layout(meta, detached)) if (stack != null) throw occupied();
    }

    boolean controller(Object meta) throws IOException { return (Boolean) read(linked, meta); }

    SemanticValue configuration(Object meta, boolean detached) throws IOException {
        empty(meta, detached);
        NBTTagCompound tag = new NBTTagCompound();
        call(save, meta, tag);
        SemanticValue result = decode(tag);
        if (!Boolean.valueOf(SemanticFields.flag(result, "animation_enabled")).equals(call(enabled, meta)))
            throw gap("公开动画观察和原生序列化不符");
        return result;
    }

    void detached(Object meta, TileEntity tile) throws IOException {
        if (meta == null || meta == prototype || tile == null || tile.getWorldObj() != null || carrier.tile(meta) != tile)
            throw gap("完整恢复须为本次未挂载的新载体");
    }

    static void physicalSource(NBTTagCompound tag) throws IOException {
        // 不能通过 hasTurbine() 过滤：任何非空原 NBT 都可能在拆除中丢失，包括异常 Count。
        GregTechMetaFacts.emptyInventory(tag, LABEL + "的库存来源须为列表", occupied().getMessage());
        GregTechMetaFacts.zeroSteamNoFluid(tag, LABEL);
        if (tag.hasKey("mStoredEnergy") && (!tag.hasKey("mStoredEnergy", 4) || tag.getLong("mStoredEnergy") != 0))
            throw gap("来源含不受支持的 EU 载荷");
    }

    static SemanticValue decode(NBTTagCompound tag) throws IOException {
        if (!tag.hasKey(ANIMATION, 1) || tag.getByte(ANIMATION) < 0 || tag.getByte(ANIMATION) > 1)
            throw gap("动画来源须为明确的 BOOLEAN BYTE");
        return values(tag.getBoolean(ANIMATION));
    }

    static void encode(SemanticValue value, NBTTagCompound tag) {
        tag.setBoolean(ANIMATION, SemanticFields.flag(value, "animation_enabled"));
        // 下游形成时重新认领；源 mHasController/位置从不移植。
        tag.setBoolean(CONTROLLER, false);
    }

    static IOException occupied() { return gap("保留有载旧舱；先用原生扳手取出转子，再施工或拆除"); }
    static IOException gap(String reason) { return GregTechMetaFacts.gap(LABEL + "：" + reason); }
}
