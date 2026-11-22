package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.content.gregtech.GregTechTurbineHousingProfile.*;
import static club.heiqi.qz_architect.gtnh.forge.content.GregTechTurbineHousingCodec.gap;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 配置随原生新载体读取；已挂载实例的控制器关系、库存和引用由原生持有。 */
public final class GregTechTurbineHousingBinding implements GregTechMetaBindings.Binding {
    private static final GregTechConfiguration.Declaration CONFIGURATION = new GregTechConfiguration.Declaration(
        Collections.singleton(ID), Arrays.asList("facing", "color", "work_allowed"), true,
        EnumSet.of(GregTechConfiguration.Role.RESTORE_PLACEMENT, GregTechConfiguration.Role.RESTORE_FINAL));
    private final GregTechTurbineHousingCodec facts;
    private final Throwable failure;

    public GregTechTurbineHousingBinding() { facts = null; failure = null; }
    private GregTechTurbineHousingBinding(Object prototype) {
        GregTechTurbineHousingCodec fixed = null;
        Throwable unavailable = null;
        try { fixed = new GregTechTurbineHousingCodec(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError problem) { unavailable = GregTechAbi.expectedFailure(problem); }
        facts = fixed;
        failure = unavailable;
    }

    public static boolean supported(Object prototype) {
        return prototype != null && GregTechTurbineHousingCodec.TYPE.equals(prototype.getClass().getName());
    }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) {
        return supported(prototype) ? new GregTechTurbineHousingBinding(prototype) : null;
    }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        return operation instanceof GregTechTurbineHousingBinding ? operation : bindEntry(prototype);
    }
    @Override public boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String owner) {
        // 原生物品放置回调只按真实所有者偏好更新本机继承的过滤位；补给逻辑不读取该位。
        return facts != null && definition.prototype() == facts.prototype && GregTechTurbineHousingCodec.BUS.equals(owner);
    }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return CONFIGURATION; }

    private static GregTechTurbineHousingBinding bound(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition == null ? null : definition.profiles.binding(ID);
        if (!(binding instanceof GregTechTurbineHousingBinding)) throw gap("缺少所属固定补给仓能力");
        return (GregTechTurbineHousingBinding) binding;
    }
    private static GregTechTurbineHousingBinding required(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding declaration = definition == null ? null : definition.profiles.requiredBinding(ID);
        if (!(declaration instanceof GregTechTurbineHousingBinding)) throw gap("缺少冻结原声明所属补给仓事实");
        return (GregTechTurbineHousingBinding) declaration;
    }
    private GregTechTurbineHousingCodec requiredSource(ForgeGregTechMachines.Definition definition) throws IOException {
        if (required(definition) != this) throw gap("原声明事实不属于当前固定用途");
        return fixedSource(definition);
    }
    private GregTechTurbineHousingCodec source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (bound(definition) != this) throw gap("用途绑定变化");
        return fixedSource(definition);
    }
    private GregTechTurbineHousingCodec fixedSource(ForgeGregTechMachines.Definition definition) throws IOException {
        if (facts == null) throw GregTechAbi.expectedGap("涡轮补给仓固定原生事实不可用", failure);
        facts.definition(definition);
        return facts;
    }
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechTurbineHousingCodec source = required(definition).requiredSource(definition);
        source.shape(source.prototype, true);
        return TIER;
    }
    @Override public void preflightSurvivalInstallation(ForgeGregTechMachines.Definition definition, SemanticValue state) throws IOException {
        SemanticValue values = GregTechMetaProfiles.values(state, ID);
        preflight(definition, values, null);
        if (!defaults().equals(values)) throw gap("生存新装只匹配正常 GT 物品的 1200 tick/递减构造缺省");
    }

    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { required(definition).requiredSource(definition); }
        catch (IOException unavailable) { return unavailable.getMessage(); }
        String invalid = INSTANCE.validate(GregTechMetaProfiles.values(state, ID), state);
        return invalid.isEmpty() ? GregTechHatchBindings.requiredAppearance(definition, state) : invalid;
    }

    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return false; }
    @Override public boolean retainsSourceEvidence(String root) { return "recipeMap".equals(root); }
    @Override public Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition) { return Collections.singleton(REAL_SLOTS); }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechTurbineHousingCodec fixed = source(definition);
        // 槽数探测先保留现场原始 NBT；禁用位实物由 captureResources 作为阻断型来源缺口处理。
        fixed.layout(meta == null ? fixed.prototype : meta, meta == null);
        return BACKING_SLOTS;
    }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException {
        // 拆除与完整捕获均核原始 Inventory，不能在隐藏 81 后漏掉危险来源。
        source(definition).physicalSource(raw);
        return SemanticValue.properties();
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        source(definition);
        if (slots != BACKING_SLOTS) throw gap("来源须保持 82 位原生布局");
        return GregTechTurbineHousingCodec.decode(raw);
    }
    @Override public void preflightLocalInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, World world) throws IOException {
        source(definition).targetInventory(SemanticFields.get(state, "inventory"));
    }
    @Override public void preflightTarget(ForgeGregTechMachines.Definition definition, SemanticValue state) throws IOException {
        source(definition).targetInventory(SemanticFields.get(state, "inventory"));
    }
    @Override public ForgeInventoryConstruction.Access localInventory(ForgeGregTechMachines.Definition definition,
        SemanticValue state, TileEntity tile, Object meta) throws IOException {
        GregTechTurbineHousingCodec fixed = source(definition);
        fixed.targetInventory(SemanticFields.get(state, "inventory"));
        fixed.configuration(meta, false);
        // 现场有空洞时等原生收拢，避免把下一 tick 会移槽的物品再报价。未声明的已有转子保持原样。
        ItemStack[] before = fixed.shape(meta, false);
        boolean gapSeen = false;
        for (int i = 0; i < REAL_SLOTS; i++) {
            if (before[i] == null) gapSeen = true;
            else if (gapSeen || !fixed.permits(meta, i, before[i], true)) throw gap("现场实物尚未按原生规则收拢或含非合法转子");
        }
        return GregTechMetaFacts.singleItemAccess(new GregTechMetaFacts.SingleItemSlots() {
            public ItemStack[] current() throws IOException {
                ItemStack[] current = fixed.shape(meta, false);
                if (fixed.carrier.live(meta, NATIVE_ID, definition.baseType, false, GregTechTurbineHousingCodec.LABEL) != tile)
                    throw gap("库存归属的现场载体变化");
                return current;
            }
            public void slot(int slot) {
                if (slot < 0 || slot >= REAL_SLOTS) throw new IndexOutOfBoundsException("涡轮补给仓只接受 0–80 号实物位");
            }
            // 原生 isItemValidForSlot 只用槽归属与同一转子谓词；每个真实下标由 slot() 核验。
            public boolean allowed(ItemStack item) throws IOException { return fixed.permits(meta, 0, item, true); }
        }, fixed.setter, meta, GregTechTurbineHousingCodec.LABEL);
    }

    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta,
        SemanticValue values) throws IOException { return source(definition).configuration(meta, false); }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        GregTechTurbineHousingCodec fixed = source(definition);
        String invalid = INSTANCE.validate(values);
        if (!invalid.isEmpty()) throw gap(invalid);
        if (meta == null) fixed.shape(fixed.prototype, true);
        else if (!values.equals(fixed.configuration(meta, false))) throw gap("原位修改需玩家实际使用螺丝刀；不重放原生手势");
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        preflight(definition, values, meta);
    }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException {
        preflight(definition, values, null);
        tag.removeTag("recipeMap");
        GregTechTurbineHousingCodec.encode(values, tag);
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException {
        throw gap("原位重载会更换控制器引用的补给仓实例");
    }
    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile,
        Object meta, GregTechConfiguration.Role role) throws IOException {
        if (!CONFIGURATION.reloadRoles.contains(role)) throw gap("只有新载体支持完整恢复");
        GregTechTurbineHousingCodec fixed = source(definition);
        SemanticValue wanted = GregTechMetaProfiles.values(state, ID);
        preflight(definition, wanted, null);
        fixed.requireDetached(meta, tile);
        if (!wanted.equals(fixed.configuration(meta, true))) throw gap("新载体的原生配置读回不符");
    }
    @Override public void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile,
        Object meta, GregTechConfiguration.Role role) throws IOException {
        GregTechTurbineHousingCodec fixed = source(definition);
        if (!CONFIGURATION.reloadRoles.contains(role) || meta == null
            || fixed.carrier.live(meta, NATIVE_ID, definition.baseType, false, GregTechTurbineHousingCodec.LABEL) != tile)
            throw gap("恢复角色或现场载体变化");
        preflight(definition, GregTechMetaProfiles.values(state, ID), meta);
    }
}
