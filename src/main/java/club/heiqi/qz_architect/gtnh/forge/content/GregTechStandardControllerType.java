package club.heiqi.qz_architect.gtnh.forge.content;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntUnaryOperator;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMachineModeProfile;

/** 标准控制器的内部型号声明；来源操作与客户端材质共用身份，不在声明阶段装载原生类或探测能力。 */
public final class GregTechStandardControllerType {
    private static final String ROOT = "gregtech.common.tileentities.machines.multi.";
    static final String MULTI = "gregtech.api.metatileentity.implementations.MTEMultiBlockBase",
        ENHANCED = "gregtech.api.metatileentity.implementations.MTEEnhancedMultiBlockBase",
        EXTENDED = "gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase",
        GTPP = "gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.base.GTPPMultiBlockBase",
        STEAM = "gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.base.MTESteamMultiBlockBase";
    private static final String GTPP_PROCESSING = "gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.processing.",
        GTPP_PRODUCTION = "gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.production.";

    private static final String WASHER = ROOT + "MTEOreWashingPlant", PACKAGER = ROOT + "MTEIndustrialPackager",
        SEPARATOR = ROOT + "MTEIndustrialElectromagneticSeparator", CENTRIFUGE = ROOT + "MTEIndustrialCentrifuge",
        MEGA_DISTILLATION = ROOT + "MTEMegaDistillationTower",
        LEGACY_CENTRIFUGE_CLASS = GTPP_PROCESSING + "MTEIndustrialCentrifugeLegacy",
        LEGACY_PLATE_CLASS = GTPP_PROCESSING + "MTEIndustrialPlatePressLegacy",
        LEGACY_PACKAGER_CLASS = "gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.misc.MTEAmazonPackagerLegacy",
        LEGACY_FREEZER_CLASS = GTPP_PROCESSING + "MTEIndustrialVacuumFreezerLegacy",
        GTPP_ADV_EBF_CLASS = GTPP_PROCESSING + "advanced.MTEAdvEBF",
        GTPP_DEHYDRATOR_CLASS = GTPP_PROCESSING + "MTEIndustrialDehydrator",
        LEGACY_DIESEL_CLASS = ROOT + "MTEDieselEngineLegacy";

    private static final String BEAM_BASE = ROOT + "beamcrafting.MTEBeamMultiBase";

    public static final GregTechStandardControllerType
        ORE_FACTORY_LEGACY = finalController(GregTechOreFactoryFacts.LEGACY.type, EXTENDED, 1132, "multimachine.oreprocessor", false, MULTI, null),
        ORE_FACTORY = finalController(GregTechOreFactoryFacts.MODERN.type, EXTENDED, 15564, "multimachine.oreprocessor", false, GregTechOreFactoryFacts.MODERN.type, GregTechDerivedControllerCapacity.ORE_FACTORY),
        NEUTRALIZATION_ENGINE = finalController(GregTechNeutralizationFacts.TYPE, ENHANCED, 31088, GregTechNeutralizationFacts.CANONICAL, false, MULTI, null),
        WORMHOLE = finalController(GregTechWormholeFacts.TYPE, ENHANCED, 13115, GregTechWormholeFacts.MACHINE, false, MULTI, null),
        EXOFOUNDRY = finalController(GregTechExoFoundryFacts.TYPE, EXTENDED, 14050, GregTechExoFoundryFacts.MACHINE, true, GregTechExoFoundryFacts.TYPE, GregTechDerivedControllerCapacity.EXOFOUNDRY),
        MOLECULAR_ASSEMBLER = finalController(GregTechMolecularAssemblerFacts.TYPE, EXTENDED, 14101, "largemolecularassembler", false, MULTI, null),
        BEAM_COLLIDER = beamController(GregTechBeamControllerFacts.Kind.COLLIDER, false),
        BEAM_CRAFTER = beamController(GregTechBeamControllerFacts.Kind.CRAFTER, true),
        BEAM_STABILIZER = beamController(GregTechBeamControllerFacts.Kind.STABILIZER, false),
        NANO_COMPLEX = new GregTechStandardControllerType(GregTechNanoComplexFacts.TYPE, EXTENDED, GregTechNanoComplexFacts.TYPE, GregTechNanoComplexFacts.TYPE,
            9500, GregTechNanoComplexFacts.NAME, false, MULTI, null, MachineModes.NONE, null, GregTechControllerFamily.NANO_COMPLEX),
        NANO_BOARD_PROCESSOR = nano("MTEBoardProcessorModule", 9506, "boadprocessor"),
        CHARCOAL_PIT = new GregTechStandardControllerType(ROOT + "MTECharcoalPit", GregTechBaseFacingFacts.TOOLTIP, MULTI, MULTI,
            1155, "multimachine.charcoalpile", false, MULTI, null, MachineModes.NONE, null, GregTechControllerFamily.BASE_FACING),
        CLEANROOM = new GregTechStandardControllerType(ROOT + "MTECleanroom", GregTechBaseFacingFacts.TOOLTIP, MULTI, MULTI,
            1172, "multimachine.cleanroom", false, MULTI, null, MachineModes.NONE, null, GregTechControllerFamily.BASE_FACING),
        OIL_DRILL_INFINITE = driller("MTEOilDrillInfinite", 15567, "oildrillinfinite", GregTechControllerFamily.OIL_DRILL),
        PCB_FACTORY = new GregTechStandardControllerType(GregTechPCBConfigurationFacts.FACTORY, EXTENDED, GregTechPCBConfigurationFacts.FACTORY, GregTechPCBConfigurationFacts.FACTORY,
            356, "multimachine.pcbfactory", true, MULTI, null, MachineModes.NONE, null, null),
        PCB_BIO_CHAMBER = new GregTechStandardControllerType(GregTechPCBConfigurationFacts.PREFIX + "MTEPCBBioChamber", GregTechPCBConfigurationFacts.UPGRADE, GregTechPCBConfigurationFacts.UPGRADE, GregTechPCBConfigurationFacts.UPGRADE,
            730, "multimachine.pcbbiochamber", false, MULTI, null, MachineModes.NONE, null, GregTechControllerFamily.PCB_UPGRADE),
        PCB_COOLING_TOWER = new GregTechStandardControllerType(GregTechPCBConfigurationFacts.PREFIX + "MTEPCBCoolingTower", GregTechPCBConfigurationFacts.UPGRADE, GregTechPCBConfigurationFacts.UPGRADE, GregTechPCBConfigurationFacts.UPGRADE,
            731, "multimachine.pcbcoolingtower", false, MULTI, null, MachineModes.NONE, null, GregTechControllerFamily.PCB_UPGRADE),
        FLOTATION_CELL = new GregTechStandardControllerType(GregTechFlotationMaterialLockFacts.MODERN, EXTENDED, GregTechFlotationMaterialLockFacts.MODERN, GregTechFlotationMaterialLockFacts.MODERN,
            15560, "gtpp.multimachine.flotationcell", true, MULTI, null, MachineModes.NONE, null, null),
        FLOTATION_CELL_LEGACY = new GregTechStandardControllerType(GregTechFlotationMaterialLockFacts.LEGACY, GTPP, GregTechFlotationMaterialLockFacts.LEGACY, GregTechFlotationMaterialLockFacts.LEGACY,
            31028, "gtpp.multimachine.flotationcell", false, MULTI, null, MachineModes.NONE, null, null),
        HIP_COMPRESSOR = new GregTechStandardControllerType(GregTechHIPCompressorFacts.TYPE, EXTENDED, GregTechHIPCompressorFacts.TYPE, GregTechHIPCompressorFacts.TYPE,
            3006, "multimachine.hipcompressor", true, GregTechHIPCompressorFacts.TYPE, null, MachineModes.NONE, GregTechDerivedControllerCapacity.HIP_COMPRESSOR, null),
        BLACK_HOLE_COMPRESSOR = new GregTechStandardControllerType(GregTechBlackHoleCompressorFacts.TYPE, EXTENDED, GregTechBlackHoleCompressorFacts.TYPE, GregTechBlackHoleCompressorFacts.TYPE,
            3008, "multimachine.blackholecompressor", false, GregTechBlackHoleCompressorFacts.TYPE, null, MachineModes.NONE, GregTechDerivedControllerCapacity.BLACK_HOLE_COMPRESSOR, null),
        PLASMA_FORGE = new GregTechStandardControllerType(GregTechPlasmaForgeFacts.TYPE, EXTENDED, GregTechPlasmaForgeFacts.TYPE, GregTechPlasmaForgeFacts.TYPE,
            1004, "multimachine.plasmaforge", false, MULTI, null, MachineModes.NONE, null, null),
        TT_CHEMICAL_ENGINE = new GregTechStandardControllerType(GregTechTtFuelControllerFacts.Kind.ENGINE.type, GregTechTtFuelControllerFacts.TT, GregTechTtFuelControllerFacts.TT, GregTechTtFuelControllerFacts.TT,
            15535, "universalchemicalfuelengine", false, MULTI, null, MachineModes.NONE, null, GregTechControllerFamily.TT_FUEL),
        TT_FUEL_REFINERY = new GregTechStandardControllerType(GregTechTtFuelControllerFacts.Kind.REFINERY.type, GregTechTtFuelControllerFacts.TT, GregTechTtFuelControllerFacts.Kind.REFINERY.type, GregTechTtFuelControllerFacts.Kind.REFINERY.type,
            15536, "frf", false, GregTechTtFuelControllerFacts.Kind.REFINERY.type, null, MachineModes.NONE, GregTechDerivedControllerCapacity.TT_FUEL_REFINERY, GregTechControllerFamily.TT_FUEL),
        TT_NAQUADAH_REACTOR = new GregTechStandardControllerType(GregTechTtFuelControllerFacts.Kind.REACTOR.type, GregTechTtFuelControllerFacts.TT, GregTechTtFuelControllerFacts.Kind.REACTOR.type, GregTechTtFuelControllerFacts.Kind.REACTOR.type,
            15537, "nag", false, MULTI, null, MachineModes.NONE, null, GregTechControllerFamily.TT_FUEL),
        POWER_SUBSTATION = new GregTechStandardControllerType(GregTechPowerSubstationFacts.TYPE, GTPP, GregTechPowerSubstationFacts.TYPE, GregTechPowerSubstationFacts.TYPE,
            812, "substation.01.input.single", false, MULTI, null, MachineModes.NONE, null, null),
        SPINMATRON = new GregTechStandardControllerType(GregTechSpinmatronFacts.TYPE, EXTENDED, GregTechSpinmatronFacts.TYPE, GregTechSpinmatronFacts.TYPE,
            1033, "multimachine.spinmatron", true, GregTechSpinmatronFacts.TYPE, null, MachineModes.NONE, GregTechDerivedControllerCapacity.SPINMATRON, null),
        DECAY_WAREHOUSE = new GregTechStandardControllerType(GregTechDecayWarehouseResourceFacts.TYPE, EXTENDED, GregTechDecayWarehouseResourceFacts.TYPE, GregTechDecayWarehouseResourceFacts.TYPE,
            15751, "multimachine.decay-warehouse", false, MULTI, null, MachineModes.NONE, null, null),
        QUANTUM_FORCE_TRANSFORMER = new GregTechStandardControllerType(GregTechQuantumForceFacts.TYPE, EXTENDED, GregTechQuantumForceFacts.TYPE, GregTechQuantumForceFacts.TYPE,
            31151, "quantumforcetransformer.controller.tier.single", true, MULTI, null, MachineModes.NONE, null, null),
        PURIFICATION_PLANT = new GregTechStandardControllerType(GregTechPurificationFacts.PLANT, EXTENDED, GregTechPurificationFacts.PLANT,
            GregTechPurificationFacts.PLANT, 9402, "multimachine.purificationplant", false, MULTI),
        PURIFICATION_CLARIFIER = purification("MTEPurificationUnitClarifier", 9403, "clarifier", false),
        PURIFICATION_OZONATION = purification("MTEPurificationUnitOzonation", 9404, "ozonation", false),
        PURIFICATION_FLOCCULATION = purification("MTEPurificationUnitFlocculation", 9405, "flocculator", true),
        PURIFICATION_PH_ADJUSTMENT = purification("MTEPurificationUnitPhAdjustment", 9406, "phadjustment", true),
        PURIFICATION_PLASMA_HEATER = purification("MTEPurificationUnitPlasmaHeater", 9408, "plasmaheater", true),
        PURIFICATION_UV_TREATMENT = purification("MTEPurificationUnitUVTreatment", 9409, "uvtreatment", true),
        PURIFICATION_DEGASSER = purification("MTEPurificationUnitDegasser", 9412, "degasifier", true),
        PURIFICATION_BARYONIC = purification("MTEPurificationUnitBaryonicPerfection", 9414, "extractor", true),
        PLASMA_MIXER = new GregTechStandardControllerType(GregTechPlasmaMixerFacts.TYPE, ENHANCED, GregTechPlasmaMixerFacts.TYPE,
            GregTechPlasmaMixerFacts.TYPE, 1006, GregTechPlasmaMixerFacts.CANONICAL, false, GregTechPlasmaMixerFacts.TYPE,
            null, MachineModes.NONE, GregTechDerivedControllerCapacity.PLASMA_MIXER),
        RESEARCH_COMPLETER = new GregTechStandardControllerType(ROOT + "MTEResearchCompleter", ENHANCED, ROOT + "MTEResearchCompleter",
            ROOT + "MTEResearchCompleter", 13001, "research_completer", false, MULTI),
        NANO_SPLITTER = nano("MTESplitterModule", 9510, "splitter"),
        SOLAR_FACTORY = new GregTechStandardControllerType(ROOT + "MTESolarFactory", EXTENDED, ROOT + "MTESolarFactory",
            ROOT + "MTESolarFactory", 367, "multimachine.solarfactory", true, MULTI),
        AIR_FILTER1 = airFilter(1, 12020, "multimachine.airfilter.01"),
        AIR_FILTER2 = airFilter(2, 12021, "multimachine.airfilter.02"),
        AIR_FILTER3 = airFilter(3, 12022, "multimachine.airfilter.03"),
        BEAM_MIRROR = new GregTechStandardControllerType(ROOT + "beamcrafting.MTEBeamMirror", BEAM_BASE, EXTENDED, EXTENDED,
            3016, "multimachine.beam-mirror", false, MULTI),
        BEAM_SPLITTER = new GregTechStandardControllerType(ROOT + "beamcrafting.MTEBeamSplitter", BEAM_BASE, EXTENDED, EXTENDED,
            3017, "multimachine.beam-splitter", false, MULTI),
        MODERN_XL_TURBINE_STEAM = turbine("gregtech.common.tileentities.machines.multi.xlturbines.MTEXLTurbineSteam", 15519, "multimachine.largerturbine", GregTechControllerFamily.MODERN_XL_TURBINE),
        MODERN_XL_TURBINE_HP_STEAM = turbine("gregtech.common.tileentities.machines.multi.xlturbines.MTEXLTurbineHPSteam", 15520, "multimachine.largerhpturbine", GregTechControllerFamily.MODERN_XL_TURBINE),
        MODERN_XL_TURBINE_SC_STEAM = turbine("gregtech.common.tileentities.machines.multi.xlturbines.MTEXLTurbineSCSteam", 15521, "multimachine.largerscturbine", GregTechControllerFamily.MODERN_XL_TURBINE),
        MODERN_XL_TURBINE_GAS = turbine("gregtech.common.tileentities.machines.multi.xlturbines.MTEXLTurbineGas", 15522, "multimachine.largergasturbine", GregTechControllerFamily.MODERN_XL_TURBINE),
        MODERN_XL_TURBINE_PLASMA = turbine("gregtech.common.tileentities.machines.multi.xlturbines.MTEXLTurbinePlasma", 15523, "multimachine.largerplasmaturbine", GregTechControllerFamily.MODERN_XL_TURBINE),
        TURBINE_STEAM_LEGACY = turbine(ROOT + "MTELargeTurbineSteamLegacy", 1131, "multimachine.largeturbine", GregTechControllerFamily.LEGACY_TURBINE),
        TURBINE_GAS_LEGACY = turbine(ROOT + "MTELargeTurbineGasLegacy", 1151, "multimachine.largegasturbine", GregTechControllerFamily.LEGACY_TURBINE),
        TURBINE_HP_STEAM_LEGACY = turbine(ROOT + "MTELargeTurbineHPSteamLegacy", 1152, "multimachine.largehpturbine", GregTechControllerFamily.LEGACY_TURBINE),
        TURBINE_PLASMA_LEGACY = turbine(ROOT + "MTELargeTurbinePlasmaLegacy", 1153, "multimachine.largeplasmaturbine", GregTechControllerFamily.LEGACY_TURBINE),
        TURBINE_STEAM = turbine(ROOT + "turbines.MTELargeTurbineSteam", 15524, "multimachine.largeturbine", GregTechControllerFamily.MODERN_TURBINE),
        TURBINE_HP_STEAM = turbine(ROOT + "turbines.MTELargeTurbineHPSteam", 15525, "multimachine.largehpturbine", GregTechControllerFamily.MODERN_TURBINE),
        TURBINE_SC_STEAM = turbine(ROOT + "turbines.MTELargeTurbineSCSteam", 15526, "supercriticalsteamturbine", GregTechControllerFamily.MODERN_TURBINE),
        TURBINE_GAS = turbine(ROOT + "turbines.MTELargeTurbineGas", 15527, "multimachine.largegasturbine", GregTechControllerFamily.MODERN_TURBINE),
        TURBINE_PLASMA = turbine(ROOT + "turbines.MTELargeTurbinePlasma", 15528, "multimachine.largeplasmaturbine", GregTechControllerFamily.MODERN_TURBINE),
        XL_TURBINE_STEAM = turbine(GTPP_PRODUCTION + "turbines." + "MTELargerTurbineSteamLegacy", 865, "multimachine.largerturbine", GregTechControllerFamily.XL_TURBINE),
        XL_TURBINE_HP_STEAM = turbine(GTPP_PRODUCTION + "turbines." + "MTELargerTurbineHPSteamLegacy", 866, "multimachine.largerhpturbine", GregTechControllerFamily.XL_TURBINE),
        XL_TURBINE_GAS = turbine(GTPP_PRODUCTION + "turbines." + "MTELargerTurbineGasLegacy", 31073, "multimachine.largergasturbine", GregTechControllerFamily.XL_TURBINE),
        XL_TURBINE_PLASMA = turbine(GTPP_PRODUCTION + "turbines." + "MTELargerTurbinePlasmaLegacy", 31074, "multimachine.largerplasmaturbine", GregTechControllerFamily.XL_TURBINE),
        XL_TURBINE_SC_STEAM = turbine(GTPP_PRODUCTION + "turbines." + "MTELargerTurbineSCSteamLegacy", 31076, "multimachine.largerscturbine", GregTechControllerFamily.XL_TURBINE),
        CHEMICAL = new GregTechStandardControllerType(ROOT + "MTELargeChemicalReactor", ENHANCED, ENHANCED, ENHANCED, 1169, "multimachine.chemicalreactor", false),
        IMPLOSION = new GregTechStandardControllerType(ROOT + "MTEImplosionCompressor", EXTENDED, EXTENDED, EXTENDED, 1001, "multimachine.implosioncompressor", false),
        CRACKER = new GregTechStandardControllerType(ROOT + "MTEOilCracker", ENHANCED, ENHANCED, ENHANCED, 1160, "multimachine.cracker", false),
        BLAST = new GregTechStandardControllerType(ROOT + "MTEElectricBlastFurnace", ROOT + "MTEAbstractMultiFurnace", EXTENDED, ROOT + "MTEElectricBlastFurnace", 1000, "multimachine.blastfurnace", true),
        PYROLYSE = new GregTechStandardControllerType(ROOT + "MTEPyrolyseOven", EXTENDED, EXTENDED, EXTENDED, 15546, "multimachine.pyro", true),
        DISTILLATION = new GregTechStandardControllerType(ROOT + "MTEDistillationTower", ENHANCED, ENHANCED, ENHANCED, 1126, "multimachine.distillationtower", false),
        CRYOGENIC = new GregTechStandardControllerType(ROOT + "MTECryogenicFreezer", EXTENDED, EXTENDED, EXTENDED, 15565, "multimachine.adv.industrialfreezer", true, ROOT + "MTECryogenicFreezer"),
        MEGA_CHEMICAL = new GregTechStandardControllerType(ROOT + "MTEMegaChemicalReactor", EXTENDED, EXTENDED, EXTENDED, 15515, "multimachine.mega-chemical-reactor", true, ROOT + "MTEMegaChemicalReactor"),
        MOLECULAR = new GregTechStandardControllerType(ROOT + "MTEIndustrialMolecularTransformer", EXTENDED, EXTENDED, EXTENDED, 15558, "moleculartransformer.controller.tier.single", true),
        MOLECULAR_LEGACY = gtpp(GTPP_PROCESSING + "MTEIndustrialMolecularTransformerLegacy", 31072,
            "moleculartransformer.controller.tier.single", false, null, null),
        THERMAL = new GregTechStandardControllerType(ROOT + "MTEThermalBoiler", EXTENDED, EXTENDED, EXTENDED, 15557, "gtplusplus.thermal.boiler", true),
        BOILER_BRONZE_LEGACY = new GregTechStandardControllerType("MTELargeBoilerBronzeLegacy", 1020, "multimachine.boiler.bronze", GregTechControllerFamily.LEGACY_BOILER),
        BOILER_STEEL_LEGACY = new GregTechStandardControllerType("MTELargeBoilerSteelLegacy", 1021, "multimachine.boiler.steel", GregTechControllerFamily.LEGACY_BOILER),
        BOILER_TITANIUM_LEGACY = new GregTechStandardControllerType("MTELargeBoilerTitaniumLegacy", 1022, "multimachine.boiler.titanium", GregTechControllerFamily.LEGACY_BOILER),
        BOILER_TUNGSTEN_STEEL_LEGACY = new GregTechStandardControllerType("MTELargeBoilerTungstenSteelLegacy", 1023, "multimachine.boiler.tungstensteel", GregTechControllerFamily.LEGACY_BOILER),
        BOILER_BRONZE = new GregTechStandardControllerType("MTELargeBoilerBronze", 15529, "multimachine.boiler.bronze", GregTechControllerFamily.MODERN_BOILER),
        BOILER_STEEL = new GregTechStandardControllerType("MTELargeBoilerSteel", 15530, "multimachine.boiler.steel", GregTechControllerFamily.MODERN_BOILER),
        BOILER_TITANIUM = new GregTechStandardControllerType("MTELargeBoilerTitanium", 15531, "multimachine.boiler.titanium", GregTechControllerFamily.MODERN_BOILER),
        BOILER_TUNGSTEN_STEEL = new GregTechStandardControllerType("MTELargeBoilerTungstenSteel", 15532, "multimachine.boiler.tungstensteel", GregTechControllerFamily.MODERN_BOILER),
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
                new Mode(0, GregTechMachineModeProfile.ORE_WASHING, "oreWasherRecipes"),
                new Mode(1, GregTechMachineModeProfile.SIMPLE_WASHING, "simpleWasherRecipes"))),
        AMAZON_DEPOT = new GregTechStandardControllerType(PACKAGER, EXTENDED, EXTENDED, PACKAGER, 15513, "amazonprime.controller.tier.single", true, PACKAGER, tier -> 16 * tier,
            new MachineModes("packageMode", MULTI,
                new Mode(0, GregTechMachineModeProfile.PACKAGER, "packagerRecipes"),
                new Mode(1, GregTechMachineModeProfile.UNPACKAGER, "unpackagerRecipes"))),
        ELECTROMAGNETIC_SEPARATOR = new GregTechStandardControllerType(SEPARATOR, EXTENDED, EXTENDED, SEPARATOR, 358,
            "multimachine.electromagneticseparator", true, SEPARATOR, null,
            new MachineModes("polarizerMode", LegacyMode.BOOLEAN, MULTI,
                new Mode(1, GregTechMachineModeProfile.POLARIZER, "polarizerRecipes"),
                new Mode(0, GregTechMachineModeProfile.ELECTROMAGNETIC_SEPARATOR, "electroMagneticSeparatorRecipes"))),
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
        MASS_SOLIDIFIER = new GregTechStandardControllerType(ROOT + "MTEMassSolidifier", EXTENDED, ROOT + "MTEMassSolidifier", ROOT + "MTEMassSolidifier", 368, "multimachine.mass_solidifier", true, ROOT + "MTEMassSolidifier", tier -> 10 * tier),
        // width是未持久化的扫描缓存；speedup仅属原生运行历史，同机差量保持、新载体由构造初值开始。
        FLUID_SHAPER = new GregTechStandardControllerType(ROOT + "MTEFluidShaper", EXTENDED, ROOT + "MTEFluidShaper", ROOT + "MTEFluidShaper", 366,
            "multimachine.solidifier", false, ROOT + "MTEFluidShaper", null, MachineModes.NONE, GregTechDerivedControllerCapacity.FLUID_SHAPER),
        // 准入匹配 getMetaName；原生注册构造会将 ElectricImplosionCompressor 转为小写。
        ELECTRIC_IMPLOSION = new GregTechStandardControllerType(ROOT + "MTEElectricImplosionCompressor", EXTENDED, EXTENDED, EXTENDED, 15563,
            "electricimplosioncompressor", false, ROOT + "MTEElectricImplosionCompressor", null, MachineModes.NONE, GregTechDerivedControllerCapacity.ELECTRIC_IMPLOSION),
        MULTI_FURNACE = new GregTechStandardControllerType(ROOT + "MTEMultiFurnace", ROOT + "MTEAbstractMultiFurnace", EXTENDED, EXTENDED, 1003,
            "multimachine.multifurnace", false, ROOT + "MTEMultiFurnace", null, MachineModes.NONE, GregTechDerivedControllerCapacity.MULTI_FURNACE),
        LATEX = new GregTechStandardControllerType("MTELatex", 15752, "multimachine.latex", GregTechDerivedControllerCapacity.LATEX),
        ENDOTHERMIC_FRIDGE = new GregTechStandardControllerType(ROOT + "MTEEndothermicFridge", EXTENDED, ROOT + "MTEEndothermicFridge", ROOT + "MTEEndothermicFridge", 15518,
            "multimachine.endothermichfridge", true, ROOT + "MTEEndothermicFridge", null, MachineModes.NONE, GregTechDerivedControllerCapacity.ENDOTHERMIC),
        EXOTHERMIC_HEARTH = new GregTechStandardControllerType(ROOT + "MTEExothermicHearth", EXTENDED, ROOT + "MTEExothermicHearth", ROOT + "MTEExothermicHearth", 15517,
            "multimachine.exothermichearth", true, ROOT + "MTEExothermicHearth", null, MachineModes.NONE, GregTechDerivedControllerCapacity.EXOTHERMIC),
        ENTROPIC_PROCESSOR = new GregTechStandardControllerType(ROOT + "MTEEntropicProcessor", EXTENDED, ROOT + "MTEEntropicProcessor", ROOT + "MTEEntropicProcessor", 15750,
            "multimachine.entropic-processor", true, ROOT + "MTEEntropicProcessor", null, MachineModes.NONE, GregTechDerivedControllerCapacity.ENTROPIC),
        LARGE_FLUID_EXTRACTOR = new GregTechStandardControllerType(ROOT + "MTELargeFluidExtractor", EXTENDED, EXTENDED, EXTENDED, 2730,
            "multimachine.fluidextractor", false, ROOT + "MTELargeFluidExtractor", null, MachineModes.NONE, GregTechDerivedControllerCapacity.FLUID_EXTRACTOR),
        LASER_ENGRAVER = new GregTechStandardControllerType(ROOT + "MTEIndustrialLaserEngraver", EXTENDED, ROOT + "MTEIndustrialLaserEngraver", ROOT + "MTEIndustrialLaserEngraver", 3004,
            "multimachine.engraver", true, ROOT + "MTEIndustrialLaserEngraver", null, MachineModes.NONE, GregTechDerivedControllerCapacity.LASER_ENGRAVER),
        INDUSTRIAL_CUTTING = new GregTechStandardControllerType(ROOT + "MTEIndustrialCuttingMachine", EXTENDED, ROOT + "MTEIndustrialCuttingMachine", ROOT + "MTEIndustrialCuttingMachine", 15540,
            "industrialcuttingmachine.controller.tier.01", true, ROOT + "MTEIndustrialCuttingMachine", null, MachineModes.NONE, GregTechDerivedControllerCapacity.CUTTING),
        NANO_FORGE = new GregTechStandardControllerType(ROOT + "MTENanoForge", EXTENDED, ROOT + "MTENanoForge", ROOT + "MTENanoForge", 357,
            "multimachine.nanoforge", true),
        MEGA_ALLOY_BLAST = new GregTechStandardControllerType(GTPP_PRODUCTION + "mega.MTEMegaAlloyBlastSmelter", EXTENDED, EXTENDED,
            GTPP_PRODUCTION + "mega.MTEMegaAlloyBlastSmelter", 31150, "industrialsalloyamelter.controller.tier.mega", true,
            GTPP_PRODUCTION + "mega.MTEMegaAlloyBlastSmelter"),
        GTPP_FLUID_HEATER = gtpp(GTPP_PROCESSING + "MTEIndustrialFluidHeater", 31077, "industrialfluidheater.controller.tier.single", false, tier -> 8 * tier, null),
        GTPP_REFINERY = gtpp(GTPP_PRODUCTION + "MTERefinery", 835, "industrialrefinery.controller.tier.single", false, null, null),
        GTPP_ARC_FURNACE_LEGACY = new GregTechStandardControllerType(
            GTPP_PROCESSING + "MTEIndustrialArcFurnaceLegacy", GTPP, GTPP_PROCESSING + "MTEIndustrialArcFurnaceLegacy",
            GTPP_PROCESSING + "MTEIndustrialArcFurnaceLegacy", 862, "industrialarcfurnace.controller.tier.single", false,
            GTPP_PROCESSING + "MTEIndustrialArcFurnaceLegacy", null,
            new MachineModes("mPlasmaMode", LegacyMode.NUMERIC_BOOLEAN, GTPP_PROCESSING + "MTEIndustrialArcFurnaceLegacy",
                new Mode(0, GregTechMachineModeProfile.ARC, "arcFurnaceRecipes"),
                new Mode(1, GregTechMachineModeProfile.PLASMA, "arcFurnaceRecipes")),
            GregTechDerivedControllerCapacity.ARC_FURNACE),
        GTPP_ROCKET_ENGINE = gtppLeaf(GTPP_PRODUCTION + "MTELargeRocketEngine", 996, "gtpp.multimachine.rocketengine", false, null),
        GTPP_SOLAR_TOWER = gtppLeaf(GTPP_PRODUCTION + "MTESolarTower", 863, "solartower.controller.tier.single", false, null),
        HEAT_EXCHANGER = new GregTechStandardControllerType(ROOT + "MTEHeatExchanger", ENHANCED, ROOT + "MTEHeatExchanger",
            ROOT + "MTEHeatExchanger", 1154, "multimachine.heatexchanger", false, MULTI, null, MachineModes.NONE),
        GTPP_NUCLEAR_REACTOR = gtppLeaf(GTPP_PRODUCTION + "MTENuclearReactor", 751, "lftr.controller.single", false, null),
        GTPP_CHEMICAL_PLANT = gtppLeaf(GTPP_PRODUCTION + "chemplant.MTEChemicalPlant", 998, "chemicalplant.controller.tier.single",
            true, GregTechDerivedControllerCapacity.CHEMICAL_PLANT),
        GTPP_ADVANCED_HEAT_EXCHANGER = gtppLeaf(GTPP_PROCESSING + "advanced.MTEAdvHeatExchanger", 31079, "multimachine.reallybigheatexchanger", true, null),
        OIL_DRILL1 = driller("MTEOilDrill1", 1157, "oildrill1", GregTechControllerFamily.OIL_DRILL),
        OIL_DRILL2 = driller("MTEOilDrill2", 141, "oildrill2", GregTechControllerFamily.OIL_DRILL),
        OIL_DRILL3 = driller("MTEOilDrill3", 142, "oildrill3", GregTechControllerFamily.OIL_DRILL),
        OIL_DRILL4 = driller("MTEOilDrill4", 149, "oildrill4", GregTechControllerFamily.OIL_DRILL),
        OIL_DRILL_INFINITE_LEGACY = driller("MTEOilDrillInfiniteLegacy", 148, "oildrillinfinite", GregTechControllerFamily.OIL_DRILL),
        ORE_DRILL1 = driller("MTEOreDrillingPlant1", 1158, "oredrill1", GregTechControllerFamily.ORE_DRILL),
        ORE_DRILL2 = driller("MTEOreDrillingPlant2", 1177, "oredrill2", GregTechControllerFamily.ORE_DRILL),
        ORE_DRILL3 = driller("MTEOreDrillingPlant3", 1178, "oredrill3", GregTechControllerFamily.ORE_DRILL),
        ORE_DRILL4 = driller("MTEOreDrillingPlant4", 1179, "oredrill4", GregTechControllerFamily.ORE_DRILL),
        BACKFILLER1 = driller("MTEConcreteBackfiller1", 143, "concretebackfiller1", GregTechControllerFamily.BACKFILLER),
        BACKFILLER2 = driller("MTEConcreteBackfiller2", 144, "concretebackfiller3", GregTechControllerFamily.BACKFILLER),
        NANO_ASSEMBLY_MATRIX = nano("MTEAssemblyMatrixModule", 9504, "assemblymatrix"),
        NANO_PART_PROCESSOR = nano("MTEPartProcessorModule", 9505, "smdprocessor"),
        NANO_ETCHING_ARRAY = nano("MTEEtchingArrayModule", 9507, "etchingarray"),
        NANO_CUTTING_CHAMBER = nano("MTECuttingChamberModule", 9508, "cuttingchamber"),
        NANO_WIRE_TRACER = nano("MTEWireTracerModule", 9509, "wiretracer"),
        NANO_SUPERCONDUCTOR_SPLITTER = nano("MTESuperconductorSplitterModule", 9511, "superconductorsplitter"),
        NANO_OPTICAL_ORGANIZER = nano("MTEOpticalOrganizerModule", 9512, "opticalorganizer"),
        NANO_ENCASEMENT_WRAPPER = nano("MTEEncasementWrapperModule", 9513, "encasementwrapper"),
        NANO_BIOLOGICAL_COORDINATION = nano("MTEBiologicalCoordinationModule", 9514, "biologicalcoordinator"),
        GTPP_MACERATOR_LEGACY = new GregTechStandardControllerType(GregTechMaceratorType.LEGACY.type, GTPP, GregTechMaceratorType.LEGACY.type,
            GregTechMaceratorType.LEGACY.type, 797, "industrialmacerator.controller.tier.single", false,
            GregTechMaceratorType.LEGACY.type, null, MachineModes.NONE, GregTechDerivedControllerCapacity.MACERATOR),
        FUSION_MK1 = fusion(ROOT + "MTEFusionComputer1", 1193, "fusioncomputer.tier.06"),
        FUSION_MK2 = fusion(ROOT + "MTEFusionComputer2", 1194, "fusioncomputer.tier.07"),
        FUSION_MK3 = fusion(ROOT + "MTEFusionComputer3", 1195, "fusioncomputer.tier.08"),
        FUSION_MK4 = fusion(GTPP_PROCESSING + "advanced.MTEAdvFusionMk4", 965, "fusioncomputer.tier.09"),
        FUSION_MK5 = fusion(GTPP_PROCESSING + "advanced.MTEAdvFusionMk5", 975, "fusioncomputer.tier.10"),
        GTPP_CYCLOTRON = gtpp(GTPP_PRODUCTION + "MTECyclotron", 828, "cyclotron.tier.single", false, null, null),
        // 树苗属于控制器真实槽1，工具归外部输入总线；库存继续按普通两槽完整NBT处理。
        GTPP_TREE_FARM_LEGACY = gtpp(GTPP_PRODUCTION + "MTETreeFarmLegacy", 836, "treefarm.controller.tier.single", false, null, null),
        // 磨球及其耐久归外部MillingBalls hatch，控制器只持重扫引用和客户端覆盖票。
        GTPP_ISA_MILL = gtpp(GTPP_PROCESSING + "MTEIsaMill", 31027, "gtpp.multimachine.isamill", false, null, null),
        NEUTRONIUM_COMPRESSOR = new GregTechStandardControllerType(ROOT + "compressor.MTENeutroniumCompressor", EXTENDED, EXTENDED, EXTENDED,
            3007, "multimachine.neutroniumcompressor", true, ROOT + "compressor.MTENeutroniumCompressor"),
        GTPP_ELEMENTAL_DUPLICATOR = gtpp(GTPP_PRODUCTION + "MTEElementalDuplicator", 31050, "gtpp.multimachine.replicator", false, tier -> 8 * tier, null),
        GTPP_ALLOY_SMELTER = gtpp(GTPP_PROCESSING + "MTEIndustrialAlloySmelter", 31023, "industrialalloysmelter.controller.tier.single", false, null, GregTechDerivedControllerCapacity.GTPP_ALLOY_SMELTER),
        GTPP_ALLOY_BLAST = gtpp(GTPP_PRODUCTION + "MTEAlloyBlastSmelter", 810, "industrialsalloyamelter.controller.tier.single", true, null, null),
        GTPP_ELECTROLYZER_LEGACY = gtpp(GTPP_PROCESSING + "MTEIndustrialElectrolyzerLegacy", 796, "industrialelectrolyzer.controller.tier.single", false, tier -> 2 * tier, null),
        GTPP_SIFTER_LEGACY = gtpp(GTPP_PROCESSING + "MTEIndustrialSifterLegacy", 840, "industrialsifter.controller.tier.single", false, tier -> 4 * tier, null),
        GTPP_EXTRUDER_LEGACY = gtpp(GTPP_PROCESSING + "MTEIndustrialExtruderLegacy", 859, "industrialextruder.controller.tier.single", false, tier -> 4 * tier, null),
        GTPP_CUTTER_LEGACY = gtpp(GTPP_PROCESSING + "MTEIndustrialCuttingMachineLegacy", 992, "industrialcuttingmachine.controller.tier.01", false, tier -> 4 * tier, null),
        GTPP_THERMAL_CENTRIFUGE_LEGACY = gtpp(GTPP_PROCESSING + "MTEIndustrialThermalCentrifugeLegacy", 849, "industrialthermalcentrifuge.controller.tier.single", false, tier -> 8 * tier, null),
        GTPP_CENTRIFUGE_LEGACY = new GregTechStandardControllerType(LEGACY_CENTRIFUGE_CLASS, GTPP, LEGACY_CENTRIFUGE_CLASS, LEGACY_CENTRIFUGE_CLASS, 790,
            "industrialcentrifuge.controller.tier.single", false, LEGACY_CENTRIFUGE_CLASS, tier -> 6 * tier, MachineModes.NONE, null),
        GTPP_ROCK_BREAKER_LEGACY = gtpp(GTPP_PRODUCTION + "MTEIndustrialRockBreakerLegacy", 31065, "industrialrockcrusher.controller.tier.single", false, tier -> 8 * tier, null),
        GTPP_FORGE_HAMMER_LEGACY = gtpp(GTPP_PROCESSING + "MTEIndustrialForgeHammerLegacy", 31075, "industrialhammer.controller.tier.single", false, null, GregTechDerivedControllerCapacity.GTPP_FORGE_HAMMER),
        GTPP_COKE_OVEN_LEGACY = gtpp(GTPP_PROCESSING + "MTEIndustrialCokeOvenLegacy", 791, "industrialcokeoven.controller.tier.single", false, null, GregTechDerivedControllerCapacity.GTPP_COKE_OVEN),
        GTPP_WIREMILL_LEGACY = gtpp(GTPP_PROCESSING + "MTEIndustrialWireMillLegacy", 798, "industrialwiremill.controller.tier.single", true, tier -> 4 * tier, null),
        GTPP_MIXER_LEGACY = gtpp(GTPP_PROCESSING + "MTEIndustrialMixerLegacy", 811, "industrialmixer.controller.tier.single", true, tier -> 8 * tier, null),
        // 样品属于真实控制器槽或外部ChiselBus库存；target只是引用缓存，不重复计材料。
        GTPP_CHISEL_LEGACY = gtpp(GTPP_PROCESSING + "MTEIndustrialChiselLegacy", 31069, "multimachine.adv.chisel", false, tier -> 16 * tier, null),
        // 堆肥及水属于外仓；tier只缓存结构，铺水由原生加工触发，不属于配置安装。
        GTPP_ALGAE_POND_LEGACY = gtpp(GTPP_PRODUCTION + "algae.MTEAlgaePondBaseLegacy", 997, "algaefarm.controller.tier.single", false, null, null),
        // 鱼种由外部输入总线电路选配方；水归外舱，铺水只沿原生加工，不增控制器模式。
        GTPP_FISHING_POND_LEGACY = gtpp(GTPP_PRODUCTION + "MTEIndustrialFishingPondLegacy", 829, "industrial.fishpond.controller.tier.single", false, tier -> 2 * (tier + 1), null),
        // 滤芯是controller槽1真实库存，耐久随物品NBT保存；捕获/安装不调用跨仓取料与磨损。
        GTPP_THERMAL_BOILER_LEGACY = gtpp(GTPP_PRODUCTION + "MTEThermalBoilerLegacy", 875, "gtplusplus.thermal.boiler", false, null, null),
        GTPP_SPARGE_TOWER = new GregTechStandardControllerType(GTPP_PROCESSING + "MTESpargeTower", GTPP, EXTENDED,
            GTPP_PROCESSING + "MTESpargeTower", 31035, "sparge.controller.single", false),
        // 旧load先读chemical，再读mMode，最后由父正式machineMode覆盖；声明按有效优先级排列。
        GTPP_WASH_PLANT_LEGACY = new GregTechStandardControllerType(GTPP_PROCESSING + "MTEIndustrialWashPlantLegacy", GTPP, EXTENDED,
            GTPP_PROCESSING + "MTEIndustrialWashPlantLegacy", 850, "industrialwashplant.controller.tier.single", false,
            GTPP_PROCESSING + "MTEIndustrialWashPlantLegacy", tier -> 4 * tier,
            new MachineModes(new LegacySource[] {
                new LegacySource("mMode", LegacyMode.NUMERIC_INT),
                new LegacySource("mChemicalMode", LegacyMode.NUMERIC_BOOLEAN, 2, 0)
            }, GTPP_PROCESSING + "MTEIndustrialWashPlantLegacy",
                new Mode(0, GregTechMachineModeProfile.ORE_WASHING, "oreWasherRecipes"),
                new Mode(1, GregTechMachineModeProfile.SIMPLE_WASHING, "simpleWasherRecipes"),
                new Mode(2, GregTechMachineModeProfile.CHEMICAL_BATH, "chemicalBathRecipes"))),
        // boost及三项fuel数值为外仓燃料运行诊断；原生处理容量0与默认面板配置1分属不同职责。
        GTPP_SEMIFLUID_GENERATOR = new GregTechStandardControllerType(GTPP_PRODUCTION + "MTELargeSemifluidGenerator", GTPP,
            GTPP_PRODUCTION + "MTELargeSemifluidGenerator", GTPP_PRODUCTION + "MTELargeSemifluidGenerator", 31026,
            "gtpp.multimachine.semifluidgenerator", false, GTPP_PRODUCTION + "MTELargeSemifluidGenerator"),
        // 回收模式的瞬时配方不注册到map；具体锁若无法被现有唯一配方识别器验证，保持该单项缺口。
        GTPP_MASS_FABRICATOR = new GregTechStandardControllerType(GTPP_PRODUCTION + "MTEMassFabricator", GTPP, EXTENDED,
            GTPP_PRODUCTION + "MTEMassFabricator", 799, "industrialmassfab.controller.tier.single", false,
            GTPP_PRODUCTION + "MTEMassFabricator", null,
            new MachineModes("mMode", LegacyMode.NUMERIC_INT, MULTI,
                new Mode(1, GregTechMachineModeProfile.RECYCLING, "recyclerRecipes"),
                new Mode(0, GregTechMachineModeProfile.MASS_FABRICATING, "multiblockMassFabricatorRecipes")),
            GregTechDerivedControllerCapacity.MASS_FABRICATOR),
        GTPP_ADVANCED_DISTILLATION = new GregTechStandardControllerType(GTPP_PROCESSING + "advanced.MTEAdvDistillationTower", GTPP, EXTENDED,
            GTPP_PROCESSING + "advanced.MTEAdvDistillationTower", 31021, "multimachine.adv.distillationtower", false,
            GTPP_PROCESSING + "advanced.MTEAdvDistillationTower", null,
            new MachineModes("mMode", LegacyMode.NUMERIC_INT, MULTI,
                new Mode(1, GregTechMachineModeProfile.DISTILLERY, "distilleryRecipes"),
                new Mode(0, GregTechMachineModeProfile.DISTILLATION, "distillationTowerRecipes")),
            GregTechDerivedControllerCapacity.ADVANCED_DISTILLATION),
        GTPP_AUTO_CRAFTER = gtpp(GTPP_PRODUCTION + "MTEAutoCrafter", 876, "gtplusplus.autocrafter.multi", true, tier -> 2 * Math.max(1, tier), null),
        GTPP_NUCLEAR_SALT = gtpp(GTPP_PROCESSING + "MTENuclearSaltProcessingPlant", 749, "nuclearsaltprocessingplant.controller.tier.single", true, tier -> 2 * Math.max(1, tier), null),
        GTPP_ADVANCED_EBF = new GregTechStandardControllerType(GTPP_ADV_EBF_CLASS, GTPP, EXTENDED, GTPP_ADV_EBF_CLASS, 963,
            "multimachine.adv.blastfurnace", true, GTPP_ADV_EBF_CLASS),
        GTPP_DEHYDRATOR = new GregTechStandardControllerType(GTPP_DEHYDRATOR_CLASS, GTPP, EXTENDED, GTPP_DEHYDRATOR_CLASS, 995,
            "multimachine.adv.vacuumfurnace", false, GTPP_DEHYDRATOR_CLASS, null,
            new MachineModes("mDehydratorMode", LegacyMode.NUMERIC_BOOLEAN, MULTI,
                new Mode(1, GregTechMachineModeProfile.CHEMICAL_DEHYDRATOR, "chemicalDehydratorNonCellRecipes"),
                new Mode(0, GregTechMachineModeProfile.VACUUM_FURNACE, "vacuumFurnaceRecipes")), null),
        GTPP_PLATE_PRESS_LEGACY = new GregTechStandardControllerType(LEGACY_PLATE_CLASS, GTPP, EXTENDED, LEGACY_PLATE_CLASS, 792,
            "industrialplatepress.controller.tier.single", false, LEGACY_PLATE_CLASS, tier -> 4 * tier,
            new MachineModes("mFormingMode", LegacyMode.NUMERIC_BOOLEAN, MULTI,
                new Mode(1, GregTechMachineModeProfile.FORMING_PRESS, "formingPressRecipes"),
                new Mode(0, GregTechMachineModeProfile.BENDER, "benderRecipes")), null),
        GTPP_PACKAGER_LEGACY = new GregTechStandardControllerType(LEGACY_PACKAGER_CLASS, GTPP, EXTENDED, LEGACY_PACKAGER_CLASS, 942,
            "amazonprime.controller.tier.single", true, LEGACY_PACKAGER_CLASS, tier -> 16 * tier,
            new MachineModes("mPackageMode", LegacyMode.NUMERIC_INT, MULTI,
                new Mode(0, GregTechMachineModeProfile.PACKAGER, "packagerRecipes"),
                new Mode(1, GregTechMachineModeProfile.UNPACKAGER, "unpackagerRecipes")), null),
        GTPP_FREEZER_LEGACY = new GregTechStandardControllerType(LEGACY_FREEZER_CLASS, GTPP, EXTENDED, GTPP, 910,
            "multimachine.adv.industrialfreezer", false, LEGACY_FREEZER_CLASS),
        GTPP_ADVANCED_IMPLOSION_LEGACY = gtpp(GTPP_PROCESSING + "advanced.MTEAdvImplosionCompressorLegacy", 964,
            "multimachine.adv.implosioncompressor", false, tier -> tier / 2 + 1, null),
        // 燃料数值、剩余量和增压标志是原生运行诊断，不是控制器本地流体或玩家配置。
        DIESEL_ENGINE_LEGACY = new GregTechStandardControllerType(LEGACY_DIESEL_CLASS, ENHANCED, LEGACY_DIESEL_CLASS, LEGACY_DIESEL_CLASS,
            1171, "multimachine.dieselengine", false),
        EXTREME_DIESEL_ENGINE_LEGACY = new GregTechStandardControllerType(ROOT + "MTEExtremeDieselEngineLegacy", LEGACY_DIESEL_CLASS,
            LEGACY_DIESEL_CLASS, LEGACY_DIESEL_CLASS, 2105, "multimachine.extremedieselengine", false),
        LARGE_COMBUSTION_ENGINE = new GregTechStandardControllerType(ROOT + "MTELargeCombustionEngine", EXTENDED,
            ROOT + "MTELargeCombustionEngine", ROOT + "MTELargeCombustionEngine", 15533, "multimachine.dieselengine", false),
        EXTREME_COMBUSTION_ENGINE = new GregTechStandardControllerType(ROOT + "MTEExtremeCombustionEngine", EXTENDED,
            ROOT + "MTEExtremeCombustionEngine", ROOT + "MTEExtremeCombustionEngine", 15534, "multimachine.extremedieselengine", false),
        STEAM_WASHER = new GregTechStandardControllerType(ROOT + "steam.MTESteamWasher", STEAM,
            ROOT + "steam.MTESteamWasher", ROOT + "steam.MTESteamWasher", 31082, "gtpp.multimachine.steam.washer", false,
            ROOT + "steam.MTESteamWasher", null, new MachineModes("mMode", LegacyMode.NUMERIC_INT, ROOT + "steam.MTESteamWasher",
                new Mode(1, GregTechMachineModeProfile.SIMPLE_WASHING, "simpleWasherRecipes"),
                new Mode(0, GregTechMachineModeProfile.ORE_WASHING, "oreWasherRecipes"))),
        STEAM_MIXER = steam("Mixer", 31084, "gtpp.multimachine.steam.mixer"),
        STEAM_MACERATOR = steam("Macerator", 31041, "gtpp.multimachine.steam.macerator"),
        STEAM_COMPRESSOR = steam("Compressor", 31078, "gtpp.multimachine.steam.compressor"),
        STEAM_CENTRIFUGE = steam("Centrifuge", 31080, "gtpp.multimachine.steam.centrifuge"),
        STEAM_FORGE_HAMMER = steam("ForgeHammer", 31083, "gtpp.multimachine.steam.forge.hammer"),
        STEAM_ALLOY_SMELTER = steam("AlloySmelter", 31086, "gtpp.multimachine.steam.alloysmelter"),
        STEAM_FURNACE = new GregTechStandardControllerType(ROOT + "steam.MTESteamFurnaceMulti", STEAM,
            ROOT + "steam.MTESteamFurnaceMulti", ROOT + "steam.MTESteamFurnaceMulti", 31087, "gtpp.multimachine.steam.furnace", false,
            ROOT + "steam.MTESteamFurnaceMulti", null,
            new MachineModes(new LegacySource[0], ROOT + "steam.MTESteamFurnaceMulti",
                new Mode(0, GregTechMachineModeProfile.FURNACE, "furnaceRecipes"),
                new Mode(1, GregTechMachineModeProfile.BLASTING, "efrBlastingRecipes"),
                new Mode(2, GregTechMachineModeProfile.SMOKING, "efrSmokingRecipes"))),
        // mSetTier是结构扫描缓存、currentHumidity是现场运行数据；固定并行1不派生玩家配置。
        STEAM_WATER_PUMP = new GregTechStandardControllerType(ROOT + "steam.MTESteamWaterPump", STEAM,
            ROOT + "steam.MTESteamWaterPump", ROOT + "steam.MTESteamWaterPump", 31085, "waterpump.controller.tier.single", false),
        MULTI_LATHE = new GregTechStandardControllerType("MTEMultiLathe", 686, "multimachine.lathe", GregTechDerivedControllerCapacity.LATHE),
        MULTI_AUTOCLAVE = new GregTechStandardControllerType("MTEMultiAutoclave", 687, "multimachine.autoclave", GregTechDerivedControllerCapacity.AUTOCLAVE),
        INDUSTRIAL_EXTRACTOR = new GregTechStandardControllerType("MTEIndustrialExtractor", 3010, "multimachine.extractor", GregTechDerivedControllerCapacity.EXTRACTOR),
        INDUSTRIAL_FORGE_HAMMER = new GregTechStandardControllerType("MTEIndustrialForgeHammer", 15555, "industrialhammer.controller.tier.single", GregTechDerivedControllerCapacity.FORGE_HAMMER),
        INDUSTRIAL_THERMAL_CENTRIFUGE = new GregTechStandardControllerType("MTEIndustrialThermalCentrifuge", 15538, "industrialthermalcentrifuge.controller.tier.single", GregTechDerivedControllerCapacity.THERMAL_CENTRIFUGE),
        INDUSTRIAL_COKE_OVEN = new GregTechStandardControllerType("MTEIndustrialCokeOven", 15543, "industrialcokeoven.controller.tier.single", GregTechDerivedControllerCapacity.COKE_OVEN),
        INDUSTRIAL_CENTRIFUGE = new GregTechStandardControllerType(CENTRIFUGE, EXTENDED, CENTRIFUGE, CENTRIFUGE, 15512,
            "industrialcentrifuge.controller.tier.single", true, CENTRIFUGE, null, MachineModes.NONE, GregTechDerivedControllerCapacity.CENTRIFUGE),
        MEGA_DISTILLATION_TOWER = new GregTechStandardControllerType(MEGA_DISTILLATION, EXTENDED, EXTENDED, EXTENDED, 15516,
            "multimachine.mega_distillation_tower", true, MEGA_DISTILLATION, null,
            new MachineModes("machineMode", MEGA_DISTILLATION,
                new Mode(0, GregTechMachineModeProfile.DISTILLATION, "distillationTowerRecipes"),
                new Mode(1, GregTechMachineModeProfile.DISTILLERY, "distilleryRecipes")), GregTechDerivedControllerCapacity.MEGA_DISTILLATION);
    private static final java.util.Map<String, GregTechStandardControllerType> TYPES = byPrototype(
        ORE_FACTORY_LEGACY, ORE_FACTORY, NEUTRALIZATION_ENGINE, WORMHOLE, EXOFOUNDRY, MOLECULAR_ASSEMBLER,
        BEAM_COLLIDER, BEAM_CRAFTER, BEAM_STABILIZER, NANO_COMPLEX, NANO_BOARD_PROCESSOR, CHARCOAL_PIT, CLEANROOM, OIL_DRILL_INFINITE,
        PCB_FACTORY, PCB_BIO_CHAMBER, PCB_COOLING_TOWER, FLOTATION_CELL, FLOTATION_CELL_LEGACY, HIP_COMPRESSOR, BLACK_HOLE_COMPRESSOR, PLASMA_FORGE, TT_CHEMICAL_ENGINE, TT_FUEL_REFINERY, TT_NAQUADAH_REACTOR, POWER_SUBSTATION, SPINMATRON, DECAY_WAREHOUSE, QUANTUM_FORCE_TRANSFORMER,
        PURIFICATION_PLANT, PURIFICATION_CLARIFIER, PURIFICATION_OZONATION, PURIFICATION_FLOCCULATION, PURIFICATION_PH_ADJUSTMENT,
        PURIFICATION_PLASMA_HEATER, PURIFICATION_UV_TREATMENT, PURIFICATION_DEGASSER, PURIFICATION_BARYONIC,
        PLASMA_MIXER, RESEARCH_COMPLETER, NANO_SPLITTER,
        SOLAR_FACTORY, AIR_FILTER1, AIR_FILTER2, AIR_FILTER3,
        BEAM_MIRROR, BEAM_SPLITTER,
        MODERN_XL_TURBINE_STEAM, MODERN_XL_TURBINE_HP_STEAM, MODERN_XL_TURBINE_SC_STEAM, MODERN_XL_TURBINE_GAS, MODERN_XL_TURBINE_PLASMA,
        TURBINE_STEAM_LEGACY, TURBINE_GAS_LEGACY, TURBINE_HP_STEAM_LEGACY, TURBINE_PLASMA_LEGACY, TURBINE_STEAM, TURBINE_HP_STEAM, TURBINE_SC_STEAM, TURBINE_GAS, TURBINE_PLASMA, XL_TURBINE_STEAM, XL_TURBINE_HP_STEAM, XL_TURBINE_GAS, XL_TURBINE_PLASMA, XL_TURBINE_SC_STEAM,
        CHEMICAL, IMPLOSION, CRACKER, BLAST, PYROLYSE, DISTILLATION, CRYOGENIC, MEGA_CHEMICAL, MOLECULAR, MOLECULAR_LEGACY, THERMAL,
        GTPP_ARC_FURNACE_LEGACY, GTPP_ROCKET_ENGINE, GTPP_SOLAR_TOWER, HEAT_EXCHANGER, GTPP_NUCLEAR_REACTOR, GTPP_CHEMICAL_PLANT, GTPP_ADVANCED_HEAT_EXCHANGER,
        OIL_DRILL1, OIL_DRILL2, OIL_DRILL3, OIL_DRILL4, OIL_DRILL_INFINITE_LEGACY, ORE_DRILL1, ORE_DRILL2, ORE_DRILL3, ORE_DRILL4, BACKFILLER1, BACKFILLER2,
        NANO_ASSEMBLY_MATRIX, NANO_PART_PROCESSOR, NANO_ETCHING_ARRAY, NANO_CUTTING_CHAMBER, NANO_WIRE_TRACER, NANO_SUPERCONDUCTOR_SPLITTER, NANO_OPTICAL_ORGANIZER, NANO_ENCASEMENT_WRAPPER, NANO_BIOLOGICAL_COORDINATION,
        GTPP_MACERATOR_LEGACY, FUSION_MK1, FUSION_MK2, FUSION_MK3, FUSION_MK4, FUSION_MK5,
        BOILER_BRONZE_LEGACY, BOILER_STEEL_LEGACY, BOILER_TITANIUM_LEGACY, BOILER_TUNGSTEN_STEEL_LEGACY,
        BOILER_BRONZE, BOILER_STEEL, BOILER_TITANIUM, BOILER_TUNGSTEN_STEEL,
        PYROLYSE_LEGACY, ASSEMBLY_LINE, TREE_FARM, ALGAE_POND, MEGA_CRACKER, INDUSTRIAL_ELECTROLYZER,
        INDUSTRIAL_SIFTER, INDUSTRIAL_MIXER, INDUSTRIAL_WIREMILL, INDUSTRIAL_BENDER, ORE_WASHING, AMAZON_DEPOT, ELECTROMAGNETIC_SEPARATOR,
        INDUSTRIAL_EXTRUDER, INDUSTRIAL_BREWERY, INDUSTRIAL_FORMING_PRESS, INDUSTRIAL_CHEMICAL_BATH, MULTI_CANNER,
        INDUSTRIAL_ROCK_BREAKER, ADVANCED_IMPLOSION, INDUSTRIAL_FISHING_POND, INDUSTRIAL_COMPRESSOR, INDUSTRIAL_CHISEL,
        MASS_SOLIDIFIER, FLUID_SHAPER, ELECTRIC_IMPLOSION, MULTI_FURNACE, LATEX, LARGE_FLUID_EXTRACTOR, LASER_ENGRAVER, INDUSTRIAL_CUTTING, NANO_FORGE,
        MEGA_ALLOY_BLAST, GTPP_FLUID_HEATER, GTPP_REFINERY, GTPP_CYCLOTRON, GTPP_TREE_FARM_LEGACY, GTPP_ISA_MILL, NEUTRONIUM_COMPRESSOR,
        GTPP_ELEMENTAL_DUPLICATOR, GTPP_ALLOY_SMELTER, GTPP_ALLOY_BLAST,
        GTPP_ELECTROLYZER_LEGACY, GTPP_SIFTER_LEGACY, GTPP_EXTRUDER_LEGACY, GTPP_CUTTER_LEGACY,
        GTPP_THERMAL_CENTRIFUGE_LEGACY, GTPP_CENTRIFUGE_LEGACY, GTPP_ROCK_BREAKER_LEGACY,
        GTPP_FORGE_HAMMER_LEGACY, GTPP_COKE_OVEN_LEGACY, GTPP_WIREMILL_LEGACY, GTPP_MIXER_LEGACY,
        GTPP_AUTO_CRAFTER, GTPP_NUCLEAR_SALT, GTPP_ADVANCED_EBF, GTPP_DEHYDRATOR,
        GTPP_PLATE_PRESS_LEGACY, GTPP_PACKAGER_LEGACY, GTPP_FREEZER_LEGACY, GTPP_ADVANCED_IMPLOSION_LEGACY, MULTI_LATHE, MULTI_AUTOCLAVE, INDUSTRIAL_EXTRACTOR, INDUSTRIAL_FORGE_HAMMER,
        INDUSTRIAL_THERMAL_CENTRIFUGE, INDUSTRIAL_COKE_OVEN, INDUSTRIAL_CENTRIFUGE, MEGA_DISTILLATION_TOWER,
        ENDOTHERMIC_FRIDGE, EXOTHERMIC_HEARTH, ENTROPIC_PROCESSOR,
        DIESEL_ENGINE_LEGACY, EXTREME_DIESEL_ENGINE_LEGACY, LARGE_COMBUSTION_ENGINE, EXTREME_COMBUSTION_ENGINE,
        STEAM_WASHER, STEAM_MIXER, STEAM_MACERATOR, STEAM_COMPRESSOR, STEAM_CENTRIFUGE, STEAM_FORGE_HAMMER, STEAM_ALLOY_SMELTER, STEAM_FURNACE, STEAM_WATER_PUMP, GTPP_CHISEL_LEGACY, GTPP_ALGAE_POND_LEGACY, GTPP_SEMIFLUID_GENERATOR,
        GTPP_FISHING_POND_LEGACY, GTPP_THERMAL_BOILER_LEGACY, GTPP_SPARGE_TOWER, GTPP_WASH_PLANT_LEGACY, GTPP_MASS_FABRICATOR, GTPP_ADVANCED_DISTILLATION);

    private static java.util.Map<String, GregTechStandardControllerType> byPrototype(GregTechStandardControllerType... types) {
        java.util.Map<String, GregTechStandardControllerType> index = new java.util.HashMap<>();
        // 同一原型有多项历史命名时，按声明顺序保留原先第一个匹配。
        for (GregTechStandardControllerType type : types) index.putIfAbsent(type.type, type);
        return index;
    }

    public final String type, parent;
    final String saveOwner, loadOwner, machine, maxParallelOwner;
    public final int id;
    /** 缺省沿固定原型并行资格；声明公式时按原生电压等级校验运行容量，配置仍独立保存。 */
    final IntUnaryOperator parallelCapacityByTier;
    final MachineModes machineModes;
    final GregTechDerivedControllerCapacity derivedCapacity;
    final boolean inputSeparation;
    final GregTechControllerFamily family;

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
        this(type, parent, saveOwner, loadOwner, id, machine, inputSeparation, maxParallelOwner, parallelCapacityByTier, machineModes, null);
    }
    private GregTechStandardControllerType(String leaf, int id, String machine, GregTechDerivedControllerCapacity derivedCapacity) {
        this(ROOT + leaf, EXTENDED, EXTENDED, EXTENDED, id, machine, true, ROOT + leaf, null, MachineModes.NONE, derivedCapacity);
    }
    private GregTechStandardControllerType(String type, String parent, String saveOwner, String loadOwner, int id,
        String machine, boolean inputSeparation, String maxParallelOwner, IntUnaryOperator parallelCapacityByTier,
        MachineModes machineModes, GregTechDerivedControllerCapacity derivedCapacity) {
        this(type, parent, saveOwner, loadOwner, id, machine, inputSeparation, maxParallelOwner, parallelCapacityByTier, machineModes, derivedCapacity, null);
    }

    /** 锅炉燃烧余热、换算余数与派生电路归原生运行态；slot1电路仍由真实库存表达。 */
    private GregTechStandardControllerType(String leaf, int id, String machine, GregTechControllerFamily family) {
        this(ROOT + leaf, family.parent, family.parent, family.parent, id, machine, false, MULTI, null, MachineModes.NONE, null, family);
    }

    private GregTechStandardControllerType(String type, String parent, String saveOwner, String loadOwner, int id,
        String machine, boolean inputSeparation, String maxParallelOwner, IntUnaryOperator parallelCapacityByTier,
        MachineModes machineModes, GregTechDerivedControllerCapacity derivedCapacity, GregTechControllerFamily family) {
        this.family = family;
        this.type = type; this.parent = parent; this.saveOwner = saveOwner; this.loadOwner = loadOwner;
        this.derivedCapacity = derivedCapacity;
        this.id = id; this.machine = machine; this.inputSeparation = inputSeparation; this.maxParallelOwner = maxParallelOwner;
        this.parallelCapacityByTier = parallelCapacityByTier;
        this.machineModes = machineModes;
    }

    /** 仅供五个精确蒸汽叶；两根持久压力级是结构缓存，同机保持、新机重新扫描，不作玩家配置。 */
    private static GregTechStandardControllerType steam(String leaf, int id, String machine) {
        String type = ROOT + "steam.MTESteam" + leaf;
        return new GregTechStandardControllerType(type, STEAM, type, type, id, machine, false, type);
    }

    /** 只供表内精确 GT++ 叶类复用父合同，不按运行时继承自动扩准入。 */
    private static GregTechStandardControllerType gtpp(String type, int id, String machine, boolean inputSeparation,
        IntUnaryOperator parallel, GregTechDerivedControllerCapacity derived) {
        String loadOwner = type.equals(GTPP_PRODUCTION + "MTEAlloyBlastSmelter")
            || type.equals(GTPP_PROCESSING + "MTEIndustrialWireMillLegacy")
            || type.equals(GTPP_PROCESSING + "MTEIndustrialMixerLegacy") ? type : GTPP;
        String capacityOwner = parallel != null || derived != null ? type : MULTI;
        return new GregTechStandardControllerType(type, GTPP, EXTENDED, loadOwner, id, machine, inputSeparation,
            capacityOwner, parallel, MachineModes.NONE, derived);
    }

    /** 净水两叶沿Base存档，其余叶追加周期字段；公开机器容量始终独立归Multi。 */
    private static GregTechStandardControllerType purification(String leaf, int id, String name, boolean leafSave) {
        GregTechControllerFamily family = GregTechControllerFamily.PURIFICATION_UNIT;
        String type = GregTechPurificationFacts.PREFIX + leaf, saved = leafSave ? type : family.parent;
        return new GregTechStandardControllerType(type, family.parent, saved, saved, id, "multimachine.purificationunit" + name,
            false, MULTI, null, MachineModes.NONE, null, family);
    }

    /** 三型沿共同Base存档，配置并行与机器容量分责。 */
    private static GregTechStandardControllerType airFilter(int tier, int id, String machine) {
        String type = ROOT + "MTEAirFilter" + tier;
        return new GregTechStandardControllerType(type, GregTechControllerFamily.AIR_FILTER.parent,
            GregTechControllerFamily.AIR_FILTER.parent, GregTechControllerFamily.AIR_FILTER.parent, id, machine, false,
            MULTI, null, MachineModes.NONE, null, GregTechControllerFamily.AIR_FILTER);
    }

    private static GregTechStandardControllerType gtppLeaf(String type, int id, String machine, boolean capacityAtLeaf, GregTechDerivedControllerCapacity derived) {
        return new GregTechStandardControllerType(type, GTPP, type, type, id, machine, false,
            capacityAtLeaf ? type : MULTI, null, MachineModes.NONE, derived);
    }

    /** 普通槽1转子仍由完整库存资源表达；XL转子属于独立外仓，派生计数只作现场核验。 */
    private static GregTechStandardControllerType turbine(String type, int id, String machine, GregTechControllerFamily family) {
        return new GregTechStandardControllerType(type, family.parent, family.parent, family.parent, id, machine, false,
            family == GregTechControllerFamily.XL_TURBINE || family == GregTechControllerFamily.MODERN_XL_TURBINE ? family.parent : MULTI, null, MachineModes.NONE,
            family == GregTechControllerFamily.XL_TURBINE ? GregTechDerivedControllerCapacity.XL_TURBINE
                : family == GregTechControllerFamily.MODERN_XL_TURBINE ? GregTechDerivedControllerCapacity.MODERN_XL_TURBINE : null, family);
    }
    /** Fusion无独立固定容量Store；能源迁移继续由公共资源及原始载体门禁裁决。 */
    private static GregTechStandardControllerType fusion(String type, int id, String machine) {
        GregTechControllerFamily family = GregTechControllerFamily.FUSION;
        return new GregTechStandardControllerType(type, family.parent, ENHANCED, family.parent, id, machine, false,
            MULTI, null, MachineModes.NONE, null, family);
    }
    private static GregTechStandardControllerType driller(String leaf, int id, String name, GregTechControllerFamily family) {
        return new GregTechStandardControllerType(ROOT + leaf, family.parent, family.parent, family.parent, id, "multimachine." + name,
            false, MULTI, null, MachineModes.NONE, null, family);
    }
    private static GregTechStandardControllerType finalController(String type, String parent, int id, String machine,
        boolean separated, String capacityOwner, GregTechDerivedControllerCapacity capacity) {
        return new GregTechStandardControllerType(type, parent, type, type, id, machine, separated, capacityOwner, null, MachineModes.NONE, capacity);
    }
    boolean finalWaveController() { return this == ORE_FACTORY_LEGACY || this == ORE_FACTORY || this == NEUTRALIZATION_ENGINE
        || this == WORMHOLE || this == EXOFOUNDRY || this == MOLECULAR_ASSEMBLER; }
    /** 独立配置与资源模块覆盖的精确身份，共享普通双槽恢复声明；不按继承扩大许可。 */
    boolean specializedController() {
        return finalWaveController() || this == PCB_FACTORY || this == PCB_BIO_CHAMBER || this == PCB_COOLING_TOWER || flotationFamily()
            || this == HIP_COMPRESSOR || this == BLACK_HOLE_COMPRESSOR || this == PLASMA_FORGE || ttFuelFamily()
            || this == POWER_SUBSTATION || this == SPINMATRON || this == DECAY_WAREHOUSE || this == QUANTUM_FORCE_TRANSFORMER;
    }
    boolean flotationFamily() { return this == FLOTATION_CELL || this == FLOTATION_CELL_LEGACY; }
    boolean ttFuelFamily() { return family == GregTechControllerFamily.TT_FUEL; }

    boolean heatExchangerAlignment() { return this == HEAT_EXCHANGER || this == GTPP_ADVANCED_HEAT_EXCHANGER; }
    boolean drillerFamily() { return family == GregTechControllerFamily.OIL_DRILL || family == GregTechControllerFamily.ORE_DRILL
        || family == GregTechControllerFamily.BACKFILLER; }

    private static GregTechStandardControllerType beamController(GregTechBeamControllerFacts.Kind kind, boolean inputSeparation) {
        return new GregTechStandardControllerType(kind.type, BEAM_BASE, kind.type, kind.type, kind.id, kind.machine, inputSeparation,
            kind == GregTechBeamControllerFacts.Kind.CRAFTER ? kind.type : MULTI, null, MachineModes.NONE, null, null);
    }
    public boolean baseFacingFamily() { return family == GregTechControllerFamily.BASE_FACING; }
    public String poseProfileId() { return baseFacingFamily() ? club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBaseFacingProfile.ID
        : club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAlignmentProfile.ID; }
    private static GregTechStandardControllerType nano(String leaf, int id, String name) {
        GregTechControllerFamily family = GregTechControllerFamily.NANO_MODULE;
        String type = ROOT + "nanochip.modules." + leaf;
        String saved = id == 9504 || id == 9506 || id == 9510 ? type : family.parent;
        return new GregTechStandardControllerType(type, family.parent, saved, saved, id, "multimachine.nanochipmodule." + name,
            id != 9510, MULTI, null, MachineModes.NONE, null, family);
    }
    boolean nanoModuleFamily() { return family == GregTechControllerFamily.NANO_MODULE; }
    boolean defaultNanoInputSeparation() { return this != NANO_ASSEMBLY_MATRIX && this != NANO_ENCASEMENT_WRAPPER; }
    String defaultNanoInputSeparationOwner() { return defaultNanoInputSeparation() ? parent : type; }

    boolean purificationFamily() { return this == PURIFICATION_PLANT || family == GregTechControllerFamily.PURIFICATION_UNIT; }
    boolean airFilterFamily() { return family == GregTechControllerFamily.AIR_FILTER; }
    boolean beamFamily() { return this == BEAM_MIRROR || this == BEAM_SPLITTER || this == BEAM_COLLIDER || this == BEAM_CRAFTER || this == BEAM_STABILIZER; }
    boolean fusionFamily() { return family == GregTechControllerFamily.FUSION; }
    String itemCallbacksOwner() { return this == GTPP_MACERATOR_LEGACY ? type : GregTechMetaFacts.COMMON; }

    boolean modernXLTurbineFamily() { return family == GregTechControllerFamily.MODERN_XL_TURBINE; }
    boolean turbineFamily() { return family == GregTechControllerFamily.LEGACY_TURBINE
        || family == GregTechControllerFamily.MODERN_TURBINE || family == GregTechControllerFamily.XL_TURBINE || modernXLTurbineFamily(); }
    boolean gtppFamily() { return GTPP.equals(parent) || family == GregTechControllerFamily.XL_TURBINE; }
    public boolean steamFamily() { return STEAM.equals(parent); }
    boolean legacyCombustionEngine() { return this == DIESEL_ENGINE_LEGACY || this == EXTREME_DIESEL_ENGINE_LEGACY; }
    boolean combustionEngine() { return legacyCombustionEngine() || this == LARGE_COMBUSTION_ENGINE || this == EXTREME_COMBUSTION_ENGINE; }
    /** 客户端沿同一型号声明校验只读纹理入口，不运行原生绘制。 */
    public String staticBodyCasingOwner() { return specializedController() || purificationFamily() || baseFacingFamily() || this == NANO_COMPLEX ? type : parent; }
    public String textureOwner() {
        if (this == GTPP_NUCLEAR_REACTOR || this == GTPP_SOLAR_TOWER) return type;
        if (specializedController()) return this == FLOTATION_CELL_LEGACY ? GTPP : type;
        if (beamFamily() || purificationFamily() || baseFacingFamily() || this == NANO_COMPLEX || this == NANO_BOARD_PROCESSOR) return type;
        if (drillerFamily()) return family == GregTechControllerFamily.OIL_DRILL ? parent : GregTechDrillerFacts.BASE;
        if (modernXLTurbineFamily()) return parent;
        if (nanoModuleFamily()) return type;
        if (fusionFamily()) return this == FUSION_MK4 || this == FUSION_MK5 ? type : parent;
        return turbineFamily() && family != GregTechControllerFamily.XL_TURBINE ? type
            : family != null ? family.parent : steamFamily() ? STEAM : gtppFamily() ? GTPP : type;
    }

    enum LegacyMode {
        // 新增GT++旧键经原生数值窄化读取；保持既有型号自己的精确历史类型不变。
        INT(3, false), BOOLEAN(1, true), NUMERIC_INT(99, false), NUMERIC_BOOLEAN(99, true);
        final int nbtType;
        final boolean booleanValue;
        LegacyMode(int nbtType, boolean booleanValue) { this.nbtType = nbtType; this.booleanValue = booleanValue; }
    }

    /** 有序旧来源只校验首个存在者；布尔真值按所属原生旧版编号映射，不改变其他机型的true=1。 */
    static final class LegacySource {
        final String key;
        final LegacyMode mode;
        final int trueCode, falseCode;
        private LegacySource(String key, LegacyMode mode) { this(key, mode, 1, 0); }
        private LegacySource(String key, LegacyMode mode, int trueCode, int falseCode) {
            this.key = key; this.mode = mode; this.trueCode = trueCode; this.falseCode = falseCode;
        }
    }

    /** 按原生公布顺序声明配方表，模式编号独立固定。 */
    static final class MachineModes {
        private static final MachineModes NONE = new MachineModes(new LegacySource[0], null);
        final String nextOwner;
        final List<LegacySource> legacySources;
        final List<Mode> availableOrder, byCode;
        private MachineModes(String legacyKey, String nextOwner, Mode... available) {
            this(legacyKey, LegacyMode.INT, nextOwner, available);
        }
        private MachineModes(String legacyKey, LegacyMode legacyMode, String nextOwner, Mode... available) {
            this(new LegacySource[] {new LegacySource(legacyKey, legacyMode)}, nextOwner, available);
        }
        private MachineModes(LegacySource[] legacySources, String nextOwner, Mode... available) {
            this.legacySources = Collections.unmodifiableList(Arrays.asList(legacySources.clone()));
            this.nextOwner = nextOwner;
            availableOrder = Collections.unmodifiableList(Arrays.asList(available.clone()));
            Mode[] indexed = new Mode[available.length];
            for (Mode mode : available) {
                if (mode.code < 0 || mode.code >= indexed.length || indexed[mode.code] != null)
                    throw new IllegalArgumentException("GT工作模式声明编号须连续且唯一");
                indexed[mode.code] = mode;
            }
            byCode = Collections.unmodifiableList(Arrays.asList(indexed));
        }
        boolean isEmpty() { return byCode.isEmpty(); }
        int code(String name) {
            for (Mode mode : byCode) if (mode.name.equals(name)) return mode.code;
            return -1;
        }
    }
    static final class Mode {
        final int code;
        final String name, recipeField;
        private Mode(int code, String name, String recipeField) {
            this.code = code;
            this.name = name;
            this.recipeField = recipeField;
        }
    }

    /** 所属原型的默认姿态声明：水平控制器只保留直立四向及水平镜像。 */
    boolean horizontalAlignment() { return this == FLOTATION_CELL || this == PURIFICATION_CLARIFIER || this == PURIFICATION_FLOCCULATION || airFilterFamily() || drillerFamily() || this == DISTILLATION || this == ALGAE_POND || this == ORE_WASHING || this == INDUSTRIAL_CHEMICAL_BATH || this == INDUSTRIAL_FISHING_POND || this == STEAM_WATER_PUMP || this == GTPP_ALGAE_POND_LEGACY || this == GTPP_FISHING_POND_LEGACY || this == GTPP_SPARGE_TOWER || this == GTPP_WASH_PLANT_LEGACY || this == GTPP_ADVANCED_DISTILLATION; }

    boolean hasMagnetParallelCapacity() { return this == ELECTROMAGNETIC_SEPARATOR; }

    /** 这些精确叶getter恒定分离；UI仍继承“不开放切换”，不能把backing字段当有效配置。 */
    boolean fixedInputSeparation() { return this == BLACK_HOLE_COMPRESSOR || this == GTPP_ALLOY_SMELTER || this == GTPP_EXTRUDER_LEGACY || this == GTPP_CUTTER_LEGACY || this == GTPP_PLATE_PRESS_LEGACY || this == FLUID_SHAPER; }

    /** 工业 Chisel 保留两槽 backing，叶方法限制自动化的槽位资格。 */
    String validSlotOwner() { return this == INDUSTRIAL_CHISEL ? type : MULTI; }

    String inputSeparationOwner() {
        if (this == NANO_SPLITTER) return type;
        if (nanoModuleFamily()) return parent;
        return inputSeparation ? type : MULTI;
    }

    String voidingOwner(String name) {
        if (fixedVoidingMode()) return type;
        return "getDefaultVoidingMode".equals(name) ? "gregtech.api.interfaces.tileentity.IVoidable" : MULTI;
    }

    boolean restrictedVoidingChoice() {
        return family == GregTechControllerFamily.PURIFICATION_UNIT;
    }

    boolean fixedVoidingMode() {
        return this == DECAY_WAREHOUSE;
    }

    String recipeLockOwner() {
        return flotationFamily() ? type : MULTI;
    }

    String maxInputVoltageOwner() {
        if (baseFacingFamily()) return MULTI;
        return gtppFamily() ? EXTENDED : parent;
    }

    boolean supportsNativeMachineModeSwitch() {
        return this == DECAY_WAREHOUSE || this == BEAM_COLLIDER || !machineModes.isEmpty();
    }

    /** 方法只声明偏离公共 ABI 的精确叶；资格真假仍由该次用途的原型核验决定。 */
    enum Configuration {
        BATCH("supportsBatchMode", ORE_FACTORY_LEGACY, EXOFOUNDRY, QUANTUM_FORCE_TRANSFORMER, SOLAR_FACTORY,
            OIL_DRILL_INFINITE_LEGACY, OIL_DRILL_INFINITE, GTPP_THERMAL_BOILER_LEGACY, GTPP_TREE_FARM_LEGACY),
        VOID_PROTECTION("supportsVoidProtection", ORE_FACTORY, EXOFOUNDRY, PLASMA_MIXER, BEAM_CRAFTER),
        RECIPE_LOCK("supportsSingleRecipeLocking", ORE_FACTORY, WORMHOLE, MOLECULAR_ASSEMBLER, PLASMA_FORGE,
            POWER_SUBSTATION, DECAY_WAREHOUSE, PURIFICATION_PLANT, RESEARCH_COMPLETER, SOLAR_FACTORY, HEAT_EXCHANGER,
            GTPP_ADVANCED_HEAT_EXCHANGER, GTPP_SOLAR_TOWER, GTPP_ROCKET_ENGINE, ASSEMBLY_LINE, TREE_FARM, ALGAE_POND,
            INDUSTRIAL_CHISEL, GTPP_CHISEL_LEGACY, STEAM_WATER_PUMP, MULTI_FURNACE, GTPP_ALGAE_POND_LEGACY,
            GTPP_SEMIFLUID_GENERATOR, GTPP_THERMAL_BOILER_LEGACY, GTPP_SPARGE_TOWER, GTPP_TREE_FARM_LEGACY),
        POWER_PANEL("supportsPowerPanel", ORE_FACTORY_LEGACY, ORE_FACTORY, NEUTRALIZATION_ENGINE, WORMHOLE,
            PLASMA_MIXER, HEAT_EXCHANGER, GTPP_ADVANCED_HEAT_EXCHANGER, GTPP_NUCLEAR_REACTOR, GTPP_SOLAR_TOWER,
            GTPP_ROCKET_ENGINE, ALGAE_POND, MULTI_FURNACE, STEAM_WATER_PUMP, GTPP_ALGAE_POND_LEGACY,
            GTPP_SEMIFLUID_GENERATOR, GTPP_THERMAL_BOILER_LEGACY),
        MACHINE_MODE("supportsMachineModeSwitch", DECAY_WAREHOUSE, BEAM_COLLIDER),
        BATCH_ENABLED("isBatchModeEnabled", TREE_FARM, GTPP_TREE_FARM_LEGACY),
        SEPARATION_ENABLED("isInputSeparationEnabled"),
        VOIDING_MODES("getAllowedVoidingModes", ASSEMBLY_LINE);

        private static final Configuration[] METHODS = values();
        private final String method;
        private final Set<GregTechStandardControllerType> leaves;

        Configuration(String method, GregTechStandardControllerType... leaves) {
            this.method = method;
            this.leaves = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(leaves)));
        }

        String defaultOwner() {
            return this == VOIDING_MODES ? "gregtech.api.interfaces.tileentity.IVoidable" : MULTI;
        }

        static Configuration resolve(String name) {
            for (Configuration declaration : METHODS) {
                if (declaration.method.equals(name)) return declaration;
            }
            throw new IllegalArgumentException("未声明的标准控制器配置方法：" + name);
        }
    }

    String configurationOwner(String name) {
        Configuration key = Configuration.resolve(name);
        if (key.leaves.contains(this)) return type;
        if (key == Configuration.SEPARATION_ENABLED && fixedInputSeparation()) return type;
        if (key == Configuration.RECIPE_LOCK && baseFacingFamily()) return type;
        if (key == Configuration.POWER_PANEL && family == GregTechControllerFamily.PCB_UPGRADE) return parent;
        if (specializedController() || beamFamily() || baseFacingFamily() || this == PURIFICATION_PLANT
            || this == RESEARCH_COMPLETER || this == PLASMA_MIXER || this == SOLAR_FACTORY || this == HEAT_EXCHANGER) {
            return specializedOwner(key);
        }
        if (family != null) return family.configurationOwner(key);
        return standardOwner(key);
    }

    private String specializedOwner(Configuration key) {
        if (key == Configuration.BATCH || key == Configuration.VOID_PROTECTION) {
            if (this == FLOTATION_CELL_LEGACY || this == POWER_SUBSTATION) return GTPP;
            if (this == PCB_FACTORY || this == FLOTATION_CELL || this == HIP_COMPRESSOR || this == BLACK_HOLE_COMPRESSOR
                || this == PLASMA_FORGE || this == TT_FUEL_REFINERY || this == SPINMATRON) return type;
        }
        return key.defaultOwner();
    }

    private String standardOwner(Configuration key) {
        switch (key) {
            case BATCH:
            case VOID_PROTECTION:
                if (steamFamily()) return key == Configuration.BATCH ? MULTI : STEAM;
                if (combustionEngine()) return MULTI;
                return gtppFamily() ? GTPP : type;
            case MACHINE_MODE:
                return machineModes.isEmpty() ? MULTI : type;
            case RECIPE_LOCK:
                return legacyCombustionEngine() ? LEGACY_DIESEL_CLASS : MULTI;
            case POWER_PANEL:
                if (legacyCombustionEngine()) return LEGACY_DIESEL_CLASS;
                return combustionEngine() ? type : MULTI;
            default:
                return key.defaultOwner();
        }
    }

    /** 三台 GT++ 控制器保留同一注册名和模式，直接继承扩展电力基类后，配置与外观入口改由叶类提供。 */
    public final class NativeLayout {
        final boolean directPowerBase;
        final boolean separated;
        final String loadOwner;
        public final String parent;
        public final String textureOwner;

        private NativeLayout(Class<?> implementation) {
            GregTechStandardControllerType model = GregTechStandardControllerType.this;
            directPowerBase = (model == GTPP_DEHYDRATOR || model == GTPP_ALLOY_BLAST || model == GTPP_ELEMENTAL_DUPLICATOR)
                && type.equals(implementation.getName()) && EXTENDED.equals(implementation.getSuperclass().getName());
            parent = directPowerBase ? EXTENDED : model.parent;
            loadOwner = directPowerBase ? EXTENDED : model.loadOwner;
            textureOwner = directPowerBase ? type : model.textureOwner();
            separated = model.inputSeparation || directPowerBase && model == GTPP_DEHYDRATOR;
        }

        String separationOwner() {
            return directPowerBase && separated ? type : inputSeparationOwner();
        }

        String owner(String name) {
            if (directPowerBase && ("supportsBatchMode".equals(name) || "supportsVoidProtection".equals(name))) {
                return type;
            }
            return configurationOwner(name);
        }
    }

    public NativeLayout layout(Class<?> implementation) {
        return new NativeLayout(implementation);
    }

    public static GregTechStandardControllerType find(Object prototype) {
        return prototype == null ? null : TYPES.get(prototype.getClass().getName());
    }
}
