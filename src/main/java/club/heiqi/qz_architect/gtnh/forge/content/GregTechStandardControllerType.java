package club.heiqi.qz_architect.gtnh.forge.content;

/** 标准控制器的内部型号声明；来源操作与客户端材质共用身份，不在声明阶段装载原生类或探测能力。 */
public final class GregTechStandardControllerType {
    private static final String ROOT = "gregtech.common.tileentities.machines.multi.";
    static final String MULTI = "gregtech.api.metatileentity.implementations.MTEMultiBlockBase",
        ENHANCED = "gregtech.api.metatileentity.implementations.MTEEnhancedMultiBlockBase",
        EXTENDED = "gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase";

    public static final GregTechStandardControllerType
        CHEMICAL = new GregTechStandardControllerType(ROOT + "MTELargeChemicalReactor", ENHANCED, ENHANCED, ENHANCED, 1169, "multimachine.chemicalreactor", false),
        IMPLOSION = new GregTechStandardControllerType(ROOT + "MTEImplosionCompressor", EXTENDED, EXTENDED, EXTENDED, 1001, "multimachine.implosioncompressor", false),
        CRACKER = new GregTechStandardControllerType(ROOT + "MTEOilCracker", ENHANCED, ENHANCED, ENHANCED, 1160, "multimachine.cracker", false),
        BLAST = new GregTechStandardControllerType(ROOT + "MTEElectricBlastFurnace", ROOT + "MTEAbstractMultiFurnace", EXTENDED, ROOT + "MTEElectricBlastFurnace", 1000, "multimachine.blastfurnace", true),
        PYROLYSE = new GregTechStandardControllerType(ROOT + "MTEPyrolyseOven", EXTENDED, EXTENDED, EXTENDED, 15546, "multimachine.pyro", true),
        DISTILLATION = new GregTechStandardControllerType(ROOT + "MTEDistillationTower", ENHANCED, ENHANCED, ENHANCED, 1126, "multimachine.distillationtower", false),
        CRYOGENIC = new GregTechStandardControllerType(ROOT + "MTECryogenicFreezer", EXTENDED, EXTENDED, EXTENDED, 15565, "multimachine.adv.industrialfreezer", true, ROOT + "MTECryogenicFreezer"),
        MEGA_CHEMICAL = new GregTechStandardControllerType(ROOT + "MTEMegaChemicalReactor", EXTENDED, EXTENDED, EXTENDED, 15515, "multimachine.mega-chemical-reactor", true, ROOT + "MTEMegaChemicalReactor"),
        MOLECULAR = new GregTechStandardControllerType(ROOT + "MTEIndustrialMolecularTransformer", EXTENDED, EXTENDED, EXTENDED, 15558, "moleculartransformer.controller.tier.single", true),
        THERMAL = new GregTechStandardControllerType(ROOT + "MTEThermalBoiler", EXTENDED, EXTENDED, EXTENDED, 15557, "gtplusplus.thermal.boiler", true);
    private static final GregTechStandardControllerType[] TYPES = {
        CHEMICAL, IMPLOSION, CRACKER, BLAST, PYROLYSE, DISTILLATION, CRYOGENIC, MEGA_CHEMICAL, MOLECULAR, THERMAL
    };

    public final String type, parent;
    final String saveOwner, loadOwner, machine, maxParallelOwner;
    public final int id;
    final boolean inputSeparation;

    private GregTechStandardControllerType(String type, String parent, String saveOwner, String loadOwner, int id,
        String machine, boolean inputSeparation) {
        this(type, parent, saveOwner, loadOwner, id, machine, inputSeparation, MULTI);
    }
    private GregTechStandardControllerType(String type, String parent, String saveOwner, String loadOwner, int id,
        String machine, boolean inputSeparation, String maxParallelOwner) {
        this.type = type; this.parent = parent; this.saveOwner = saveOwner; this.loadOwner = loadOwner;
        this.id = id; this.machine = machine; this.inputSeparation = inputSeparation; this.maxParallelOwner = maxParallelOwner;
    }

    public static GregTechStandardControllerType find(Object prototype) {
        if (prototype != null) for (GregTechStandardControllerType value : TYPES)
            if (value.type.equals(prototype.getClass().getName())) return value;
        return null;
    }
}
