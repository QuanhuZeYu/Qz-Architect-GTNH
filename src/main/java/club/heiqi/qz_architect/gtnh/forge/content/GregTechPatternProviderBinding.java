package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPatternProviderProfile;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 注册根只识别族；受理原型时绑定固定Facts，真实样板由Host共同库存收费与安装。 */
public final class GregTechPatternProviderBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = "gregtech.common.tileentities.machines.MTEHatchPatternProvider";
    private final Object prototype;
    private final GregTechPatternProviderCodec.AppearanceFacts appearance;
    private final GregTechPatternProviderCodec.Facts facts;
    private final String problem;
    public GregTechPatternProviderBinding() { this(null, null, null, "样板供应仓尚未绑定固定原型"); }
    private GregTechPatternProviderBinding(Object prototype, GregTechPatternProviderCodec.AppearanceFacts appearance, GregTechPatternProviderCodec.Facts facts, String problem) {
        this.prototype = prototype; this.appearance = appearance; this.facts = facts; this.problem = problem;
    }
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) {
        if (!supported(prototype)) return null;
        if (this.prototype == prototype) return this;
        GregTechPatternProviderCodec.AppearanceFacts appearance = null;
        try {
            appearance = new GregTechPatternProviderCodec.AppearanceFacts(prototype);
            return new GregTechPatternProviderBinding(prototype, appearance, new GregTechPatternProviderCodec.Facts(appearance), "");
        }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) {
            GregTechAbi.expectedFailure(unavailable);
            org.apache.logging.log4j.LogManager.getLogger(GregTechPatternProviderBinding.class).warn("样板供应仓固定事实准入失败", unavailable);
            return new GregTechPatternProviderBinding(prototype, appearance, null, "样板供应仓缺少已核固定原生事实：" + unavailable.getClass().getSimpleName());
        }
    }
    /** 外观沿所属固定 Facts 读取等级，不再另列型号表。 */
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechPatternProviderProfile.ID);
        if (!(binding instanceof GregTechPatternProviderBinding)) throw GregTechPatternProviderCodec.gap("样板供应仓外观缺少本用途固定 Binding");
        GregTechPatternProviderBinding owner = (GregTechPatternProviderBinding) binding;
        if (owner.appearance == null) throw GregTechPatternProviderCodec.gap(owner.problem);
        owner.appearance.definition(definition); return owner.appearance.tier;
    }
    private GregTechPatternProviderCodec.Facts require(ForgeGregTechMachines.Definition definition) throws IOException {
        if (facts == null) throw GregTechPatternProviderCodec.gap(problem);
        if (definition.prototype() != prototype || definition.id != facts.id || definition.baseType != facts.metadata)
            throw GregTechPatternProviderCodec.gap("样板供应仓固定Binding与Definition不符");
        facts.published(); return facts;
    }
    @Override public boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String owner) {
        // 父回调只应用所属玩家初始过滤偏好，不增加本族GUI配置。
        return supported(definition.prototype()) && GregTechPatternProviderCodec.INPUT.equals(owner);
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) { return supported(definition.prototype()); }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            GregTechPatternProviderCodec.Facts fixed = require(definition);
            String invalid = GregTechPatternProviderProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechPatternProviderProfile.ID));
            return invalid.isEmpty() ? fixed.targetProblem(state) : invalid;
        } catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    private int decodedSlots(ForgeGregTechMachines.Definition definition) throws IOException {
        if (definition == null || definition.prototype() != prototype || !supported(prototype)
            || definition.profiles.binding(GregTechPatternProviderProfile.ID) != this)
            throw GregTechPatternProviderCodec.gap("样板供应仓库存decoder不属于本次固定原型");
        int tier = GregTechPatternProviderProfile.tier(definition.nativeCanonical);
        int slots = GregTechPatternProviderProfile.slots(tier);
        if (slots < 0 || definition.id != GregTechPatternProviderProfile.nativeId(tier))
            throw GregTechPatternProviderCodec.gap("样板供应仓库存decoder缺少exact型号映射");
        return slots;
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        // 固定来源布局独立于setter、AE操作与完整Facts，ABI缺口仍保全共同库存和已知材料。
        int slots = decodedSlots(definition);
        // 实际shape失败交来源gap；正文以固定decoder恢复槽数，继续解释已知实物。
        if (meta != null && facts != null) facts.captureLive(meta);
        return slots;
    }
    @Override public ForgeInventoryConstruction.Access localInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta) throws IOException {
        GregTechPatternProviderCodec.Facts fixed = require(definition);
        try {
            if (!definition.matches(tile) || tile.getClass().getMethod("getMetaTileEntity").invoke(tile) != meta)
                throw GregTechPatternProviderCodec.gap("样板供应仓库存现场与固定主体不符");
        } catch (ReflectiveOperationException failure) { throw new IOException("样板供应仓主体读取失败", ForgeGregTechMachines.cause(failure)); }
        fixed.targetWorld(state, tile.getWorldObj());
        return fixed.access(meta, tile);
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
        require(definition).source(source, slots);
        return SemanticValue.properties();
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        String invalid = GregTechPatternProviderProfile.INSTANCE.validate(values);
        if (!invalid.isEmpty()) throw GregTechPatternProviderCodec.gap(invalid);
        GregTechPatternProviderCodec.Facts fixed = require(definition);
        if (meta == null) fixed.shape(prototype, true); else fixed.captureLive(meta);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { preflight(definition, values, meta); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {
        // 同TE保留当前controller派生recipeMap；新机骨架由共同编码清源，目标配置不搬运原recipeMap。
    }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException {
        preflight(definition, values, null);
        tag.setBoolean("disableSort", true);
        tag.setBoolean("disableLimited", true);
        if (!tag.hasKey("disableFilter", 1)) tag.setBoolean("disableFilter", true);
        tag.setBoolean("migrationCircuitSlot", true);
    }
    /** 整机恢复在修改前传入目标世界；独立于NBT编码，且不把recipe缓存提升成配置。 */
    @Override public void preflightLocalInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, World world) throws IOException {
        require(definition).targetWorld(state, world);
    }
}
