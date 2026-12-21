package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDecayWarehouseResourceProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** save会省略无模板的余额；现场必须直接读取私字段，绝不将缺根推断为现场零。 */
final class GregTechDecayWarehouseResourceFacts {
    static final String TYPE = "gregtech.common.tileentities.machines.multi.MTEDecayWarehouse";
    static final String[] BALANCE_ROOTS = { "isotope", "product", "storedIsotope", "storedProduct" };
    private GregTechDecayWarehouseResourceFacts() {}
    static boolean matches(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    static ForgeBlockContent.HostEncodingGap gap(String problem) { return new ForgeBlockContent.HostEncodingGap("衰变仓资源：" + problem); }
    static NBTTagCompound balance(NBTTagCompound raw) throws IOException {
        if (raw == null) throw gap("来源NBT缺席");
        NBTTagCompound value = new NBTTagCompound(); value.setDouble("storedIsotope", 0d); value.setDouble("storedProduct", 0d);
        for (String root : BALANCE_ROOTS) if (raw.hasKey(root)) value.setTag(root, raw.getTag(root).copy());
        return value;
    }
    static NBTTagCompound fifo(NBTTagCompound raw) throws IOException {
        if (raw == null) throw gap("来源NBT缺席");
        NBTTagCompound value = new NBTTagCompound();
        value.setTag("pendingInputs", raw.hasKey("pendingInputs") ? raw.getTag("pendingInputs").copy() : new NBTTagList());
        return value;
    }
    static SemanticValue resource(NBTTagCompound raw) throws IOException {
        return GregTechDecayWarehouseResourceProfile.resources(ForgeSemanticNbt.project(balance(raw)), ForgeSemanticNbt.project(fifo(raw)));
    }
    static void requireZeroSource(NBTTagCompound raw) throws IOException {
        NBTTagCompound normalized = balance(raw);
        if (normalized.hasKey("isotope") || normalized.hasKey("product")) throw gap("同位素或产物模板完整保留，当前仅支持默认null模板冷态");
        for (String root : new String[] { "storedIsotope", "storedProduct" }) {
            if (!normalized.hasKey(root, 6)) throw gap(root + "须精确DOUBLE，完整typed证据已保留");
            double value = normalized.getDouble(root);
            if (!Double.isFinite(value) || value != 0d) throw gap("分数余额非有限零，完整原位资源已保留，当前供取/恢复域不足");
        }
        NBTTagCompound queue = fifo(raw);
        if (!queue.hasKey("pendingInputs", 9)) throw gap("FIFO不是LIST，完整typed证据已保留");
        NBTTagList entries = (NBTTagList) queue.getTag("pendingInputs");
        if (entries.tagCount() != 0) throw gap("已接收pendingInputs FIFO完整保留，当前不重播或丢弃已付输入");
    }
    private static NBTTagCompound decode(SemanticValue encoded) throws IOException {
        if (encoded == null) throw gap("目标资源缺席");
        NBTTagCompound value = ForgeSemanticNbt.compound(encoded);
        if (!encoded.equals(ForgeSemanticNbt.project(value))) throw gap("目标typed资源无法无损往返");
        return value;
    }
    static final class SourceFacts {
        final Class<?> type;
        final GregTechMetaFacts.Registry registry;
        final GregTechMetaFacts.Carrier carrier;
        final Field isotope, product, storedIsotope, storedProduct, pending;
        final Method saveItems;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            if (!matches(prototype)) throw gap("未声明的精确叶");
            type = prototype.getClass();
            if (!"gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase".equals(type.getSuperclass().getName())) throw gap("精确父类变化");
            registry = GregTechMetaFacts.registry(prototype, TYPE, 15751, "multimachine.decay-warehouse", "衰变仓");
            carrier = GregTechMetaFacts.carrier(type);
            isotope = privateField(type, "isotope", ItemStack.class, false); product = privateField(type, "product", ItemStack.class, false);
            storedIsotope = privateField(type, "storedIsotope", double.class, false); storedProduct = privateField(type, "storedProduct", double.class, false);
            pending = privateField(type, "pendingInputs", ArrayList.class, true);
            saveItems = saveItemList(type.getClassLoader());
            method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
        }
        private static Method saveItemList(ClassLoader loader) throws ReflectiveOperationException, IOException {
            Class<?> utility = nativeClass("gregtech.api.util.GTUtility", loader);
            try {
                return staticMethod(utility, "saveItemList", utility.getName(), NBTTagList.class, Collection.class);
            } catch (NoSuchMethodException absent) {
                // 早期版本按 List 保存。现场仍须是同一 ArrayList，读回时原生会向队列追加。
                return staticMethod(utility, "saveItemList", utility.getName(), NBTTagList.class, List.class);
            }
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            registry.published("衰变仓");
            if (definition == null || definition.prototype() != registry.prototype || definition.id != registry.id) throw gap("固定用途身份变化");
            Object actual = meta == null ? registry.prototype : meta;
            if (actual.getClass() != type || !registry.canonical.equals(call(registry.name, actual))) throw gap("精确现场身份变化");
            carrier.present(actual, registry.id, definition.baseType, true, "衰变仓");
        }
        NBTTagCompound snapshot(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type) throw gap("精确运行类变化");
            NBTTagCompound raw = new NBTTagCompound();
            raw.setDouble("storedIsotope", (Double) read(storedIsotope, meta));
            raw.setDouble("storedProduct", (Double) read(storedProduct, meta));
            ItemStack input = (ItemStack) read(isotope, meta), output = (ItemStack) read(product, meta);
            if (input != null) raw.setTag("isotope", input.copy().writeToNBT(new NBTTagCompound()));
            if (output != null) raw.setTag("product", output.copy().writeToNBT(new NBTTagCompound()));
            Object queue = read(pending, meta);
            if (queue == null || queue.getClass() != ArrayList.class) throw gap("现场FIFO布局变化");
            raw.setTag("pendingInputs", ((NBTTagList) call(saveItems, null, queue)).copy());
            return raw;
        }
        void requireZeroLive(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type) throw gap("精确运行类变化");
            if (read(isotope, meta) != null || read(product, meta) != null) throw gap("现场仍持有同位素/产物模板，不能覆盖或移除");
            // 即使save省略对应root，也直接检查分数余额；±0相等但资源来源保各自raw bits。
            double input = (Double) read(storedIsotope, meta), output = (Double) read(storedProduct, meta);
            if (!Double.isFinite(input) || !Double.isFinite(output) || input != 0d || output != 0d) throw gap("现场仍持有分数余额或非有限状态，不能覆盖或移除");
            Object queue = read(pending, meta);
            if (queue == null || queue.getClass() != ArrayList.class || !((ArrayList<?>) queue).isEmpty()) throw gap("现场pendingInputs FIFO非空或布局变化");
        }
        void requireTarget(SemanticValue state) throws IOException {
            SemanticValue resources = SemanticFields.get(state, "resources");
            NBTTagCompound amounts = decode(SemanticFields.get(resources, GregTechDecayWarehouseResourceProfile.BALANCE));
            NBTTagCompound queue = decode(SemanticFields.get(resources, GregTechDecayWarehouseResourceProfile.FIFO));
            if (amounts.func_150296_c().size() != 2 || !amounts.hasKey("storedIsotope", 6) || !amounts.hasKey("storedProduct", 6)
                || queue.func_150296_c().size() != 1 || !queue.hasKey("pendingInputs")) throw gap("目标须完整持有双DOUBLE及FIFO，额外模板/字段保持能力缺口");
            amounts.setTag("pendingInputs", queue.getTag("pendingInputs").copy()); requireZeroSource(amounts);
            SemanticValue properties = SemanticFields.get(state, "properties");
            if (properties != null) requireZeroSource(ForgeSemanticNbt.compound(properties));
        }
    }
    static final class OperationFacts {
        final SourceFacts source;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source;
            method(source.type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
            source.requireZeroLive(source.registry.prototype);
        }
        void requireZero(Object meta) throws IOException { source.requireZeroLive(meta); }
    }
    private static Field privateField(Class<?> type, String name, Class<?> value, boolean immutable) throws ReflectiveOperationException, IOException {
        Field field = type.getDeclaredField(name); int flags = field.getModifiers();
        if (field.getDeclaringClass() != type || field.getType() != value || !Modifier.isPrivate(flags)
            || Modifier.isStatic(flags) || Modifier.isFinal(flags) != immutable) throw gap("私字段最近owner或flags变化：" + name);
        field.setAccessible(true); return field;
    }
}
