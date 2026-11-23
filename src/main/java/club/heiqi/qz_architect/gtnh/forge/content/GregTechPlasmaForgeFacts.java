package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPlasmaForgeProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 精确1004的来源与正常配置；运行优惠及bridge租约均只读。 */
final class GregTechPlasmaForgeFacts {
    static final String TYPE = "gregtech.common.tileentities.machines.multi.MTEPlasmaForge";
    static final String CANONICAL = "multimachine.plasmaforge";
    static final String EXTENDED = "gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase";
    private GregTechPlasmaForgeFacts() {}
    static boolean matches(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    static ForgeBlockContent.HostEncodingGap gap(String detail) { return new ForgeBlockContent.HostEncodingGap("GT等离子锻炉：" + detail); }
    static SemanticValue checked(SemanticValue value) throws IOException {
        String problem = GregTechPlasmaForgeProfile.INSTANCE.validate(value);
        if (!problem.isEmpty()) throw gap(problem); return value;
    }
    static SemanticValue decode(NBTTagCompound raw) throws IOException {
        if (raw == null) throw gap("来源NBT缺席");
        for (String root : GregTechPlasmaForgeProfile.INSTANCE.sourceFields())
            if (raw.hasKey(root) && !raw.hasKey(root, 99)) throw gap(root + "不是原生数值读入口可读类型");
        // catalystType缺根沿原生hasKey分支保构造1；convergence缺根原生false。
        return checked(GregTechPlasmaForgeProfile.values(raw.getBoolean("convergence"), raw.hasKey("catalystType") ? raw.getInteger("catalystType") : 1));
    }
    static Field field(Class<?> type, String name, Class<?> valueType, boolean privateField) throws ReflectiveOperationException, IOException {
        Field field = type.getDeclaredField(name); int flags = field.getModifiers();
        if (!TYPE.equals(type.getName()) || field.getType() != valueType || Modifier.isStatic(flags) || Modifier.isFinal(flags)
            || (privateField ? !Modifier.isPrivate(flags) : !Modifier.isPublic(flags))) throw gap(name + "只读字段ABI变化");
        field.setAccessible(true); return field;
    }
    static final class Source {
        final Class<?> type; final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final Field convergence, catalyst, running, discount, lease, bridges;
        final Method getConvergence, getCatalyst, save, slots, active;
        Source(Object prototype) throws ReflectiveOperationException, IOException {
            type = prototype.getClass();
            if (!TYPE.equals(type.getName()) || !EXTENDED.equals(type.getSuperclass().getName())) throw gap("精确类或Extended直接父链变化");
            registry = GregTechMetaFacts.registry(prototype, TYPE, 1004, CANONICAL, "等离子锻炉");
            carrier = GregTechMetaFacts.carrier(type);
            active = method(carrier.carrierType, "isActive", GregTechMetaFacts.BASE, boolean.class);
            convergence = field(type, "convergence", boolean.class, true);
            catalyst = field(type, "catalystTypeForRecipesWithoutCatalyst", int.class, true);
            running = field(type, "running_time", long.class, true); discount = field(type, "discount", double.class, true);
            lease = field(type, "bridgeLease", nativeClass("gregtech.common.data.GTCoilTracker$MultiCoilLease", type.getClassLoader()), true);
            bridges = field(type, "bridges", nativeClass("it.unimi.dsi.fastutil.longs.LongArrayList", type.getClassLoader()), false);
            getConvergence = method(type, "getConvergenceStatus", TYPE, boolean.class);
            getCatalyst = method(type, "getCatalystTypeForRecipesWithoutCatalyst", TYPE, int.class);
            save = method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
            slots = GregTechInventoryAbi.size(type, GregTechMetaFacts.COMMON);
            shape(prototype); noLease(prototype);
            if (!GregTechPlasmaForgeProfile.values(false, 1).equals(configuration(prototype))) throw gap("固定原型配置缺省变化");
        }
        void shape(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type || !Integer.valueOf(2).equals(call(slots, meta))) throw gap("精确现场类或两槽布局变化");
            if (!(read(bridges, meta) instanceof List)) throw gap("bridge坐标缓存容器变化");
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            registry.published("等离子锻炉");
            if (definition == null || definition.prototype() != registry.prototype || definition.id != 1004) throw gap("固定Definition身份变化");
            Object actual = meta == null ? registry.prototype : meta; shape(actual);
            if (!CANONICAL.equals(call(registry.name, actual))) throw gap("运行canonical变化");
            carrier.present(actual, 1004, definition.baseType, true, "等离子锻炉");
        }
        void noLease(Object meta) throws IOException {
            shape(meta);
            if (read(lease, meta) != null) throw gap("存在真实bridge租约，当前不能捕获为可重建资源、改配置、移除或重载");
        }
        NBTTagCompound saved(Object meta) throws IOException { shape(meta); NBTTagCompound raw = new NBTTagCompound(); call(save, meta, raw); return raw; }
        SemanticValue configuration(Object meta) throws IOException {
            shape(meta); boolean convergenceValue = (Boolean) call(getConvergence, meta); int catalystValue = (Integer) call(getCatalyst, meta);
            if (!Boolean.valueOf(convergenceValue).equals(read(convergence, meta)) || !Integer.valueOf(catalystValue).equals(read(catalyst, meta))) throw gap("配置getter与只读字段不一致");
            SemanticValue result = checked(GregTechPlasmaForgeProfile.values(convergenceValue, catalystValue)); NBTTagCompound raw = saved(meta);
            if (!raw.hasKey("convergence", 1) || !raw.hasKey("catalystType", 3) || !result.equals(decode(raw))) throw gap("配置getter与原生save不一致");
            return result;
        }
    }
    static final class Operations {
        final Source source; final Method setConvergence, setCatalyst, load, inventory, owner, controllerSlot, matrixStack;
        final Field matrixEntry; final Object matrix;
        Operations(Source source) throws ReflectiveOperationException, IOException {
            this.source = source;
            setConvergence = method(source.type, "setConvergenceStatus", TYPE, void.class, boolean.class);
            setCatalyst = method(source.type, "setCatalystTypeForRecipesWithoutCatalyst", TYPE, void.class, int.class);
            load = method(source.type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
            inventory = method(source.type, "getRealInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
            owner = method(source.carrier.carrierType, "getOwnerUuid", GregTechMetaFacts.BASE, UUID.class);
            controllerSlot = method(source.type, "getControllerSlot", "gregtech.api.metatileentity.implementations.MTEMultiBlockBase", ItemStack.class);
            Class<?> itemList = nativeClass("gregtech.api.enums.ItemList", source.type.getClassLoader());
            matrixEntry = staticField(itemList, "Transdimensional_Alignment_Matrix", itemList.getName(), itemList);
            if (!Modifier.isFinal(matrixEntry.getModifiers())) throw gap("矩阵ItemList声明可变");
            matrix = read(matrixEntry, null);
            matrixStack = method(itemList, "get", itemList.getName(), ItemStack.class, long.class, Object[].class);
            if (matrix == null || !(call(matrixStack, matrix, 1L, new Object[0]) instanceof ItemStack)) throw gap("矩阵原注册物品缺席");
        }
        void preflight(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue wanted) throws IOException {
            checked(wanted); source.require(definition, meta); if (meta == null) return;
            source.carrier.live(meta, 1004, definition.baseType, true, "锻炉正常配置");
            SemanticValue current = source.configuration(meta); source.noLease(meta);
            // 生产GUI左键切换要求控制器槽中有超维度对齐矩阵；右键催化剂面板不要求此门槛。
            if (GregTechPlasmaForgeProfile.convergence(current) != GregTechPlasmaForgeProfile.convergence(wanted)) {
                ItemStack held = (ItemStack) call(controllerSlot, meta), expected = (ItemStack) call(matrixStack, matrix, 1L, new Object[0]);
                if (read(matrixEntry, null) != matrix || held == null || expected == null || !held.isItemEqual(expected))
                    throw gap("切换收敛必须沿正常GUI要求，在真实控制器槽持有超维度对齐矩阵");
            }
            GregTechPlasmaForgeResourceFacts.requireColdLive(source, meta);
        }
        void apply(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue wanted) throws IOException {
            preflight(definition, meta, wanted); if (meta == null) throw gap("正常配置缺少MTE");
            SemanticValue current = source.configuration(meta); if (current.equals(wanted)) return;
            TileEntity tile = source.carrier.live(meta, 1004, definition.baseType, true, "锻炉正常配置");
            Object previousOwner = call(owner, tile), bridgeBacking = read(source.bridges, meta);
            List<?> bridgeContents = new ArrayList<>((List<?>) bridgeBacking);
            ItemStack[] backing = (ItemStack[]) call(inventory, meta);
            if (backing == null || backing.length != 2) throw gap("真实库存布局变化");
            ItemStack[] references = backing.clone(), copies = new ItemStack[backing.length];
            for (int i = 0; i < copies.length; i++) copies[i] = backing[i] == null ? null : backing[i].copy();
            NBTTagCompound before = nonConfiguration(source.saved(meta));
            // 原生关闭收敛会deactivateBridgeLease；只对真实差异调用，不以私写绕过副作用。
            if (GregTechPlasmaForgeProfile.catalyst(current) != GregTechPlasmaForgeProfile.catalyst(wanted)) call(setCatalyst, meta, GregTechPlasmaForgeProfile.catalyst(wanted));
            if (GregTechPlasmaForgeProfile.convergence(current) != GregTechPlasmaForgeProfile.convergence(wanted)) call(setConvergence, meta, GregTechPlasmaForgeProfile.convergence(wanted));
            if (source.carrier.live(meta, 1004, definition.baseType, true, "锻炉配置回证") != tile
                || !java.util.Objects.equals(previousOwner, call(owner, tile)) || call(inventory, meta) != backing
                || read(source.bridges, meta) != bridgeBacking || !bridgeContents.equals(bridgeBacking)) throw gap("正常setter改变载体、owner、库存或bridge缓存引用内容");
            for (int i = 0; i < copies.length; i++) if (backing[i] != references[i] || !ItemStack.areItemStacksEqual(copies[i], backing[i])) throw gap("正常setter改变槽引用或完整实物");
            source.noLease(meta); GregTechPlasmaForgeResourceFacts.requireColdLive(source, meta);
            if (!before.equals(nonConfiguration(source.saved(meta))) || !wanted.equals(source.configuration(meta))) throw gap("正常setter改变非配置存档或目标回证不符");
        }
        private NBTTagCompound nonConfiguration(NBTTagCompound tag) { tag.removeTag("convergence"); tag.removeTag("catalystType"); return tag; }
    }
}
