package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLensProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 固定原型与原生fresh构造各自的backing；公开库存仅暴露透镜槽，不能用它推断数组长度。 */
final class GregTechLensCodec {
    static final String HOUSING = "gregtech.common.tileentities.machines.multi.purification.MTEHatchLensHousing";
    static final String INDICATOR = "gregtech.common.tileentities.machines.multi.purification.MTEHatchLensIndicator";
    static final String TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock";
    static boolean supported(Object value) { return value != null && (HOUSING.equals(value.getClass().getName()) || INDICATOR.equals(value.getClass().getName())); }
    /** 静态外观只固定注册身份、等级与底座；库存、载体和新机工厂另行准入。 */
    static final class SourceFacts {
        final Object prototype; final Class<?> type; final boolean housing;
        final GregTechMetaFacts.Registry registry; final Field tier; final Method metadata;
        final int baseMetadata; final GregTechLensBinding.AppearanceFacts appearance;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass(); housing = HOUSING.equals(type.getName());
            int id = housing ? 9410 : 9411;
            registry = GregTechMetaFacts.registry(prototype, housing ? HOUSING : INDICATOR, id, GregTechLensProfile.machine(id), "透镜仓");
            tier = field(type, "mTier", TIERED, byte.class);
            if (!java.lang.reflect.Modifier.isFinal(tier.getModifiers()) || ((Number) read(tier, prototype)).intValue() != 8)
                throw gap("透镜仓固定等级变化");
            metadata = method(type, "getTileEntityBaseType", TIERED, byte.class);
            baseMetadata = ((Number) call(metadata, prototype)).intValue();
            appearance = new GregTechLensBinding.AppearanceFacts(8, housing);
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            registry.published("透镜仓");
            if (definition == null || definition.prototype() != prototype || definition.id != registry.id || definition.baseType != baseMetadata
                || definition.pipe || !registry.canonical.equals(definition.nativeCanonical)) throw gap("透镜仓固定用途变化");
        }
    }
    static final class Facts {
        final SourceFacts source;
        final Object prototype; final Class<?> type; final boolean housing;
        final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final Method real, metadata, size; final Field tier;
        final int baseMetadata, prototypeSlots, slots;
        final Set<Integer> hidden;
        Facts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; prototype = source.prototype; type = source.type; housing = source.housing;
            registry = source.registry; tier = source.tier; metadata = source.metadata;
            carrier = GregTechMetaFacts.carrier(type);
            real = method(type, "getRealInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
            size = GregTechInventoryAbi.size(type, housing ? HOUSING : GregTechMetaFacts.COMMON);
            baseMetadata = source.baseMetadata;
            if (((Number) read(tier, prototype)).intValue() != source.appearance.tier || !(prototype instanceof IInventory)) throw gap("透镜仓等级或库存接口变化");
            Method create = method(type, "newMetaEntity", type.getName(), nativeClass(housing ? GregTechMetaFacts.META : GregTechMetaFacts.MTE), nativeClass(GregTechMetaFacts.TILE));
            // 已核两型工厂只new本类，不接世界；Housing的tier构造与原型单槽构造分开冻结。
            Object fresh = call(create, prototype, (Object) null);
            if (fresh == null || fresh.getClass() != type) throw gap("透镜仓原生构造未返回精确本体");
            ItemStack[] original = (ItemStack[]) call(real, prototype), installed = (ItemStack[]) call(real, fresh);
            if (original == null || installed == null) throw gap("透镜仓真实库存缺席");
            prototypeSlots = original.length; slots = installed.length;
            if (housing ? prototypeSlots < 1 || slots < 1 : prototypeSlots != 0 || slots != 0) throw gap("透镜仓真实槽数不符");
            Set<Integer> excluded = new HashSet<>(); for (int slot = housing ? 1 : 0; slot < slots; slot++) excluded.add(slot);
            hidden = Collections.unmodifiableSet(excluded);
            shape(prototype); shape(fresh);
            if (housing && ((Number) call(method(type, "getCircuitSlot", HOUSING, int.class), prototype)).intValue() != -1) throw gap("透镜仓不应有电路槽");
            if (housing && Boolean.TRUE.equals(call(method(type, "allowSelectCircuit", HOUSING, boolean.class), prototype))) throw gap("透镜仓电路选择能力变化");
            if (!housing) method(type, "initDefaultModes", INDICATOR, void.class, NBTTagCompound.class);
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            source.definition(definition);
        }
        IInventory shape(Object value) throws IOException {
            if (value == null || value.getClass() != type
                || ((Number) read(tier, value)).intValue() != 8 || ((Number) call(metadata, value)).intValue() != baseMetadata) throw gap("透镜仓本体形状变化");
            ItemStack[] items = (ItemStack[]) call(real, value);
            if (items == null || items.length != (value == prototype ? prototypeSlots : slots) || ((Number) call(size, value)).intValue() != (housing ? 1 : 0)) throw gap("透镜仓公开或backing布局变化");
            return (IInventory) value;
        }
        TileEntity present(Object value) throws IOException { shape(value); return carrier.present(value, registry.id, baseMetadata, value == prototype, "透镜仓"); }
        IInventory inventory(ForgeGregTechMachines.Definition definition, Object value, TileEntity tile) throws IOException {
            definition(definition); IInventory items = shape(value);
            if (carrier.live(value, registry.id, baseMetadata, false, "透镜仓") != tile) throw gap("透镜仓库存载体变化");
            return items;
        }
        void source(NBTTagCompound source, int count) throws IOException {
            if (count != slots) throw gap("透镜仓来源槽数变化");
            // 两型均不是流体容器；运行红石信号没有自有持久根，不作为玩家配置抄回。
            if (source.hasKey("mFluid")) throw gap("透镜仓来源含非本地流体");
        }
    }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
