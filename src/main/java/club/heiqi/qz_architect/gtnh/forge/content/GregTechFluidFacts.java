package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidContainerRegistry;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.instance.MaterialContainer;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFluidMaterials;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;
import club.heiqi.qz_architect.platform.forge.instance.ForgeStoredItems;

/** 原注册发布边界内固定的流体与容器事实；不持有会随delegate重绑的FluidStack。 */
final class GregTechFluidFacts {
    static final GregTechFluidFacts EMPTY = new GregTechFluidFacts(Collections.emptyMap(), Collections.emptyMap(), Collections.emptyMap());
    private final Map<String, Fluid> fluids;
    private final Map<String, Container> containers;
    private final Map<String, String> rejected;

    private GregTechFluidFacts(Map<String, Fluid> fluids, Map<String, Container> containers, Map<String, String> rejected) {
        this.fluids = Collections.unmodifiableMap(new HashMap<>(fluids));
        this.containers = Collections.unmodifiableMap(new HashMap<>(containers));
        this.rejected = Collections.unmodifiableMap(new HashMap<>(rejected));
    }

    static GregTechFluidFacts capture() throws IOException {
        Map<String, Fluid> fluids = new HashMap<>();
        Map<String, Fluid> registered = FluidRegistry.getRegisteredFluids();
        if (registered.size() > 65536) throw gap("命名流体事实超过65536项");
        for (Map.Entry<String, Fluid> entry : registered.entrySet()) {
            String name = entry.getKey(); Fluid fluid = entry.getValue();
            if (name == null || name.isEmpty() || fluid == null || !name.equals(fluid.getName())) continue;
            fluids.put(name, fluid);
        }
        Map<String, Container> containers = new HashMap<>(); Map<String, String> rejected = new HashMap<>();
        GregTechFluidFacts named = new GregTechFluidFacts(fluids, containers, rejected);
        final Object noEmpty;
        try {
            Field sentinel = FluidContainerRegistry.class.getDeclaredField("NULL_EMPTYCONTAINER");
            sentinel.setAccessible(true); noEmpty = sentinel.get(null);
        } catch (ReflectiveOperationException failure) {
            // 私有哨兵不可识别时不猜余物；命名流体与IFluidContainerItem能力仍独立可用。
            return named;
        }
        FluidContainerRegistry.FluidContainerData[] entries = FluidContainerRegistry.getRegisteredFluidContainerData();
        if (entries.length > 65536) throw gap("流体容器事实超过65536项");
        Set<String> seen = new HashSet<>();
        for (FluidContainerRegistry.FluidContainerData entry : entries) {
            MaterialContainer.Key filled = null;
            try {
                if (entry == null || entry.filledContainer == null || entry.filledContainer.getItem() == null) continue;
                filled = exactItem(entry.filledContainer);
                if (!seen.add(filled.key)) {
                    containers.remove(filled.key); rejected.put(filled.key, "流体容器完整单件身份不唯一"); continue;
                }
                if (entry.filledContainer.stackSize != 1) throw gap("固定容器不是明确单件");
                if (entry.emptyContainer == noEmpty) throw gap("容器使用未声明真实余物的noEmpty哨兵");
                if (entry.emptyContainer == null || entry.emptyContainer.getItem() == null) throw gap("容器缺少明确完整余物");
                if (entry.emptyContainer.stackSize != 1) throw gap("固定容器余物不是明确单件");
                MaterialContainer.Key empty = exactItem(entry.emptyContainer);
                if (same(filled, empty)) throw gap("流体容器转换未消耗精确来源");
                Value fluid = named.value(entry.fluid);
                if (fluid.amount <= 0) throw gap("固定容器流体数量不是正INT");
                // 复用正式typed材料规范的预算与往返，不能把过大/不完整tag带入供给闭包。
                GregTechFluidMaterials.data(fluid.semantic());
                containers.put(filled.key, new Container(filled, empty, fluid));
            } catch (IOException unavailable) {
                // 容器单项能力缺口不阻断其它流体与容器的注册发布。
                if (filled != null) { containers.remove(filled.key); rejected.put(filled.key, unavailable.getMessage()); }
            }
        }
        return new GregTechFluidFacts(fluids, containers, rejected);
    }

    Fluid fluid(String name) throws IOException {
        Fluid value = fluids.get(name);
        if (value == null) throw gap("固定流体事实没有命名流体：" + name);
        if (FluidRegistry.getFluid(name) != value) throw gap("绑定的命名流体原生引用已变化：" + name);
        return value;
    }

    FluidStack stack(SemanticValue spec, int amount) throws IOException {
        if (amount < 0) throw gap("流体数量不是非负INT");
        String name = SemanticFields.text(spec, "fluid"); Fluid fluid = fluid(name);
        FluidStack stack = new FluidStack(fluid, amount);
        if (stack.getFluid() != fluid) throw gap("原生流体delegate没有指向固定引用：" + name);
        SemanticValue tag = SemanticFields.get(spec, "tag");
        if (tag != null) {
            stack.tag = ForgeSemanticNbt.compound(tag);
            if (!tag.equals(ForgeSemanticNbt.project(stack.tag))) throw gap("流体完整typed tag不能无损恢复");
        }
        return stack;
    }

    Value value(FluidStack stack) throws IOException {
        if (stack == null || stack.getFluid() == null || stack.amount < 0) throw gap("原生流体资料或数量无效");
        Fluid fluid = stack.getFluid(); String name = fluid.getName();
        if (fluid(name) != fluid) throw gap("原生流体不属于固定命名引用：" + name);
        SemanticValue tag = stack.tag == null ? null : ForgeSemanticNbt.project(stack.tag);
        Value result = new Value(name, fluid, tag, stack.amount);
        FluidStack roundtrip = stack(result.semantic(), result.amount);
        if (!stack.isFluidEqual(roundtrip)) throw gap("原生流体完整tag不能无损往返");
        return result;
    }

    boolean isRejected(MaterialContainer.Key key) { return key != null && rejected.containsKey(key.key); }

    Container container(MaterialContainer.Key key) throws IOException {
        if (key == null) return null;
        // 不可转换的单个来源只返回缺少转换路径，不中断同一背包里其它流体的报价。
        if (rejected.containsKey(key.key)) return null;
        Container value = containers.get(key.key);
        return value != null && same(value.filled, key) ? value : null;
    }

    boolean sameFluids(GregTechFluidFacts other) {
        if (fluids.size() != other.fluids.size()) return false;
        for (Map.Entry<String, Fluid> entry : fluids.entrySet()) if (other.fluids.get(entry.getKey()) != entry.getValue()) return false;
        return true;
    }
    boolean sameFacts(GregTechFluidFacts other) {
        if (!sameFluids(other) || !rejected.equals(other.rejected) || containers.size() != other.containers.size()) return false;
        for (Map.Entry<String, Container> entry : containers.entrySet()) {
            Container value = other.containers.get(entry.getKey());
            if (value == null || !entry.getValue().same(value)) return false;
        }
        return true;
    }

    static final class Value {
        final String name;
        final Fluid reference;
        final SemanticValue tag;
        final int amount;
        private Value(String name, Fluid reference, SemanticValue tag, int amount) {
            this.name = name; this.reference = reference; this.tag = tag; this.amount = amount;
        }
        SemanticValue semantic() {
            SemanticValue result = SemanticValue.properties(SemanticValue.property("fluid", SemanticValue.text(name)),
                SemanticValue.property("amount", SemanticValue.intValue(amount)));
            return tag == null ? result : SemanticFields.with(result, "tag", tag);
        }
        boolean sameKind(Value other) { return reference == other.reference && name.equals(other.name) && Objects.equals(tag, other.tag); }
    }
    static final class Container {
        final MaterialContainer.Key filled, empty;
        final Value fluid;
        private Container(MaterialContainer.Key filled, MaterialContainer.Key empty, Value fluid) { this.filled = filled; this.empty = empty; this.fluid = fluid; }
        private boolean same(Container other) { return GregTechFluidFacts.same(filled, other.filled) && GregTechFluidFacts.same(empty, other.empty)
            && fluid.amount == other.fluid.amount && fluid.sameKind(other.fluid); }
        ItemStack remainder() throws IOException {
            ItemStack result = ForgeStoredItems.restore(empty, 1);
            if (result == null) throw gap("固定容器余物失去完整恢复能力");
            return result;
        }
    }
    private static MaterialContainer.Key exactItem(ItemStack item) throws IOException {
        // 先取得完整单件键，原注册数量资格由调用方记录为该键的局部拒绝原因。
        ItemStack single = item.copy(); single.stackSize = 1;
        MaterialContainer.Key result = ForgeStoredItems.key(single);
        if (result == null || ForgeStoredItems.restore(result, 1) == null) throw gap("容器物品缺少完整身份与余物恢复能力");
        return result;
    }
    static boolean same(MaterialContainer.Key a, MaterialContainer.Key b) {
        return a == null || b == null ? a == b : a.key.equals(b.key) && a.identity.equals(b.identity) && a.damage == b.damage
            && java.util.Arrays.equals(a.tag(), b.tag());
    }
    private static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
