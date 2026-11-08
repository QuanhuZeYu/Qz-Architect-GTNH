package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Action;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Outcome;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Plan;
import club.heiqi.qz_architect.core.construction.ConstructionData.Actual;
import club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 所属资源在固定Binding中的施工与恢复职责；共同宿主只分派角色，不判断资源型号。 */
public interface GregTechResourceOperations {
    Plan plan(Actual actual, Mode mode, boolean force, ForgeBlockContent content) throws IOException;
    Outcome execute(WorldServer world, int[] position, Action action, ForgeBlockContent content, UUID actor, BooleanSupplier live) throws IOException;
    /** 普通配置只提交现场已有资源，目标资源由所属有料动作或明确的创造恢复完成。 */
    SemanticValue configurationState(Object meta, SemanticValue target) throws IOException;
    void preflightRewrite(Object meta, SemanticValue target) throws IOException;
    void preflightNew(SemanticValue target) throws IOException;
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
