package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechModernTurbineResourceProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 来源与重载 ABI 分开冻结；从不 load 来源、写 holder 或模拟提取转子。 */
final class GregTechModernTurbineResourceFacts {
    static final String ROOT = GregTechModernTurbineResourceProfile.HOLDER;
    static final String PREFIX = "gregtech.common.tileentities.machines.multi.xlturbines.", BASE = PREFIX + "MTEXLTurbineBase";
    private static final String HANDLER = "com.cleanroommc.modularui.utils.item.ItemStackHandler",
        LIMITING = "com.cleanroommc.modularui.utils.item.LimitingItemStackHandler";
    private static final String[] LEAVES = { "MTEXLTurbineSteam", "MTEXLTurbineHPSteam", "MTEXLTurbineSCSteam", "MTEXLTurbineGas", "MTEXLTurbinePlasma" };
    private static final String[] NAMES = { "largerturbine", "largerhpturbine", "largerscturbine", "largergasturbine", "largerplasmaturbine" };
    private GregTechModernTurbineResourceFacts() {}
    static int index(Object prototype) {
        if (prototype != null) for (int i = 0; i < LEAVES.length; i++)
            if ((PREFIX + LEAVES[i]).equals(prototype.getClass().getName())) return i;
        return -1;
    }
    static ForgeBlockContent.HostEncodingGap gap(String problem) { return new ForgeBlockContent.HostEncodingGap("现代 XL 转子容器：" + problem); }
    static NBTTagCompound emptyHolder() {
        NBTTagCompound holder = new NBTTagCompound(); holder.setInteger("Size", 12); holder.setTag("Items", new NBTTagList()); return holder;
    }
    /** 合法空态遵循原生十二空槽；非空或畸形原根完整投影，原始证据另行保留。 */
    static SemanticValue resource(NBTTagCompound raw) throws IOException {
        if (raw == null) throw gap("来源 NBT 缺席");
        if (!raw.hasKey(ROOT)) return GregTechModernTurbineResourceProfile.resources(ForgeSemanticNbt.project(emptyHolder()));
        try { requireEmptySource(raw); }
        catch (ForgeBlockContent.HostEncodingGap invalid) {
            // 非空或坏布局保留完整 typed 原根，缺口由 captureResourceResult 单独交付。
            return GregTechModernTurbineResourceProfile.resources(ForgeSemanticNbt.project(raw.getTag(ROOT)));
        }
        // 合法空态按原生语义规范为十二空槽，避免缺 Size/Items 与现场完整保存值发生假冲突。
        // 完整原始 root 仍由 properties + retainsSourceEvidence 保留；此处不写现场。
        return GregTechModernTurbineResourceProfile.resources(ForgeSemanticNbt.project(emptyHolder()));
    }
    static void requireEmptySource(NBTTagCompound raw) throws IOException {
        if (raw == null) throw gap("来源 NBT 缺席");
        if (!raw.hasKey(ROOT)) return;
        if (!raw.hasKey(ROOT, 10)) throw gap("turbineHolder 不是 compound，保留原根");
        requireEmptyHolder(raw.getCompoundTag(ROOT));
    }
    static void requireEmptyHolder(NBTTagCompound holder) throws IOException {
        if (holder.hasKey("Size") && (!holder.hasKey("Size", 3) || holder.getInteger("Size") != 12))
            throw gap("Size 必须为 INT 12，保留原布局");
        if (!holder.hasKey("Items")) return;
        if (!holder.hasKey("Items", 9)) throw gap("Items 必须为 COMPOUND LIST");
        NBTTagList items = (NBTTagList) holder.getTag("Items");
        // 原生空 NBTTagList 的 element_type 为 END；非空列表必须精确为 COMPOUND。
        int element = items.func_150303_d();
        if (element != 10 && !(element == 0 && items.tagCount() == 0)) throw gap("Items 元素类型不是 COMPOUND");
        boolean[] seen = new boolean[12];
        for (int i = 0; i < items.tagCount(); i++) {
            NBTTagCompound item = items.getCompoundTagAt(i);
            if (!item.hasKey("Slot", 3)) throw gap("Slot 必须为 INT，保留完整条目");
            int slot = item.getInteger("Slot");
            if (slot < 0 || slot >= 12 || seen[slot]) throw gap("Slot 越界或重复，保留完整条目");
            seen[slot] = true;
            if (!item.hasKey("Count", 3) || item.getInteger("Count") != 1) throw gap("Count 必须为 INT 1，保留原数量与完整条目");
        }
        if (items.tagCount() != 0) throw gap("独立容器非空，完整资源已保留，尚无转子供取能力");
    }
    static final class SourceFacts {
        final Class<?> type, holderType;
        final GregTechMetaFacts.Registry registry;
        final GregTechMetaFacts.Carrier carrier;
        final Field holder;
        final Method slots, stack, serialize, limit, save;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            int index = index(prototype); if (index < 0) throw gap("未声明的精确叶");
            type = prototype.getClass();
            if (!BASE.equals(type.getSuperclass().getName())) throw gap("精确直接父类变化");
            registry = GregTechMetaFacts.registry(prototype, PREFIX + LEAVES[index], 15519 + index, "multimachine." + NAMES[index], "现代 XL");
            carrier = GregTechMetaFacts.carrier(type);
            holderType = nativeClass(LIMITING, type.getClassLoader());
            if (!HANDLER.equals(holderType.getSuperclass().getName())) throw gap("holder 直接父类变化");
            holder = field(type, ROOT, BASE, holderType);
            if (!Modifier.isFinal(holder.getModifiers())) throw gap("holder 不再是 final 字段");
            slots = method(holderType, "getSlots", HANDLER, int.class);
            stack = method(holderType, "getStackInSlot", HANDLER, ItemStack.class, int.class);
            serialize = method(holderType, "serializeNBT", HANDLER, NBTTagCompound.class);
            limit = method(holderType, "getSlotLimit", LIMITING, int.class, int.class);
            save = method(type, "saveNBTData", BASE, void.class, NBTTagCompound.class);
            snapshot(prototype);
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            registry.published("现代 XL");
            if (definition == null || definition.prototype() != registry.prototype || definition.id != registry.id) throw gap("固定用途身份变化");
            Object actual = meta == null ? registry.prototype : meta;
            if (actual.getClass() != type || !registry.canonical.equals(call(registry.name, actual))) throw gap("精确运行身份变化");
            carrier.present(actual, registry.id, definition.baseType, true, "现代 XL");
        }
        NBTTagCompound snapshot(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type) throw gap("精确运行类变化");
            Object actual = read(holder, meta);
            if (actual == null || actual.getClass() != holderType || !Integer.valueOf(12).equals(call(slots, actual))) throw gap("现场 holder 必须为真实十二槽");
            NBTTagCompound expected = emptyHolder(); NBTTagList entries = new NBTTagList();
            for (int slot = 0; slot < 12; slot++) {
                if (!Integer.valueOf(1).equals(call(limit, actual, slot))) throw gap("现场槽 limit 变化");
                ItemStack item = (ItemStack) call(stack, actual, slot);
                if (item != null) {
                    NBTTagCompound entry = new NBTTagCompound(); item.copy().writeToNBT(entry);
                    entry.setInteger("Slot", slot); entry.setInteger("Count", item.stackSize); entries.appendTag(entry);
                }
            }
            expected.setTag("Items", entries);
            NBTTagCompound serialized = (NBTTagCompound) call(serialize, actual);
            if (serialized == null || !ForgeSemanticNbt.project(expected).equals(ForgeSemanticNbt.project(serialized))) throw gap("公开槽内容与 serializeNBT 不一致");
            return (NBTTagCompound) serialized.copy();
        }
        /** 来源观察仅核公开 holder 与真实保存原根一致，非空资源由所属捕获单独保留并报告 gap。 */
        NBTTagCompound observeLive(Object meta) throws IOException {
            NBTTagCompound observed = snapshot(meta), raw = new NBTTagCompound();
            call(save, meta, raw);
            if (!raw.hasKey(ROOT, 10) || !ForgeSemanticNbt.project(observed).equals(ForgeSemanticNbt.project(raw.getTag(ROOT)))) throw gap("真实 save 原根与现场 holder 不一致");
            return raw;
        }
        void requireEmptyLive(Object meta) throws IOException {
            requireEmptySource(observeLive(meta));
        }
        void requireTarget(SemanticValue state) throws IOException {
            SemanticValue value = SemanticFields.get(SemanticFields.get(state, "resources"), ROOT);
            if (value == null) throw gap("目标缺少完整 holder 资源");
            NBTTagCompound restored;
            try { restored = ForgeSemanticNbt.compound(value); }
            catch (IOException invalid) { throw gap("目标 holder 资源不是可恢复 compound"); }
            if (!value.equals(ForgeSemanticNbt.project(restored))) throw gap("目标 holder typed NBT 无法无损往返");
            requireEmptyHolder(restored);
            SemanticValue evidence = SemanticFields.get(SemanticFields.get(state, "properties"), ROOT);
            if (evidence != null) {
                try { restored = ForgeSemanticNbt.compound(evidence); }
                catch (IOException invalid) { throw gap("目标保留原根不是 compound"); }
                requireEmptyHolder(restored);
            }
        }
    }
    static final class OperationFacts {
        final SourceFacts source;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source;
            method(source.type, "loadNBTData", BASE, void.class, NBTTagCompound.class);
            source.requireEmptyLive(source.registry.prototype);
        }
        void requireEmpty(Object meta) throws IOException { source.requireEmptyLive(meta); }
    }
}
