package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Action;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Outcome;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Plan;
import club.heiqi.qz_architect.core.construction.ConstructionData.Actual;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.forge.construction.GregTechPaidConfigurationConstruction;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 所属资源在固定Binding中的施工与恢复职责；共同宿主只分派角色，不判断资源型号。 */
public interface GregTechResourceOperations {
    /** 固定用途内的同格动作；报价是否产生 Action 与材料非空无关。 */
    interface LocalAction {
        Plan quote(Actual actual, Mode mode, boolean force, ForgeBlockContent content) throws IOException;
        java.util.List<Session> prepare(LocalContext context) throws IOException;
        default java.util.Set<String> installationKeys(ForgeGregTechMachines.Definition definition) { return java.util.Collections.emptySet(); }
        default void preflightInstalled(ForgeGregTechMachines.Definition definition, SemanticValue target) throws IOException {}
        /** 新机只沿固定阶段调用已支持的安装与保资源配置。 */
        default SemanticValue installedConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue target) throws IOException { return target; }
        default void applyInstalled(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition) throws IOException {}
        default boolean equivalent(SemanticValue expected, SemanticValue observed) throws IOException { return java.util.Objects.equals(expected, observed); }
        default boolean delivered(LocalContext context, club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation after) throws IOException {
            return java.util.Objects.equals(context.action.target.interpretation.comparisonState(), after.comparisonState());
        }
    }
    /** 原生会话仅处理所属资格与写入；共同层核 expected、材料、权限及 Outcome。 */
    interface Session {
        List<Material> materials() throws IOException;
        default void preflight() throws IOException {}
        List<Material> write(WriteBoundary boundary) throws IOException;
        default boolean verify(LocalContext context, club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation after) throws IOException { return true; }
    }
    interface WriteBoundary {
        void check() throws IOException;
        void begin() throws IOException;
        /** 只有原调用明确零交付时使用，共同层仍需证明完整现场未变。 */
        void rejected() throws IOException;
    }
    /** 同一服务器动作持有的固定现场与目标；不会跨动作保存或重试。 */
    final class LocalContext {
        public final ForgeGregTechMachines.Definition definition;
        public final ForgeBlockContent content;
        public final TileEntity tile;
        public final Object meta;
        public final Action action;
        public final net.minecraft.entity.player.EntityPlayer player;
        public final club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation before;
        public LocalContext(ForgeGregTechMachines.Definition definition, ForgeBlockContent content, TileEntity tile, Object meta,
            Action action, club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation before, net.minecraft.entity.player.EntityPlayer player) {
            this.definition = definition; this.content = content; this.tile = tile; this.meta = meta; this.action = action; this.before = before; this.player = player;
        }
        public SemanticValue target() { return action.state; }
        public void configure(SemanticValue state, WriteBoundary boundary) throws IOException {
            boundary.begin();
            try { ForgeGregTechMachines.from(content, action.target.interpretation.identity).configureBound(tile, state, player); }
            catch (ReflectiveOperationException failure) { throw new IOException("资源依赖配置的原生操作失败", ForgeGregTechMachines.cause(failure)); }
        }
    }
    /** 模拟污染与无法证明未变沿所有资源类型统一保留预扣。 */
    class Uncertain extends IOException {
        public Uncertain(String message) { super(message); }
        public Uncertain(String message, Throwable cause) { super(message, cause); }
    }
    /** 所属 owner 的原位动作；固定能力组合只读取一次该引用。 */
    default LocalAction localAction() { return null; }
    /** 内建资源的所属执行声明；纯语义身份仍归内建资源，不能重复成为profile资源。 */
    default java.util.Set<String> builtinResourceKeys() { return java.util.Collections.emptySet(); }
    /** 内建资源编码由固定 owner 提供；中心只消费所属声明。 */
    default void writeBuiltinResources(SemanticValue target, net.minecraft.nbt.NBTTagCompound tag, boolean existing) throws IOException {}
    /** 先付配置实物、再正常配置；固定资格与原生操作仍由所属owner负责。 */
    interface PaidConfiguration extends GregTechResourceOperations {
        GregTechPaidConfigurationConstruction paidConfiguration();
        @Override default LocalAction localAction() { return paidConfiguration().action(this); }
        boolean acceptsMachine(SemanticValue state);
        /** 保留原from(definition)的非空资格与固定事实验证，不比较临时资源对象身份。 */
        boolean available(ForgeGregTechMachines.Definition definition) throws IOException;
        List<Material> additions(SemanticValue targetResource, SemanticValue beforeResource);
        /** 覆盖只核原正差，不提前构造材料。 */
        boolean covers(SemanticValue targetResource, SemanticValue heldResource);
        void validateMergedTarget(SemanticValue target, SemanticValue held) throws IOException;
        Object meta(TileEntity tile) throws IOException;
        SemanticValue observe(Object meta) throws IOException;
        void prepare(Object meta, SemanticValue target, SemanticValue held) throws IOException;
        void writePaid(Object meta, SemanticValue target) throws IOException;
        default void writePaid(Object meta, SemanticValue target, WriteBoundary boundary) throws IOException {
            boundary.begin(); writePaid(meta, target);
        }
        @Override default Plan plan(Actual actual, Mode mode, boolean force, ForgeBlockContent content) throws IOException { return paidConfiguration().plan(actual, mode, force, this); }
        @Override default Outcome execute(WorldServer world, int[] position, Action action, ForgeBlockContent content, UUID actor, BooleanSupplier live) throws IOException { return paidConfiguration().execute(world, position, action, content, actor, live, this); }
        @Override default SemanticValue configurationState(Object meta, SemanticValue target) throws IOException { return paidConfiguration().configurationState(meta, target, this); }
    }

    Plan plan(Actual actual, Mode mode, boolean force, ForgeBlockContent content) throws IOException;
    Outcome execute(WorldServer world, int[] position, Action action, ForgeBlockContent content, UUID actor, BooleanSupplier live) throws IOException;
    /** 普通配置只提交现场已有资源，目标资源由所属有料动作或明确的创造恢复完成。 */
    SemanticValue configurationState(Object meta, SemanticValue target) throws IOException;
    void preflightRewrite(Object meta, SemanticValue target) throws IOException;
    void preflightNew(SemanticValue target) throws IOException;
    /** 完整复原由宿主先解码独立候选；默认沿用普通 INSTALL 的新主体约束。 */
    default void preflightRestoreNew(SemanticValue target) throws IOException {
        preflightNew(target);
    }
    /** 旧主体的替换移除门禁，独立于目标身份和本owner资源是否非空；配置查询不调用。 */
    default void checkReplacementRemoval(ForgeBlockContent.RestoreContext context) throws IOException {}
    /** 只读证明本owner全部实物在旧主体、显式目标和未挂载候选间严格守恒；默认保留旧主体。 */
    default boolean preservesReplacementResources(ForgeBlockContent.RestoreContext context) throws IOException { return false; }
    /** 在原生读取前持有此目标的局部资源回证；opaque token只交回同一个固定owner。 */
    Object prepareRestore(Object meta, SemanticValue target, boolean newMachine) throws IOException;
    void finishRestore(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition, Object token) throws IOException;
    /** 只在新机INSTALL完整预扣后安装配置所需实物，先于依赖这些实物的配置；默认无前置资源。 */
    default void applyInstalledBeforeConfiguration(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition) throws IOException {}
    /** 由已经存在的配置实物刷新原生派生参数，不插入资源；用于正常配置前的依赖准备。 */
    default void beforeConfiguration(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition) throws IOException {}
    /** 仅正式新机INSTALL已核完整预扣后调用，不能从配置编码间接注入资源。 */
    void applyInstalled(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition) throws IOException;
}
