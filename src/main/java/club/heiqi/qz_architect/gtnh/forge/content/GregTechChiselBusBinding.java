package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import net.minecraft.inventory.IInventory;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechChiselBusProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;

/** 仅拥有 ghostTargets；真实库存、继承开关、背景及资源各沿已有 owner。 */
public final class GregTechChiselBusBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = "gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.MTEHatchChiselBus";
    private final Object prototype;
    private final GregTechChiselBusCodec.Facts facts;
    private final String problem;
    public GregTechChiselBusBinding() { this(null, null, "ChiselBus 尚未绑定固定原型"); }
    private GregTechChiselBusBinding(Object prototype, GregTechChiselBusCodec.Facts facts, String problem) {
        this.prototype = prototype; this.facts = facts; this.problem = problem;
    }
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) {
        if (!supported(prototype)) return null;
        try { return new GregTechChiselBusBinding(prototype, new GregTechChiselBusCodec.Facts(prototype), ""); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) {
            GregTechAbi.expectedFailure(failure);
            org.apache.logging.log4j.LogManager.getLogger(GregTechChiselBusBinding.class).warn("ChiselBus 固定原型 ABI 缺口", failure);
            return new GregTechChiselBusBinding(prototype, null, "ChiselBus 固定原型 ABI 不可用：" + failure.getClass().getSimpleName());
        }
    }
    private boolean bound(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.prototype() == prototype && supported(prototype)
            && definition.profiles.binding(GregTechChiselBusProfile.ID) == this;
    }
    private int sourceTier(ForgeGregTechMachines.Definition definition) throws IOException {
        if (!bound(definition) || definition.pipe) throw GregTechChiselBusCodec.gap("ChiselBus 来源不属于本次固定 Binding");
        int tier = GregTechChiselBusProfile.tier(definition.nativeCanonical);
        if (tier < 0 || definition.id != GregTechChiselBusProfile.nativeId(tier)) throw GregTechChiselBusCodec.gap("ChiselBus 来源缺少已核 exact 注册身份");
        return tier;
    }
    private GregTechChiselBusCodec.Facts facts(ForgeGregTechMachines.Definition definition) throws IOException {
        sourceTier(definition);
        if (facts == null) throw GregTechChiselBusCodec.gap(problem);
        facts.definition(definition); return facts;
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) { return bound(definition); }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            GregTechChiselBusCodec.Facts fixed = facts(definition);
            if (!definition.profiles.has(GregTechMetaProfiles.INPUT_BUS) || GregTechMetaProfiles.values(state, GregTechMetaProfiles.INPUT_BUS) == null)
                return "ChiselBus 需要原 InputBus 三开关 profile";
            fixed.targets(GregTechMetaProfiles.values(state, GregTechChiselBusProfile.ID)); return "";
        } catch (IOException failure) { return failure.getMessage(); }
    }
    /** 父 InputBus 只借本族已核 ABI 取得本地配置资格；字段与来源归属仍由父模块保持。 */
    public static boolean parentConfigurationAvailable(ForgeGregTechMachines.Definition definition) {
        if (definition == null) return false;
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechChiselBusProfile.ID);
        if (!(binding instanceof GregTechChiselBusBinding)) return false;
        try {
            GregTechChiselBusBinding own = (GregTechChiselBusBinding) binding;
            own.facts(definition).shape(definition.prototype(), true);
            return definition.profiles.has(GregTechMetaProfiles.INPUT_BUS);
        } catch (IOException unavailable) { return false; }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        int tier = sourceTier(definition);
        int slots = GregTechChiselBusProfile.inventorySlots(tier);
        // 旧来源的已知槽数独立于操作 Facts。现场库存保持普通 IInventory，交 Host 通用访问视图。
        if (meta == null) return slots;
        if (meta.getClass() != prototype.getClass() || !(meta instanceof IInventory) || ((IInventory) meta).getSizeInventory() != slots)
            throw GregTechChiselBusCodec.gap("ChiselBus 现场普通真实库存形状不符");
        return -1;
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
        int tier = sourceTier(definition);
        if (slots != GregTechChiselBusProfile.inventorySlots(tier)) throw GregTechChiselBusCodec.gap("ChiselBus 来源须采用正常放置的真实库存布局");
        return GregTechChiselBusCodec.capture(source, GregTechChiselBusProfile.targetSlots(tier));
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        GregTechChiselBusCodec.Facts fixed = facts(definition);
        Object handler = fixed.shape(meta == null ? prototype : meta, meta == null);
        if (meta != null) fixed.configuration(meta);
        fixed.accepts(handler, fixed.targets(value));
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        preflight(definition, value, meta); facts(definition).apply(meta, value);
    }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null); tag.setTag("ghostTargets", GregTechChiselBusCodec.encode(facts(definition).targets(value)));
    }
}
