package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Method;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.ForgeDirection;

/** 第二批标准控制器只声明两个精确原型；配置与姿态仍由已有所属绑定承担。 */
final class GregTechStandardController {
    static final String ROOT = "gregtech.common.tileentities.machines.multi.",
        CHEMICAL = ROOT + "MTELargeChemicalReactor", IMPLOSION = ROOT + "MTEImplosionCompressor",
        MULTI = "gregtech.api.metatileentity.implementations.MTEMultiBlockBase",
        ENHANCED = "gregtech.api.metatileentity.implementations.MTEEnhancedMultiBlockBase",
        EXTENDED = "gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase";
    final Object prototype;
    private final Class<?> type;
    private final GregTechMetaFacts.Registry registry;
    private final Method slots, inventory;

    static boolean supported(Object prototype) {
        return prototype != null && (CHEMICAL.equals(prototype.getClass().getName()) || IMPLOSION.equals(prototype.getClass().getName()));
    }
    GregTechStandardController(Object prototype) throws ReflectiveOperationException, IOException {
        if (!supported(prototype)) throw gap("未声明该精确原型");
        this.prototype = prototype; type = prototype.getClass();
        boolean chemical = CHEMICAL.equals(type.getName());
        String parent = chemical ? ENHANCED : EXTENDED;
        if (!parent.equals(type.getSuperclass().getName())) throw gap("精确父链变化");
        registry = GregTechMetaFacts.registry(prototype, type.getName(), chemical ? 1169 : 1001,
            chemical ? "multimachine.chemicalreactor" : "multimachine.implosioncompressor", "标准控制器");
        // 库存接口的部署名为SRG；反射字符串不随生产reobf改写，沿共同库存ABI保留owner和完整签名。
        slots = GregTechInventoryAbi.size(type, GregTechMetaFacts.COMMON);
        inventory = method(type, "getRealInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
        method(type, "isValidSlot", MULTI, boolean.class, int.class);
        method(type, "initDefaultModes", GregTechMetaFacts.COMMON, void.class, NBTTagCompound.class);
        method(type, "setItemNBT", GregTechMetaFacts.COMMON, void.class, NBTTagCompound.class);
        method(type, "allowCoverOnSide", MULTI, boolean.class, ForgeDirection.class, ItemStack.class);
        method(type, "saveNBTData", parent, void.class, NBTTagCompound.class);
        method(type, "loadNBTData", parent, void.class, NBTTagCompound.class);
        shape(prototype);
    }
    void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        registry.published("标准控制器");
        if (definition.prototype() != prototype || definition.id != registry.id) throw gap("固定Definition身份不符");
        shape(meta == null ? prototype : meta);
    }
    private void shape(Object meta) throws IOException {
        if (meta == null || meta.getClass() != type || !Integer.valueOf(2).equals(call(slots, meta))) throw gap("精确类或两槽布局变化");
        Object items = call(inventory, meta);
        if (!(items instanceof ItemStack[]) || ((ItemStack[]) items).length != 2) throw gap("两槽backing变化");
    }
    private static IOException gap(String detail) { return GregTechMetaFacts.gap("GT标准控制器：" + detail); }
}
