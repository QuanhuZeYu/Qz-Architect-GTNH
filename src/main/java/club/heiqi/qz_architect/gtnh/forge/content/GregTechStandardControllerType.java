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
        THERMAL = new GregTechStandardControllerType(ROOT + "MTEThermalBoiler", EXTENDED, EXTENDED, EXTENDED, 15557, "gtplusplus.thermal.boiler", true),
        PYROLYSE_LEGACY = new GregTechStandardControllerType(ROOT + "MTEPyrolyseOvenLegacy", ENHANCED, ENHANCED, ENHANCED, 1159, "multimachine.pyro", true),
        ASSEMBLY_LINE = new GregTechStandardControllerType(ROOT + "MTEAssemblyLine", EXTENDED, EXTENDED, EXTENDED, 1170, "multimachine.assemblyline", false),
        TREE_FARM = new GregTechStandardControllerType(ROOT + "MTETreeFarm", EXTENDED, EXTENDED, EXTENDED, 15541, "treefarm.controller.tier.single", false),
        ALGAE_POND = new GregTechStandardControllerType(ROOT + "MTEAlgaePond", EXTENDED, EXTENDED, EXTENDED, 15545, "algaefarm.controller.tier.single", false),
        MEGA_CRACKER = new GregTechStandardControllerType(ROOT + "MTEMegaOilCracker", EXTENDED, EXTENDED, EXTENDED, 15569, "multimachine.mega_oil_cracker", false, ROOT + "MTEMegaOilCracker"),
        INDUSTRIAL_ELECTROLYZER = new GregTechStandardControllerType(ROOT + "MTEIndustrialElectrolyzer", EXTENDED, EXTENDED, EXTENDED, 15514, "industrialelectrolyzer.controller.tier.single", true, ROOT + "MTEIndustrialElectrolyzer", 4),
        INDUSTRIAL_SIFTER = new GregTechStandardControllerType(ROOT + "MTEIndustrialSifter", EXTENDED, EXTENDED, EXTENDED, 15542, "industrialsifter.controller.tier.single", true, ROOT + "MTEIndustrialSifter", 4),
        INDUSTRIAL_MIXER = new GregTechStandardControllerType(ROOT + "MTEIndustrialMixer", EXTENDED, EXTENDED, EXTENDED, 15566, "industrialmixer.controller.tier.single", true, ROOT + "MTEIndustrialMixer", 8),
        INDUSTRIAL_WIREMILL = new GregTechStandardControllerType(ROOT + "MTEIndustrialWireMill", EXTENDED, EXTENDED, EXTENDED, 15511, "industrialwiremill.controller.tier.single", true, ROOT + "MTEIndustrialWireMill", 4),
        INDUSTRIAL_BENDER = new GregTechStandardControllerType(ROOT + "MTEIndustrialBendingMachine", EXTENDED, EXTENDED, EXTENDED, 15553, "industrialbender.controller.tier.single", true, ROOT + "MTEIndustrialBendingMachine", 6),
        ORE_WASHING = new GregTechStandardControllerType(ROOT + "MTEOreWashingPlant", EXTENDED, EXTENDED, ROOT + "MTEOreWashingPlant", 15550, "orewashingplant.controller.tier.single", true, ROOT + "MTEOreWashingPlant", 4,
            club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMachineModeProfile.ORE_WASHING,
            club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMachineModeProfile.SIMPLE_WASHING),
        INDUSTRIAL_EXTRUDER = new GregTechStandardControllerType(ROOT + "MTEIndustrialExtruder", EXTENDED, EXTENDED, EXTENDED, 15549, "industrialextruder.controller.tier.single", true, ROOT + "MTEIndustrialExtruder", 6),
        INDUSTRIAL_BREWERY = new GregTechStandardControllerType(ROOT + "MTEIndustrialBrewery", EXTENDED, EXTENDED, EXTENDED, 3011, "multimachine.brewery", true, ROOT + "MTEIndustrialBrewery", 4),
        INDUSTRIAL_FORMING_PRESS = new GregTechStandardControllerType(ROOT + "MTEIndustrialFormingPress", EXTENDED, EXTENDED, EXTENDED, 15552, "industrialformingpress.controller.tier.single", true, ROOT + "MTEIndustrialFormingPress", 6),
        INDUSTRIAL_CHEMICAL_BATH = new GregTechStandardControllerType(ROOT + "MTEIndustrialChemicalBath", EXTENDED, EXTENDED, EXTENDED, 15551, "industrialchembath.controller.tier.single", true, ROOT + "MTEIndustrialChemicalBath", 4),
        MULTI_CANNER = new GregTechStandardControllerType(ROOT + "MTEMultiCanner", EXTENDED, EXTENDED, EXTENDED, 360, "multimachine.canner", true, ROOT + "MTEMultiCanner", 8),
        INDUSTRIAL_ROCK_BREAKER = new GregTechStandardControllerType(ROOT + "MTEIndustrialRockBreaker", EXTENDED, EXTENDED, EXTENDED, 15556, "industrialrockcrusher.controller.tier.single", true, ROOT + "MTEIndustrialRockBreaker", 8);
    private static final GregTechStandardControllerType[] TYPES = {
        CHEMICAL, IMPLOSION, CRACKER, BLAST, PYROLYSE, DISTILLATION, CRYOGENIC, MEGA_CHEMICAL, MOLECULAR, THERMAL,
        PYROLYSE_LEGACY, ASSEMBLY_LINE, TREE_FARM, ALGAE_POND, MEGA_CRACKER, INDUSTRIAL_ELECTROLYZER,
        INDUSTRIAL_SIFTER, INDUSTRIAL_MIXER, INDUSTRIAL_WIREMILL, INDUSTRIAL_BENDER, ORE_WASHING,
        INDUSTRIAL_EXTRUDER, INDUSTRIAL_BREWERY, INDUSTRIAL_FORMING_PRESS, INDUSTRIAL_CHEMICAL_BATH, MULTI_CANNER,
        INDUSTRIAL_ROCK_BREAKER
    };

    public final String type, parent;
    final String saveOwner, loadOwner, machine, maxParallelOwner;
    public final int id;
    /** 零沿固定原型并行资格；正值声明该精确型号以原生电压等级派生运行容量，配置仍独立保存。 */
    final int parallelPerVoltageTier;
    /** 按原生编码顺序固定所属命名域；空表保持既有无工作模式型号资格。 */
    final java.util.List<String> machineModes;
    final boolean inputSeparation;

    private GregTechStandardControllerType(String type, String parent, String saveOwner, String loadOwner, int id,
        String machine, boolean inputSeparation) {
        this(type, parent, saveOwner, loadOwner, id, machine, inputSeparation, MULTI);
    }
    private GregTechStandardControllerType(String type, String parent, String saveOwner, String loadOwner, int id,
        String machine, boolean inputSeparation, String maxParallelOwner) {
        this(type, parent, saveOwner, loadOwner, id, machine, inputSeparation, maxParallelOwner, 0);
    }
    private GregTechStandardControllerType(String type, String parent, String saveOwner, String loadOwner, int id,
        String machine, boolean inputSeparation, String maxParallelOwner, int parallelPerVoltageTier, String... machineModes) {
        this.type = type; this.parent = parent; this.saveOwner = saveOwner; this.loadOwner = loadOwner;
        this.id = id; this.machine = machine; this.inputSeparation = inputSeparation; this.maxParallelOwner = maxParallelOwner;
        this.parallelPerVoltageTier = parallelPerVoltageTier;
        this.machineModes = java.util.Collections.unmodifiableList(java.util.Arrays.asList(machineModes.clone()));
    }

    /** 所属原型的默认姿态声明：水平控制器只保留直立四向及水平镜像。 */
    boolean horizontalAlignment() { return this == DISTILLATION || this == ALGAE_POND || this == ORE_WASHING || this == INDUSTRIAL_CHEMICAL_BATH; }

    /** 配置getter的精确声明者与能力真假分别固定；接口默认实现也保留其实际owner。 */
    String configurationOwner(String name) {
        switch (name) {
            case "supportsBatchMode":
            case "supportsVoidProtection": return type;
            case "supportsSingleRecipeLocking": return this == ASSEMBLY_LINE || this == TREE_FARM || this == ALGAE_POND ? type : MULTI;
            case "supportsPowerPanel": return this == ALGAE_POND ? type : MULTI;
            case "supportsMachineModeSwitch": return machineModes.isEmpty() ? MULTI : type;
            case "isBatchModeEnabled": return this == TREE_FARM ? type : MULTI;
            case "getAllowedVoidingModes": return this == ASSEMBLY_LINE ? type : "gregtech.api.interfaces.tileentity.IVoidable";
            default: throw new IllegalArgumentException("未声明的标准控制器配置方法：" + name);
        }
    }

    public static GregTechStandardControllerType find(Object prototype) {
        if (prototype != null) for (GregTechStandardControllerType value : TYPES)
            if (value.type.equals(prototype.getClass().getName())) return value;
        return null;
    }
}
