package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Collections;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 只观察两份能源舱列表；原生合并getter的filterValidMTEs会原地删除stale引用。 */
final class GregTechEnergyHatchFacts {
    private static final String MULTI = "gregtech.api.metatileentity.implementations.MTEMultiBlockBase";
    private static final String HATCH = "gregtech.api.metatileentity.implementations.MTEHatch";
    private static final String UTILITY = "gregtech.api.util.GTUtility";
    private final Class<?> type, hatchType, baseType;
    private final Field normalHatches, exoticHatches;
    private final Method validHatch, hatchBase, inputVoltage, workingAmperes, multiplySafe, addSafe;
    private final Map<Class<?>, Boolean> pureHatches;

    GregTechEnergyHatchFacts(Class<?> type) throws ReflectiveOperationException, IOException {
        this.type = type;
        normalHatches = energyField(type, "mEnergyHatches", ArrayList.class, Modifier.PUBLIC);
        exoticHatches = energyField(type, "mExoticEnergyHatches", List.class, Modifier.PROTECTED);
        hatchType = nativeClass(HATCH, type.getClassLoader());
        baseType = nativeClass(GregTechMetaFacts.BASE, type.getClassLoader());
        validHatch = method(hatchType, "isValid", GregTechMetaFacts.META, boolean.class);
        hatchBase = method(hatchType, "getBaseMetaTileEntity", GregTechMetaFacts.META,
            nativeClass(GregTechMetaFacts.TILE, type.getClassLoader()));
        Method baseMeta = method(baseType, "getMetaTileEntity", GregTechMetaFacts.BASE, nativeClass(GregTechMetaFacts.MTE, type.getClassLoader()));
        Method dead = method(baseType, "isDead", "gregtech.api.metatileentity.BaseTileEntity", boolean.class);
        if (!Modifier.isFinal(hatchBase.getModifiers()) || !Modifier.isFinal(baseMeta.getModifiers()) || !Modifier.isFinal(dead.getModifiers()))
            throw gap("载体纯读访问器final合同变化");
        inputVoltage = method(baseType, "getInputVoltage", GregTechMetaFacts.BASE, long.class);
        workingAmperes = method(hatchType, "maxWorkingAmperesIn", HATCH, long.class);
        Class<?> utility = nativeClass(UTILITY, type.getClassLoader());
        multiplySafe = staticMethod(utility, "mulSafe", UTILITY, long.class, long.class, long.class);
        addSafe = staticMethod(utility, "addSafe", UTILITY, long.class, long.class, long.class);
        // 虚派链按已核生产精确叶固定；未知子类不能借父类Method.invoke取得纯读资格。
        Map<Class<?>, Boolean> leaves = new LinkedHashMap<>();
        String regular = HATCH + "Energy", debug = HATCH + "EnergyDebug";
        String multi = "tectech.thing.metaTileEntity.hatch.MTEHatchEnergyMulti";
        probeLeaf(leaves, type, regular, regular, HATCH, regular);
        probeLeaf(leaves, type, debug, debug, HATCH, debug);
        probeLeaf(leaves, type, multi, multi, multi, multi);
        probeLeaf(leaves, type, "tectech.thing.metaTileEntity.hatch.MTEHatchEnergyTunnel", multi, multi, multi);
        pureHatches = Collections.unmodifiableMap(leaves);
    }

    long voltage(Object meta) throws IOException { return observe(meta, false); }
    long totalEu(Object meta) throws IOException { return observe(meta, true); }

    private long observe(Object meta, boolean totalEu) throws IOException {
        if (meta == null || meta.getClass() != type) throw gap("固定控制器运行class变化");
        ListObservation exotic = new ListObservation(meta, exoticHatches);
        ListObservation normal = new ListObservation(meta, normalHatches);
        try {
            long sum = 0L;
            // 原生先exotic后normal；totalEu的逐项饱和加法不能拆成两次子和。
            for (Object[] items : new Object[][] {exotic.items, normal.items}) for (Object hatch : items) {
                if (hatch == null) continue;
                if (!hatchType.isInstance(hatch)) throw gap("能源舱列表含未知类型");
                try {
                    if (!validHatch.equals(hatch.getClass().getMethod("isValid"))) throw gap("有效性方法最近声明变化");
                    Object base = call(hatchBase, hatch);
                    if (base == null) continue;
                    // 先核载体精确class，再允许isValid内部读其getMeta/isDead。
                    if (base.getClass() != baseType || !inputVoltage.equals(base.getClass().getMethod("getInputVoltage")))
                        throw gap("能源舱载体或电压声明变化");
                    if (!Boolean.TRUE.equals(call(validHatch, hatch))) continue;
                    if (!pureHatches.containsKey(hatch.getClass())) throw gap("能源舱虚派纯读叶尚未声明");
                    long voltage = (Long) call(inputVoltage, base);
                    if (totalEu) {
                        long amperes = (Long) call(workingAmperes, hatch);
                        long eu = (Long) call(multiplySafe, null, voltage, amperes);
                        sum = (Long) call(addSafe, null, sum, eu);
                    } else sum += voltage;
                } catch (ReflectiveOperationException failure) { throw new IOException("能源舱纯读声明复核失败", failure); }
            }
            return sum;
        } finally {
            try { exotic.verify(meta); } finally { normal.verify(meta); }
        }
    }

    private static void probeLeaf(Map<Class<?>, Boolean> leaves, Class<?> type, String name, String voltageOwner,
        String workingOwner, String amperesOwner) throws ReflectiveOperationException, IOException {
        Class<?> leaf = nativeClass(name, type.getClassLoader());
        method(leaf, "isElectric", GregTechMetaFacts.META, boolean.class);
        method(leaf, "maxEUInput", voltageOwner, long.class);
        method(leaf, "maxWorkingAmperesIn", workingOwner, long.class);
        method(leaf, "maxAmperesIn", amperesOwner, long.class);
        leaves.put(leaf, Boolean.TRUE);
    }

    private static Field energyField(Class<?> type, String name, Class<?> valueType, int visibility) throws ReflectiveOperationException, IOException {
        for (Class<?> owner = type; owner != null; owner = owner.getSuperclass()) {
            Field found;
            try { found = owner.getDeclaredField(name); } catch (NoSuchFieldException absent) { continue; }
            int modifiers = found.getModifiers();
            if (!MULTI.equals(owner.getName()) || found.getType() != valueType || Modifier.isStatic(modifiers)
                || (modifiers & (Modifier.PUBLIC | Modifier.PROTECTED | Modifier.PRIVATE)) != visibility) throw gap("能源舱字段最近声明变化：" + name);
            found.setAccessible(true);
            return found;
        }
        throw new NoSuchFieldException(name);
    }

    private static final class ListObservation {
        final Field field; final List<?> list; final Object[] items;
        ListObservation(Object meta, Field field) throws IOException {
            this.field = field; Object value = read(field, meta);
            if (!(value instanceof List)) throw gap("能源舱列表缺席");
            list = (List<?>) value; items = list.toArray();
        }
        void verify(Object meta) throws IOException {
            if (read(field, meta) != list) throw gap("观察期间能源舱列表身份变化");
            Object[] after = list.toArray();
            if (after.length != items.length) throw gap("观察期间能源舱列表长度变化");
            for (int i = 0; i < items.length; i++) if (after[i] != items[i]) throw gap("观察期间能源舱引用变化");
        }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String problem) { return new ForgeBlockContent.HostEncodingGap("GT能源舱观察：" + problem); }
}
