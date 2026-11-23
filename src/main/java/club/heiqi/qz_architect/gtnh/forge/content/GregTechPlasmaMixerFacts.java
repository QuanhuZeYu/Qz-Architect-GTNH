package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.UUID;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPlasmaMixerProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 精确1006的来源、正常setter与独立容量事实；私字段仅只读。 */
final class GregTechPlasmaMixerFacts {
    static final String TYPE = "gregtech.common.tileentities.machines.multi.MTETranscendentPlasmaMixer";
    static final String CANONICAL = "multimachine.transcendentplasmamixer";
    private static final String ENHANCED = "gregtech.api.metatileentity.implementations.MTEEnhancedMultiBlockBase";
    private GregTechPlasmaMixerFacts() {}
    static boolean matches(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    static ForgeBlockContent.HostEncodingGap gap(String detail) { return new ForgeBlockContent.HostEncodingGap("GT超越混合机：" + detail); }
    static SemanticValue checked(SemanticValue value) throws IOException {
        String problem = GregTechPlasmaMixerProfile.INSTANCE.validate(value);
        if (!problem.isEmpty()) throw gap(problem);
        return value;
    }
    static SemanticValue decode(NBTTagCompound raw) throws IOException {
        if (raw == null) throw gap("来源NBT缺席");
        if (raw.hasKey("eMultiplier") && !raw.hasKey("eMultiplier", 99)) throw gap("eMultiplier不是原生getInteger可读数值类型");
        // 原生load无缺根默认：缺席读0；不借构造1归一旧存档。
        return checked(GregTechPlasmaMixerProfile.values(raw.getInteger("eMultiplier")));
    }
    private static Field multiplierField(Class<?> type) throws ReflectiveOperationException, IOException {
        if (!TYPE.equals(type.getName()) || !ENHANCED.equals(type.getSuperclass().getName())) throw gap("精确类或直接Enhanced父链变化");
        Field field = type.getDeclaredField("multiplier"); int flags = field.getModifiers();
        if (field.getType() != int.class || !Modifier.isPrivate(flags) || Modifier.isStatic(flags) || Modifier.isFinal(flags)) throw gap("multiplier只读字段ABI变化");
        field.setAccessible(true); return field;
    }
    /** 容量不消费Profile，固定私字段/公开倍率/原生并行三方只读资格供Derived分派。 */
    static final class Capacity {
        final Class<?> type; final Field multiplier; final Method getter, capacity;
        Capacity(Class<?> type) throws ReflectiveOperationException, IOException {
            this.type = type; multiplier = multiplierField(type);
            getter = method(type, "getMultiplier", TYPE, int.class);
            capacity = method(type, "getMaxParallelRecipes", TYPE, int.class);
        }
        int expected(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type) throw gap("容量现场精确类变化");
            int value = (Integer) read(multiplier, meta);
            if (value < 1 || !Integer.valueOf(value).equals(call(getter, meta)) || !Integer.valueOf(value).equals(call(capacity, meta)))
                throw gap("倍率只读字段、公开getter与原生并行结果不一致或超出玩家域");
            return value;
        }
    }
    static final class Source {
        final Class<?> type; final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final Field multiplier; final Method getter, save, slots;
        Source(Object prototype) throws ReflectiveOperationException, IOException {
            type = prototype.getClass(); multiplier = multiplierField(type);
            registry = GregTechMetaFacts.registry(prototype, TYPE, 1006, CANONICAL, "超越混合机");
            carrier = GregTechMetaFacts.carrier(type);
            getter = method(type, "getMultiplier", TYPE, int.class);
            save = method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
            slots = GregTechInventoryAbi.size(type, GregTechMetaFacts.COMMON);
            shape(prototype);
            if (!Integer.valueOf(1).equals(call(getter, prototype))) throw gap("固定原型倍率缺省不再为1");
        }
        void shape(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type || !Integer.valueOf(2).equals(call(slots, meta))) throw gap("精确运行类或两槽布局变化");
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            registry.published("超越混合机");
            if (definition == null || definition.prototype() != registry.prototype || definition.id != 1006) throw gap("固定Definition身份变化");
            Object actual = meta == null ? registry.prototype : meta; shape(actual);
            if (!CANONICAL.equals(call(registry.name, actual))) throw gap("运行canonical变化");
            carrier.present(actual, 1006, definition.baseType, true, "超越混合机");
        }
        NBTTagCompound saved(Object meta) throws IOException { NBTTagCompound raw = new NBTTagCompound(); call(save, meta, raw); return raw; }
        SemanticValue configuration(Object meta) throws IOException {
            shape(meta); int value = (Integer) call(getter, meta);
            if (!Integer.valueOf(value).equals(read(multiplier, meta))) throw gap("公开倍率与只读字段不一致");
            SemanticValue result = checked(GregTechPlasmaMixerProfile.values(value));
            NBTTagCompound raw = saved(meta);
            if (!raw.hasKey("eMultiplier", 3) || !result.equals(decode(raw))) throw gap("倍率公开getter与原生保存不符");
            return result;
        }
    }
    static final class Operations {
        final Source source; final Method setter, load, inventory, owner;
        Operations(Source source) throws ReflectiveOperationException, IOException {
            this.source = source;
            setter = method(source.type, "setMultiplier", TYPE, void.class, int.class);
            load = method(source.type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
            inventory = method(source.type, "getRealInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
            owner = method(source.carrier.carrierType, "getOwnerUuid", GregTechMetaFacts.BASE, UUID.class);
        }
        void preflight(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue wanted) throws IOException {
            checked(wanted); source.require(definition, meta);
            if (meta == null) return;
            source.carrier.live(meta, 1006, definition.baseType, true, "超越混合机正常配置");
            source.configuration(meta);
            // 生产GUI直接IntSyncValue.allowC2S绑定setter，未追加active或结构gate。
            // 权限和共同运行/资源保护继续由固定Snapshot及安装入口裁决。
        }
        void apply(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue wanted) throws IOException {
            preflight(definition, meta, wanted);
            if (meta == null) throw gap("正常配置缺少MTE");
            if (wanted.equals(source.configuration(meta))) return;
            TileEntity tile = source.carrier.live(meta, 1006, definition.baseType, true, "超越混合机正常配置");
            Object previousOwner = call(owner, tile);
            ItemStack[] backing = (ItemStack[]) call(inventory, meta);
            if (backing == null || backing.length != 2) throw gap("配置前真实库存布局变化");
            ItemStack[] references = backing.clone(), copies = new ItemStack[backing.length];
            for (int i = 0; i < copies.length; i++) copies[i] = backing[i] == null ? null : backing[i].copy();
            NBTTagCompound before = source.saved(meta); before.removeTag("eMultiplier");
            call(setter, meta, GregTechPlasmaMixerProfile.multiplier(wanted));
            if (source.carrier.live(meta, 1006, definition.baseType, true, "超越混合机配置回证") != tile
                || !java.util.Objects.equals(previousOwner, call(owner, tile)) || call(inventory, meta) != backing)
                throw gap("正常setter改变载体、owner或库存backing");
            for (int i = 0; i < copies.length; i++) if (backing[i] != references[i] || !ItemStack.areItemStacksEqual(copies[i], backing[i]))
                throw gap("正常setter改变库存引用或完整实物");
            NBTTagCompound after = source.saved(meta); after.removeTag("eMultiplier");
            if (!before.equals(after) || !wanted.equals(source.configuration(meta))) throw gap("正常setter改变非倍率存档或目标倍率回证不符");
        }
    }
}
