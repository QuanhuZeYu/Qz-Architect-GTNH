package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import net.minecraft.item.ItemStack;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 旧XL容量仅计有效且有转子的外仓；外仓资源仍由各自内容负责，主控不克隆或写入转子。 */
final class GregTechTurbineCapacityFacts {
    private static final String HATCH = "gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.MTEHatchTurbine";
    private final Class<?> type, hatch, tool;
    private final Field hatches, clientRotor;
    private final Method valid, inventory, base, server;

    GregTechTurbineCapacityFacts(Class<?> type) throws ReflectiveOperationException, IOException {
        this.type = type;
        ClassLoader loader = type.getClassLoader();
        hatch = nativeClass(HATCH, loader);
        tool = nativeClass("gregtech.api.items.MetaGeneratedTool", loader);
        hatches = field(type, "mTurbineRotorHatches", GregTechControllerFamily.XL_TURBINE.parent, ArrayList.class);
        valid = method(hatch, "isValid", GregTechMetaFacts.META, boolean.class);
        inventory = method(hatch, "getRealInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
        Class<?> tile = nativeClass(GregTechMetaFacts.TILE, loader);
        base = method(hatch, "getBaseMetaTileEntity", GregTechMetaFacts.META, tile);
        server = method(tile, "isServerSide", "gregtech.api.interfaces.tileentity.IHasWorldObjectAndCoords", boolean.class);
        method(hatch, "hasTurbine", HATCH, boolean.class);
        clientRotor = hatch.getDeclaredField("mHasTurbine");
        if (clientRotor.getType() != boolean.class || !Modifier.isPrivate(clientRotor.getModifiers())
            || Modifier.isStatic(clientRotor.getModifiers())) throw gap("XL转子仓客户端缓存字段变化");
        clientRotor.setAccessible(true);
    }

    int expected(Object meta) throws IOException {
        if (meta == null || meta.getClass() != type) throw gap("XL容量现场精确类型变化");
        Object raw = read(hatches, meta);
        if (!(raw instanceof ArrayList<?>)) throw gap("XL转子仓列表缺失");
        ArrayList<?> values = (ArrayList<?>) raw;
        // 原生ValidMTEIterator遇null/无效meta会iterator.remove；先拒绝脏缓存，随后核native容量才保持只读。
        // 此门禁保护观察阶段，不把缓存清理伪称为材料缺失，也不触发startRecipeProcessing或外仓扫描。
        for (Object value : values) {
            if (value == null || value.getClass() != hatch || !Boolean.TRUE.equals(call(valid, value)))
                throw gap("XL转子仓缓存含失效条目，须先由原生结构扫描更新后再读取容量");
        }
        int count = 0;
        for (Object value : values) {
            Object tile = call(base, value);
            boolean full;
            if (Boolean.TRUE.equals(call(server, tile))) {
                ItemStack[] slots = (ItemStack[]) call(inventory, value);
                if (slots == null || slots.length != 1) throw gap("XL转子仓真实槽形状变化");
                ItemStack rotor = slots[0];
                // 精确复现isValidTurbine：不以Count、耐久、材质、size或12仓形成条件增设容量门槛。
                full = rotor != null && tool.isInstance(rotor.getItem()) && rotor.getItemDamage() >= 170 && rotor.getItemDamage() <= 176;
            } else {
                full = (Boolean) read(clientRotor, value);
            }
            if (full) count++;
        }
        return count;
    }
    private static ForgeBlockContent.HostEncodingGap gap(String problem) { return new ForgeBlockContent.HostEncodingGap(problem); }
}
