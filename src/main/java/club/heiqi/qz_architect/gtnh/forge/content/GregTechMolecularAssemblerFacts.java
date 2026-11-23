package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMolecularAssemblerProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMolecularAssemblerProfile.Network;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 只读私字段；公开FX setter是唯一配置写入口，绝不调用带刷盘副作用的MTE.save。 */
final class GregTechMolecularAssemblerFacts {
    static final String TYPE = "gregtech.common.tileentities.machines.multi.MTELargeMolecularAssembler", PROXY = "appeng.me.helpers.AENetworkProxy";
    private GregTechMolecularAssemblerFacts() {}
    static boolean matches(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    static ForgeBlockContent.HostEncodingGap gap(String detail) { return new ForgeBlockContent.HostEncodingGap("大型分子装配厂：" + detail); }
    static SemanticValue checked(SemanticValue value) throws IOException { String p = GregTechMolecularAssemblerProfile.INSTANCE.validate(value); if (!p.isEmpty()) throw gap(p); return value; }
    static SemanticValue decode(NBTTagCompound raw) throws IOException {
        if (raw == null || raw.hasKey(GregTechMolecularAssemblerProfile.ROOT) && !raw.hasKey(GregTechMolecularAssemblerProfile.ROOT, 1)) throw gap("FX来源需要原生BYTE");
        return GregTechMolecularAssemblerProfile.values(raw.getBoolean(GregTechMolecularAssemblerProfile.ROOT));
    }
    static SemanticValue network(NBTTagCompound raw) throws IOException {
        if (raw == null) throw gap("来源NBT缺席"); NBTTagCompound intent = new NBTTagCompound();
        if (raw.hasKey("proxy")) intent.setTag("proxy", raw.getTag("proxy").copy());
        return networkValue(intent, false, false);
    }
    private static SemanticValue networkValue(NBTTagCompound intent, boolean nodePresent, boolean ready) throws IOException {
        // 即时安装回证与原生保存：空proxy根和未建wrapper的无根意图都是无身份冷态。
        // 统一raw捕获/live观察的正本语义，原proxy存在性仍保在properties；不改变任何现场字段。
        boolean emptyProxy = intent.func_150296_c().size() == 1 && intent.hasKey("proxy", 10)
            && intent.getCompoundTag("proxy").hasNoTags();
        SemanticValue projected = !nodePresent && !ready && (intent.hasNoTags() || emptyProxy)
            ? SemanticValue.properties() : ForgeSemanticNbt.project(intent);
        return Network.values(projected, nodePresent, ready);
    }
    static void requireNetwork(SemanticValue value) throws IOException {
        String p = Network.INSTANCE.validate(value); if (!p.isEmpty()) throw gap(p);
        NBTTagCompound intent = ForgeSemanticNbt.compound(SemanticFields.get(value, "intent"));
        if (!ForgeSemanticNbt.project(intent).equals(SemanticFields.get(value, "intent"))) throw gap("网络typed意图不能无损往返");
        for (Object key : intent.func_150296_c()) if (!"proxy".equals(key)) throw gap("网络意图含未知字段");
        if (SemanticFields.get(value, "node_present").bits() != 0 || SemanticFields.get(value, "ready").bits() != 0
            || intent.hasKey("proxy") && (!intent.hasKey("proxy", 10) || !intent.getCompoundTag("proxy").hasNoTags())) throw gap("完整AE网络身份意图已保留，当前仅恢复无节点冷态");
    }
    static class SourceFacts {
        final Class<?> type, proxyType;
        final GregTechMetaFacts.Registry registry;
        final GregTechMetaFacts.Carrier carrier;
        final Method getter, nodeSave;
        final Field inventory, gridProxy, node, data, ready;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            if (!matches(prototype)) throw gap("未声明的精确叶"); type = prototype.getClass();
            if (!"gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase".equals(type.getSuperclass().getName())) throw gap("直接父类变化");
            registry = GregTechMetaFacts.registry(prototype, TYPE, 14101, "largemolecularassembler", "大型分子装配厂"); carrier = GregTechMetaFacts.carrier(type);
            getter = method(type, "isHiddenCraftingFX", TYPE, boolean.class);
            nodeSave = method(nativeClass("appeng.api.networking.IGridNode"), "saveToNBT", "appeng.api.networking.IGridNode", void.class, String.class, NBTTagCompound.class);
            inventory = declared(nativeClass(GregTechMetaFacts.COMMON), "mInventory", ItemStack[].class, Modifier.PUBLIC, true);
            proxyType = nativeClass(PROXY); gridProxy = declared(type, "gridProxy", proxyType, Modifier.PRIVATE, false);
            node = declared(proxyType, "node", nativeClass("appeng.api.networking.IGridNode"), Modifier.PRIVATE, false);
            data = declared(proxyType, "data", NBTTagCompound.class, Modifier.PRIVATE, false);
            ready = declared(proxyType, "isReady", boolean.class, Modifier.PRIVATE, false);
        }
        void require(ForgeGregTechMachines.Definition d, Object meta) throws IOException {
            registry.published("大型分子装配厂");
            if (d == null || d.prototype() != registry.prototype || d.id != registry.id) throw gap("固定用途身份变化");
            Object actual = meta == null ? registry.prototype : meta;
            if (actual.getClass() != type || !registry.canonical.equals(call(registry.name, actual))) throw gap("精确运行身份变化");
            carrier.present(actual, registry.id, d.baseType, true, "大型分子装配厂");
        }
        SemanticValue configuration(Object meta) throws IOException { if (meta == null || meta.getClass() != type) throw gap("精确运行类变化"); return GregTechMolecularAssemblerProfile.values((Boolean) call(getter, meta)); }
        SemanticValue networkLive(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type) throw gap("精确运行类变化"); Object proxy = read(gridProxy, meta);
            if (proxy == null) return networkValue(new NBTTagCompound(), false, false);
            if (proxy.getClass() != proxyType) throw gap("代理精确类型变化");
            NBTTagCompound intent = new NBTTagCompound(); Object delayed = read(data, proxy);
            if (delayed != null) intent.setTag("proxy", ((NBTTagCompound) delayed).copy());
            Object actualNode = read(node, proxy);
            if (actualNode != null) {
                NBTTagCompound saved = new NBTTagCompound();
                // 仅序列化既有node身份，绝不通过getProxy/getNode创建节点或调用MTE.save。
                call(nodeSave, actualNode, "proxy", saved);
                intent.setTag("node_identity", saved);
            }
            return networkValue(intent, actualNode != null, (Boolean) read(ready, proxy));
        }
        void requireNetworkLive(Object meta) throws IOException { requireNetwork(networkLive(meta)); }
        void networkTarget(SemanticValue state) throws IOException {
            requireNetwork(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles.values(state, Network.ID));
            SemanticValue raw = SemanticFields.get(state, "properties"); if (raw != null) requireNetwork(network(ForgeSemanticNbt.compound(raw)));
        }
    }
    static final class OperationFacts {
        final SourceFacts source; final Method setter, owner;
        final GregTechMolecularAssemblerResourceFacts.SourceFacts resources;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; setter = method(source.type, "setHiddenCraftingFX", TYPE, void.class, boolean.class);
            owner = method(source.carrier.carrierType, "getOwnerUuid", GregTechMetaFacts.BASE, java.util.UUID.class);
            method(source.type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
            method(source.type, "onRemoval", "gregtech.api.metatileentity.implementations.MTEMultiBlockBase", void.class);
            mapped(source.carrier.carrierType, "invalidate", "func_145843_s", GregTechMetaFacts.BASE, void.class);
            resources = new GregTechMolecularAssemblerResourceFacts.SourceFacts(source.registry.prototype);
        }
        void apply(ForgeGregTechMachines.Definition d, Object meta, SemanticValue wanted) throws IOException {
            checked(wanted); source.require(d, meta); source.requireNetworkLive(meta); resources.requireZeroLive(meta);
            if (wanted.equals(source.configuration(meta))) return;
            TileEntity tile = source.carrier.live(meta, 14101, d.baseType, true, "FX配置");
            Object priorOwner = call(owner, tile), backing = read(source.inventory, meta); ItemStack[] refs = ((ItemStack[]) backing).clone(), copies = new ItemStack[refs.length];
            for (int i = 0; i < refs.length; i++) copies[i] = refs[i] == null ? null : refs[i].copy();
            NBTTagCompound paid = resources.snapshot(meta); SemanticValue identity = source.networkLive(meta);
            call(setter, meta, SemanticFields.get(wanted, "hidden").bits() != 0);
            if (source.carrier.live(meta, 14101, d.baseType, true, "FX配置回证") != tile || !java.util.Objects.equals(priorOwner, call(owner, tile))
                || read(source.inventory, meta) != backing || !paid.equals(resources.snapshot(meta)) || !identity.equals(source.networkLive(meta))) throw gap("正常setter改变载体、归属、库存或任务/网络状态");
            ItemStack[] current = (ItemStack[]) backing;
            for (int i = 0; i < refs.length; i++) if (current[i] != refs[i] || !ItemStack.areItemStacksEqual(copies[i], current[i])) throw gap("正常setter改变普通库存实物或引用");
            if (!wanted.equals(source.configuration(meta))) throw gap("正常setter配置回证不符");
        }
    }
    static Field declared(Class<?> type, String name, Class<?> value, int visibility, boolean immutable) throws ReflectiveOperationException, IOException {
        Field f = type.getDeclaredField(name); int flags = f.getModifiers();
        if (f.getType() != value || (flags & (Modifier.PRIVATE | Modifier.PROTECTED | Modifier.PUBLIC)) != visibility || Modifier.isStatic(flags) || Modifier.isFinal(flags) != immutable) throw gap("字段owner/type/flags变化：" + name);
        f.setAccessible(true); return f;
    }
}
