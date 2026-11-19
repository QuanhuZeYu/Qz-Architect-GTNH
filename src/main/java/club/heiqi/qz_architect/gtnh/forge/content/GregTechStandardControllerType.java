package club.heiqi.qz_architect.gtnh.forge.content;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.IntUnaryOperator;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMachineModeProfile;

/** 标准控制器的内部型号声明；来源操作与客户端材质共用身份，不在声明阶段装载原生类或探测能力。 */
public final class GregTechStandardControllerType {
    private static final String ROOT = "gregtech.common.tileentities.machines.multi.";
    static final String MULTI = "gregtech.api.metatileentity.implementations.MTEMultiBlockBase",
        ENHANCED = "gregtech.api.metatileentity.implementations.MTEEnhancedMultiBlockBase",
        EXTENDED = "gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase";

    private static final String WASHER = ROOT + "MTEOreWashingPlant", PACKAGER = ROOT + "MTEIndustrialPackager";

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
        INDUSTRIAL_ELECTROLYZER = new GregTechStandardControllerType(ROOT + "MTEIndustrialElectrolyzer", EXTENDED, EXTENDED, EXTENDED, 15514, "industrialelectrolyzer.controller.tier.single", true, ROOT + "MTEIndustrialElectrolyzer", tier -> 4 * tier),
        INDUSTRIAL_SIFTER = new GregTechStandardControllerType(ROOT + "MTEIndustrialSifter", EXTENDED, EXTENDED, EXTENDED, 15542, "industrialsifter.controller.tier.single", true, ROOT + "MTEIndustrialSifter", tier -> 4 * tier),
        INDUSTRIAL_MIXER = new GregTechStandardControllerType(ROOT + "MTEIndustrialMixer", EXTENDED, EXTENDED, EXTENDED, 15566, "industrialmixer.controller.tier.single", true, ROOT + "MTEIndustrialMixer", tier -> 8 * tier),
        INDUSTRIAL_WIREMILL = new GregTechStandardControllerType(ROOT + "MTEIndustrialWireMill", EXTENDED, EXTENDED, EXTENDED, 15511, "industrialwiremill.controller.tier.single", true, ROOT + "MTEIndustrialWireMill", tier -> 4 * tier),
        INDUSTRIAL_BENDER = new GregTechStandardControllerType(ROOT + "MTEIndustrialBendingMachine", EXTENDED, EXTENDED, EXTENDED, 15553, "industrialbender.controller.tier.single", true, ROOT + "MTEIndustrialBendingMachine", tier -> 6 * tier),
        ORE_WASHING = new GregTechStandardControllerType(WASHER, EXTENDED, EXTENDED, WASHER, 15550, "orewashingplant.controller.tier.single", true, WASHER, tier -> 4 * tier,
            new MachineModes("mMode", WASHER,
                new Mode(GregTechMachineModeProfile.ORE_WASHING, "oreWasherRecipes"),
                new Mode(GregTechMachineModeProfile.SIMPLE_WASHING, "simpleWasherRecipes"))),
        AMAZON_DEPOT = new GregTechStandardControllerType(PACKAGER, EXTENDED, EXTENDED, PACKAGER, 15513, "amazonprime.controller.tier.single", true, PACKAGER, tier -> 16 * tier,
            new MachineModes("packageMode", MULTI,
                new Mode(GregTechMachineModeProfile.PACKAGER, "packagerRecipes"),
                new Mode(GregTechMachineModeProfile.UNPACKAGER, "unpackagerRecipes"))),
        INDUSTRIAL_EXTRUDER = new GregTechStandardControllerType(ROOT + "MTEIndustrialExtruder", EXTENDED, EXTENDED, EXTENDED, 15549, "industrialextruder.controller.tier.single", true, ROOT + "MTEIndustrialExtruder", tier -> 6 * tier),
        INDUSTRIAL_BREWERY = new GregTechStandardControllerType(ROOT + "MTEIndustrialBrewery", EXTENDED, EXTENDED, EXTENDED, 3011, "multimachine.brewery", true, ROOT + "MTEIndustrialBrewery", tier -> 4 * tier),
        INDUSTRIAL_FORMING_PRESS = new GregTechStandardControllerType(ROOT + "MTEIndustrialFormingPress", EXTENDED, EXTENDED, EXTENDED, 15552, "industrialformingpress.controller.tier.single", true, ROOT + "MTEIndustrialFormingPress", tier -> 6 * tier),
        INDUSTRIAL_CHEMICAL_BATH = new GregTechStandardControllerType(ROOT + "MTEIndustrialChemicalBath", EXTENDED, EXTENDED, EXTENDED, 15551, "industrialchembath.controller.tier.single", true, ROOT + "MTEIndustrialChemicalBath", tier -> 4 * tier),
        MULTI_CANNER = new GregTechStandardControllerType(ROOT + "MTEMultiCanner", EXTENDED, EXTENDED, EXTENDED, 360, "multimachine.canner", true, ROOT + "MTEMultiCanner", tier -> 8 * tier),
        INDUSTRIAL_ROCK_BREAKER = new GregTechStandardControllerType(ROOT + "MTEIndustrialRockBreaker", EXTENDED, EXTENDED, EXTENDED, 15556, "industrialrockcrusher.controller.tier.single", true, ROOT + "MTEIndustrialRockBreaker", tier -> 8 * tier),
        ADVANCED_IMPLOSION = new GregTechStandardControllerType(ROOT + "MTEAdvImplosionCompressor", EXTENDED, EXTENDED, EXTENDED, 15547, "multimachine.adv.implosioncompressor", true, ROOT + "MTEAdvImplosionCompressor", tier -> 1 + tier / 2),
        INDUSTRIAL_FISHING_POND = new GregTechStandardControllerType(ROOT + "MTEIndustrialFishingPond", EXTENDED, EXTENDED, EXTENDED, 15544, "industrial.fishpond.controller.tier.single", false, ROOT + "MTEIndustrialFishingPond", tier -> 2 * (tier + 1)),
        INDUSTRIAL_COMPRESSOR = new GregTechStandardControllerType(ROOT + "compressor.MTEIndustrialCompressor", EXTENDED, EXTENDED, EXTENDED, 3005, "multimachine.basiccompressor", true, ROOT + "compressor.MTEIndustrialCompressor", tier -> 2 * tier),
        INDUSTRIAL_CHISEL = new GregTechStandardControllerType(ROOT + "MTEIndustrialChisel", EXTENDED, EXTENDED, EXTENDED, 15554, "multimachine.adv.chisel", true, ROOT + "MTEIndustrialChisel", tier -> 16 * tier),
        MASS_SOLIDIFIER = new GregTechStandardControllerType(ROOT + "MTEMassSolidifier", EXTENDED, ROOT + "MTEMassSolidifier", ROOT + "MTEMassSolidifier", 368, "multimachine.mass_solidifier", true, ROOT + "MTEMassSolidifier", tier -> 10 * tier);
    private static final GregTechStandardControllerType[] TYPES = {
        CHEMICAL, IMPLOSION, CRACKER, BLAST, PYROLYSE, DISTILLATION, CRYOGENIC, MEGA_CHEMICAL, MOLECULAR, THERMAL,
        PYROLYSE_LEGACY, ASSEMBLY_LINE, TREE_FARM, ALGAE_POND, MEGA_CRACKER, INDUSTRIAL_ELECTROLYZER,
        INDUSTRIAL_SIFTER, INDUSTRIAL_MIXER, INDUSTRIAL_WIREMILL, INDUSTRIAL_BENDER, ORE_WASHING, AMAZON_DEPOT,
        INDUSTRIAL_EXTRUDER, INDUSTRIAL_BREWERY, INDUSTRIAL_FORMING_PRESS, INDUSTRIAL_CHEMICAL_BATH, MULTI_CANNER,
        INDUSTRIAL_ROCK_BREAKER, ADVANCED_IMPLOSION, INDUSTRIAL_FISHING_POND, INDUSTRIAL_COMPRESSOR, INDUSTRIAL_CHISEL,
        MASS_SOLIDIFIER
    };

    public final String type, parent;
    final String saveOwner, loadOwner, machine, maxParallelOwner;
    public final int id;
    /** 缺省沿固定原型并行资格；声明公式时按原生电压等级校验运行容量，配置仍独立保存。 */
    final IntUnaryOperator parallelCapacityByTier;
    final MachineModes machineModes;
    final boolean inputSeparation;

    private GregTechStandardControllerType(String type, String parent, String saveOwner, String loadOwner, int id,
        String machine, boolean inputSeparation) {
        this(type, parent, saveOwner, loadOwner, id, machine, inputSeparation, MULTI);
    }
    private GregTechStandardControllerType(String type, String parent, String saveOwner, String loadOwner, int id,
        String machine, boolean inputSeparation, String maxParallelOwner) {
        this(type, parent, saveOwner, loadOwner, id, machine, inputSeparation, maxParallelOwner, null);
    }
    private GregTechStandardControllerType(String type, String parent, String saveOwner, String loadOwner, int id,
        String machine, boolean inputSeparation, String maxParallelOwner, IntUnaryOperator parallelCapacityByTier) {
        this(type, parent, saveOwner, loadOwner, id, machine, inputSeparation, maxParallelOwner, parallelCapacityByTier, MachineModes.NONE);
    }
    private GregTechStandardControllerType(String type, String parent, String saveOwner, String loadOwner, int id,
        String machine, boolean inputSeparation, String maxParallelOwner, IntUnaryOperator parallelCapacityByTier, MachineModes machineModes) {
        this.type = type; this.parent = parent; this.saveOwner = saveOwner; this.loadOwner = loadOwner;
        this.id = id; this.machine = machine; this.inputSeparation = inputSeparation; this.maxParallelOwner = maxParallelOwner;
        this.parallelCapacityByTier = parallelCapacityByTier;
        this.machineModes = machineModes;
    }

    /** 原生整数是有序表下标。每项同时固定蓝图名和配方表注册字段。 */
    static final class MachineModes {
        private static final MachineModes NONE = new MachineModes(null, null);
        final String legacyKey, nextOwner;
        final List<Mode> values;
        private MachineModes(String legacyKey, String nextOwner, Mode... values) {
            this.legacyKey = legacyKey;
            this.nextOwner = nextOwner;
            this.values = Collections.unmodifiableList(Arrays.asList(values.clone()));
        }
        boolean isEmpty() { return values.isEmpty(); }
        int code(String name) {
            for (int i = 0; i < values.size(); i++) if (values.get(i).name.equals(name)) return i;
            return -1;
        }
    }
    static final class Mode {
        final String name, recipeField;
        private Mode(String name, String recipeField) { this.name = name; this.recipeField = recipeField; }
    }

    /** 所属原型的默认姿态声明：水平控制器只保留直立四向及水平镜像。 */
    boolean horizontalAlignment() { return this == DISTILLATION || this == ALGAE_POND || this == ORE_WASHING || this == INDUSTRIAL_CHEMICAL_BATH || this == INDUSTRIAL_FISHING_POND; }

    /** 工业 Chisel 保留两槽 backing，叶方法限制自动化的槽位资格。 */
    String validSlotOwner() { return this == INDUSTRIAL_CHISEL ? type : MULTI; }

    /** 配置getter的精确声明者与能力真假分别固定；接口默认实现也保留其实际owner。 */
    String configurationOwner(String name) {
        switch (name) {
            case "supportsBatchMode":
            case "supportsVoidProtection": return type;
            case "supportsSingleRecipeLocking": return this == ASSEMBLY_LINE || this == TREE_FARM || this == ALGAE_POND
                || this == INDUSTRIAL_CHISEL ? type : MULTI;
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
