package club.heiqi.qz_architect.gtnh.forge.content;

/** 双能力Basic叶类的精确声明；只提供符号归属，各Store仍独立冻结原生ABI与现场事实。 */
final class GregTechBasicMachineDeclarations {
    private static final String BASIC = "gregtech.api.metatileentity.implementations.MTEBasicMachine";
    private static final String COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    private static final String MACHINES = "gregtech.common.tileentities.machines.basic.";
    private GregTechBasicMachineDeclarations() {}

    enum Declaration {
        OWN_FLUID, COMMON_FLUID, OWN_BOTH;
        String fluidCapacityOwner(String type) { return this == COMMON_FLUID ? COMMON : type; }
        String energyCapacityOwner(String type) { return this == OWN_BOTH ? type : BASIC; }
    }

    /** 不按继承或容量值推断支持；未知类由各所属能力继续判断。 */
    static Declaration classify(String type) {
        switch (type) {
            case BASIC + "WithRecipe":
            case MACHINES + "MTEPotionBrewer":
            case MACHINES + "MTEReplicator":
            case MACHINES + "MTEScanner": return Declaration.OWN_FLUID;
            case MACHINES + "MTEBoxinator":
            case MACHINES + "MTERockBreaker":
            case MACHINES + "MTEDrawerFramer":
            // ready与勘探坐标缓存由原机运行维护，不持久化；该叶类沿用Basic零容量双罐。
            case MACHINES + "MTEAdvSeismicProspector": return Declaration.COMMON_FLUID;
            case MACHINES + "MTEMassfabricator": return Declaration.OWN_BOTH;
            default: return null;
        }
    }
}
