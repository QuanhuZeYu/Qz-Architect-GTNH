package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDecayModeProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 精确叶持有自己的策略名，不把两个策略错误映射成两张配方表。 */
final class GregTechDecayModeFacts {
    static final String TYPE = "gregtech.common.tileentities.machines.multi.MTEDecayWarehouse", ROOT = "machineMode";
    private static final String MULTI = "gregtech.api.metatileentity.implementations.MTEMultiBlockBase";
    private GregTechDecayModeFacts() {}
    static boolean matches(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    static ForgeBlockContent.HostEncodingGap gap(String problem) { return new ForgeBlockContent.HostEncodingGap("衰变仓模式：" + problem); }
    static int code(SemanticValue value) throws IOException {
        String problem = GregTechDecayModeProfile.INSTANCE.validate(value); if (!problem.isEmpty()) throw gap(problem);
        return GregTechDecayModeProfile.NORMAL.equals(SemanticFields.text(value, "mode")) ? 0 : 1;
    }
    static SemanticValue value(int mode) throws IOException {
        if (mode != 0 && mode != 1) throw gap("原生 machineMode 超出两个已声明策略，保留原根");
        return GregTechDecayModeProfile.values(mode == 0 ? GregTechDecayModeProfile.NORMAL : GregTechDecayModeProfile.EXPORTING);
    }
    static final class SourceFacts {
        final Class<?> type;
        final GregTechMetaFacts.Registry registry;
        final GregTechMetaFacts.Carrier carrier;
        final Method save, get, supports, size;
        final Field inventory;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            if (!matches(prototype)) throw gap("未声明的精确叶"); type = prototype.getClass();
            if (!"gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase".equals(type.getSuperclass().getName())) throw gap("直接父类变化");
            registry = GregTechMetaFacts.registry(prototype, TYPE, 15751, "multimachine.decay-warehouse", "衰变仓模式");
            carrier = GregTechMetaFacts.carrier(type);
            save = method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
            get = method(type, "getMachineMode", MULTI, int.class);
            supports = method(type, "supportsMachineModeSwitch", TYPE, boolean.class);
            inventory = field(type, "mInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
            size = GregTechInventoryAbi.size(type, GregTechMetaFacts.COMMON);
            shape(prototype);
            if (!value(0).equals(configuration(prototype))) throw gap("原型模式构造默认变化");
        }
        void shape(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type || !Boolean.TRUE.equals(call(supports, meta)) || !Integer.valueOf(2).equals(call(size, meta))) throw gap("精确叶、模式支持或两槽布局变化");
            Object items = read(inventory, meta); if (!(items instanceof ItemStack[]) || ((ItemStack[]) items).length != 2) throw gap("普通两槽 backing 变化");
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            registry.published("衰变仓模式");
            if (definition == null || definition.prototype() != registry.prototype || definition.id != registry.id) throw gap("固定用途身份变化");
            Object actual = meta == null ? registry.prototype : meta; shape(actual);
            if (!registry.canonical.equals(call(registry.name, actual))) throw gap("命名身份变化");
            carrier.present(actual, registry.id, definition.baseType, true, "衰变仓模式");
        }
        SemanticValue capture(NBTTagCompound raw) throws IOException {
            // 持久保存必写 machineMode；坏来源缺根不猜构造默认。
            if (raw == null || !raw.hasKey(ROOT, 3)) throw gap("来源缺少完整 machineMode INT");
            return value(raw.getInteger(ROOT));
        }
        NBTTagCompound saved(Object meta) throws IOException { shape(meta); NBTTagCompound raw = new NBTTagCompound(); call(save, meta, raw); return raw; }
        SemanticValue configuration(Object meta) throws IOException {
            SemanticValue current = value((Integer) call(get, meta));
            if (!current.equals(capture(saved(meta)))) throw gap("正常 getter 与保存根不一致"); return current;
        }
    }
    static final class Operations {
        final SourceFacts source;
        final Method set;
        final Method cache;
        final GregTechDecayWarehouseResourceFacts.SourceFacts paid;
        Operations(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; set = method(source.type, "setMachineMode", MULTI, void.class, int.class);
            cache = method(source.type, "getSingleRecipeCheck", MULTI, nativeClass("gregtech.api.recipe.check.SingleRecipeCheck", source.type.getClassLoader()));
            paid = new GregTechDecayWarehouseResourceFacts.SourceFacts(source.registry.prototype);
        }
        void preflight(Object meta, SemanticValue target) throws IOException {
            code(target); if (meta == null) return;
            source.shape(meta);
            if (!target.equals(source.configuration(meta)) && call(cache, meta) != null) throw gap("正常 setter 会清理现存配方锁缓存，保留现场");
        }
        void apply(Object meta, SemanticValue target) throws IOException {
            preflight(meta, target); if (target.equals(source.configuration(meta))) return;
            NBTTagCompound before = source.saved(meta); before.removeTag(ROOT);
            ItemStack[] backing = (ItemStack[]) read(source.inventory, meta); ItemStack[] slots = backing.clone();
            NBTTagCompound paidBefore = paid.snapshot(meta);
            Object isotope = read(paid.isotope, meta), product = read(paid.product, meta), pending = read(paid.pending, meta);
            Object lock = call(cache, meta);
            call(set, meta, code(target));
            NBTTagCompound after = source.saved(meta); after.removeTag(ROOT);
            if (!before.equals(after)) throw new IOException("衰变仓正常模式 setter 改变了 machineMode 之外的持久字段");
            if (read(source.inventory, meta) != backing) throw new IOException("衰变仓模式 setter 替换普通两槽 backing");
            for (int slot = 0; slot < slots.length; slot++) if (backing[slot] != slots[slot]) throw new IOException("衰变仓模式 setter 替换普通槽引用");
            if (!paidBefore.equals(paid.snapshot(meta)) || read(paid.isotope, meta) != isotope || read(paid.product, meta) != product || read(paid.pending, meta) != pending || call(cache, meta) != lock)
                throw new IOException("衰变仓模式 setter 改变已付模板、分数余额、FIFO 或配方锁引用");
            if (!target.equals(source.configuration(meta))) throw new IOException("衰变仓正常模式 setter 读回不符");
            // scheduleRecipeCheckImmediate 是原生 setter 的正常派生通知；共同入口发布 dirty/update。
        }
    }
}
