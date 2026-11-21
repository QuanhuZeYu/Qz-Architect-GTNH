package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechChargingProfile;

/** 固定电池充放设备；共同work/facing/color归Host，EU归Store，真实槽位归普通IInventory。 */
public final class GregTechChargingBinding implements GregTechMetaBindings.Binding {
    public static final String CHARGER = "gregtech.common.tileentities.machines.basic.MTECharger",
        TURBO = "gregtech.common.tileentities.machines.basic.MTETurboCharger",
        BUFFER = "gregtech.api.metatileentity.implementations.MTEBasicBatteryBuffer",
        INPUT_BATTERY = "gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.MTEHatchInputBattery",
        OUTPUT_BATTERY = "gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.MTEHatchOutputBattery";
    private final Object prototype;
    private final GregTechChargingCodec.SourceFacts source;
    private final GregTechChargingCodec.OperationFacts operations;
    private final String sourceProblem, operationProblem;
    public GregTechChargingBinding() {
        prototype = null; source = null; operations = null; sourceProblem = operationProblem = "电池充放设备尚未绑定固定原型";
    }
    private GregTechChargingBinding(Object prototype) {
        this.prototype = prototype; GregTechChargingCodec.SourceFacts captured = null; String failed = "";
        try { captured = new GregTechChargingCodec.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { failed = "电池充放设备来源事实不可用：" + GregTechAbi.expectedFailure(unavailable); }
        source = captured; sourceProblem = failed; GregTechChargingCodec.OperationFacts normal = null; String normalFailed = failed;
        if (captured != null) try { normal = new GregTechChargingCodec.OperationFacts(captured); normalFailed = ""; }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { normalFailed = "电池充放设备正常操作事实不可用：" + GregTechAbi.expectedFailure(unavailable); }
        operations = normal; operationProblem = normalFailed;
    }
    public static boolean supported(Object prototype) {
        if (prototype == null) return false;
        String type = prototype.getClass().getName();
        return CHARGER.equals(type) || TURBO.equals(type) || BUFFER.equals(type) || batteryHatchType(type);
    }
    public static boolean batteryHatchType(String type) { return INPUT_BATTERY.equals(type) || OUTPUT_BATTERY.equals(type); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return supported(prototype) ? new GregTechChargingBinding(prototype) : null; }
    private GregTechChargingCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (source == null) throw GregTechChargingCodec.gap(sourceProblem);
        source.definition(definition);
        if (definition.profiles.binding(GregTechChargingProfile.ID) != this) throw GregTechChargingCodec.gap("电池充放设备缺少同用途固定所属binding");
        return source;
    }
    private GregTechChargingCodec.OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); if (operations == null) throw GregTechChargingCodec.gap(operationProblem);
        if (!definition.profiles.machineConfiguration().available()) throw GregTechChargingCodec.gap("电池充放设备缺少固定共同机器配置能力");
        return operations;
    }
    private static GregTechChargingBinding bound(ForgeGregTechMachines.Definition definition) throws IOException {
        if (definition == null) throw GregTechChargingCodec.gap("电池充放设备缺少固定Definition");
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechChargingProfile.ID);
        if (!(binding instanceof GregTechChargingBinding)) throw GregTechChargingCodec.gap("电池充放设备缺少所属资格binding");
        return (GregTechChargingBinding) binding;
    }
    /** 外观只依赖来源身份，normal缺口留在正常施工边界。 */
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechChargingBinding own = bound(definition); GregTechChargingCodec.SourceFacts fixed = own.source(definition);
        fixed.shape(own.prototype); return fixed.tierValue;
    }
    /** 主控在已知型号中央门禁调用，profile缺席同样交付所属缺口。 */
    public static String requiredProfiles(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        if (definition == null || !supported(definition.prototype())) return "";
        try {
            GregTechChargingBinding own = bound(definition); own.normal(definition).shape(own.prototype);
            if (definition.energyStore == null) return "电池充放设备缺少固定EU Store";
            if (GregTechChargingProfile.batteryHatch(definition.id)) {
                if (!definition.profiles.has(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles.APPEARANCE_ID)) return "充放电舱缺少Hatch背景观察";
                String appearance = GregTechHatchBindings.requiredAppearance(definition, state); if (!appearance.isEmpty()) return appearance;
            }
            return GregTechChargingProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechChargingProfile.ID), state);
        } catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechChargingProfile.ID) == this;
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) { return requiredProfiles(definition, state); }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechChargingCodec.SourceFacts fixed = source(definition);
        if (meta == null) { fixed.shape(prototype); return fixed.slots; }
        // 现场核真实backing后明确回到Host通用库存视图，与Apiary/Chisel的普通库存合同一致。
        fixed.shape(meta); return -1;
    }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return false; }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException {
        source(definition).resources(raw); return SemanticValue.properties();
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        source(definition).source(raw, slots); return SemanticValue.properties();
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException {
        source(definition).shape(meta);
        String invalid = GregTechChargingProfile.INSTANCE.validate(values); if (!invalid.isEmpty()) throw GregTechChargingCodec.gap(invalid);
        // work由共同Host观察；Turbo的forceCharge沿此开关派生，叶没有可写配置。
        return SemanticValue.properties();
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        String invalid = GregTechChargingProfile.INSTANCE.validate(values); if (!invalid.isEmpty()) throw GregTechChargingCodec.gap(invalid);
        if (definition == null || definition.energyStore == null) throw GregTechChargingCodec.gap("电池充放设备缺少固定EU Store");
        normal(definition).shape(meta == null ? prototype : meta);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { preflight(definition, values, meta); }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); }
}
