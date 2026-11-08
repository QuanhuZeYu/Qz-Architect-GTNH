package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import java.util.function.IntFunction;

import net.minecraft.block.Block;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.IBlockContainer;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.render.ISBRWorldContext;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchAppearance;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiInputProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCompressedInputProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHeatSensorProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPHSensorProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechToxicSensorProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNeutronSensorProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLensProfile;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechLensBinding;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechHatchContext;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechActiveCasingContent;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechBlockContent;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechActiveCasingSemantics;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDroneProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAlignmentProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;

/** MIT；标准Hatch的底纹与前面层只作为数据解释，完整cube和盖板仍由机器共同网格输出。 */
@SideOnly(Side.CLIENT)
final class GregTechHatchTextures {
    private static final String ROOT = "gregtech.api.metatileentity.", HATCH = ROOT + "implementations.MTEHatch",
        INPUT = HATCH + "InputBus", COMPRESSED_INPUT = INPUT + "Compressed", FLUID_INPUT = HATCH + "Input", MULTI_INPUT = HATCH + "MultiInput", OUTPUT_BUS = HATCH + "OutputBus", COMPRESSED_OUTPUT = OUTPUT_BUS + "Compressed", OUTPUT = HATCH + "Output", GIANT_OUTPUT = "bartworks.common.tileentities.tiered.MTEGiantOutputHatch", VOID_FLUID = HATCH + "Void", VOID_ITEM = HATCH + "VoidBus",
        DOWNLINK = "gregtech.common.tileentities.machines.multi.drone.MTEHatchDroneDownLink", MAINTENANCE = HATCH + "Maintenance",
        HUMONGOUS = "bartworks.common.tileentities.tiered.MTEHumongousInputHatch", BW_COMPRESSED_INPUT = "bartworks.common.tileentities.tiered.MTECompressedFluidHatch", MUFFLER = HATCH + "Muffler",
        ME_INPUT_BUS = "gregtech.common.tileentities.machines.MTEHatchInputBusME", ME_INPUT = "gregtech.common.tileentities.machines.MTEHatchInputME",
        ME_OUTPUT_BUS = "gregtech.common.tileentities.machines.outputme.MTEHatchOutputBusME", ME_OUTPUT = "gregtech.common.tileentities.machines.outputme.MTEHatchOutputME",
        DATA_ACCESS = HATCH + "DataAccess", PATTERN_PROVIDER = "gregtech.common.tileentities.machines.MTEHatchPatternProvider",
        GTPP_HATCH = "gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.MTEHatch", CHISEL_BUS = GTPP_HATCH + "ChiselBus",
        SOLIDIFIER = GTPP_HATCH + "Solidifier", ADVANCED_MUFFLER = GTPP_HATCH + "MufflerAdvanced",
        GTPP_TEXTURES = "gtPlusPlus.xmod.gregtech.common.blocks.textures.TexturesGtBlock",
        HEAT_SENSOR = "gregtech.common.tileentities.machines.MTEHeatSensor", PH_SENSOR = "gregtech.common.tileentities.machines.multi.purification.MTEHatchPHSensor",
        TOXIC_SENSOR = "gregtech.common.tileentities.machines.multi.MTEToxicResidueSensor", NEUTRON_SENSOR = "goodgenerator.blocks.tileEntity.GTMetaTileEntity.MTENeutronSensor",
        LENS_HOUSING = "gregtech.common.tileentities.machines.multi.purification.MTEHatchLensHousing",
        LENS_INDICATOR = "gregtech.common.tileentities.machines.multi.purification.MTEHatchLensIndicator",
        ENERGY = HATCH + "Energy", DYNAMO = HATCH + "Dynamo", MULTI = "tectech.thing.metaTileEntity.hatch.MTEHatch",
        ENERGY_MULTI = MULTI + "EnergyMulti", DYNAMO_MULTI = MULTI + "DynamoMulti", BASIC_TANK = ROOT + "implementations.MTEBasicTank",
        TIERED = ROOT + "implementations.MTETieredMachineBlock", COMMON = ROOT + "CommonMetaTileEntity";
    private static final int INPUT_KIND = 0, ITEM_OUTPUT_KIND = 1, FLUID_OUTPUT_KIND = 2, FLUID_INPUT_KIND = 3, DOWNLINK_KIND = 4,
        ENERGY_KIND = 5, DYNAMO_KIND = 6, ENERGY_MULTI_KIND = 7, DYNAMO_MULTI_KIND = 8, MULTI_INPUT_KIND = 9, MUFFLER_KIND = 10, HEAT_SENSOR_KIND = 11, PH_SENSOR_KIND = 12, TOXIC_SENSOR_KIND = 13, NEUTRON_SENSOR_KIND = 14, ME_ITEM_KIND = 15, ME_FLUID_KIND = 16, ME_ITEM_OUTPUT_KIND = 17, ME_FLUID_OUTPUT_KIND = 18, DATA_ACCESS_KIND = 19, PATTERN_PROVIDER_KIND = 20,
        CHISEL_BUS_KIND = 21, SOLIDIFIER_KIND = 22, ADVANCED_MUFFLER_KIND = 23, VOID_FLUID_KIND = 24, VOID_ITEM_KIND = 25, LENS_INDICATOR_KIND = 26, DYNAMO_BUFFER_KIND = 27, LOCKED_FLUID_KIND = 28;
    private static final Map<LayerKey, List<GregTechMachineTextures.Layer>> LAYERS = new HashMap<>();
    private static final Map<ForgeGregTechMachines.Definition, Map<LayerKey, List<GregTechMachineTextures.Layer>>> ENERGY_LAYERS = new WeakHashMap<>();
    private static final Map<Class<?>, Abi> ABIS = new HashMap<>();
    private static long resourceRevision = Long.MIN_VALUE, blockResourceRevision = Long.MIN_VALUE, blockTableRevision = Long.MIN_VALUE;

    private GregTechHatchTextures() {}

    static synchronized IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
        SemanticValue state, int color, int facing, ForgeBlockContent source) {
        Object prototype = definition.prototype();
        Class<?> type = prototype.getClass();
        int energyKind = energyKind(type.getName()), sensorKind = sensorKind(type.getName()), meKind = meInputKind(type.getName()),
            meOutputKind = meOutputKind(type.getName()), dataPortKind = dataPortKind(type.getName()), gtppKind = gtppKind(type.getName());
        final int kind;
        final GregTechMachineTextures.Pose pose;
        if (inputBus(type.getName())) {
            kind = INPUT_KIND; pose = null;
            // 普通及压缩InputBus只读自身正式开关；背景由共同捕获观察提供，AE实物与电路位置仍由非客户端核。
            if (!definition.profiles.has(GregTechMetaProfiles.INPUT_BUS) || GregTechMetaProfiles.values(state, GregTechMetaProfiles.INPUT_BUS) == null)
                throw gap("输入总线缺少固定正式配置");
            if (LENS_HOUSING.equals(type.getName())) lens(definition, state, false);
            if (club.heiqi.qz_architect.gtnh.forge.content.GregTechExtrusionBinding.supported(prototype)) {
                try { club.heiqi.qz_architect.gtnh.forge.content.GregTechExtrusionBinding.requireAppearance(definition); }
                catch (java.io.IOException unavailable) { throw gap(unavailable.getMessage()); }
            }
            if (COMPRESSED_INPUT.equals(type.getName())) {
                if (!definition.profiles.has(GregTechCompressedInputProfile.ID)) throw gap("压缩InputBus缺少固定配置与资源owner");
                String configProblem = GregTechCompressedInputProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechCompressedInputProfile.ID));
                if (!configProblem.isEmpty()) throw gap(configProblem);
            }
        } else if (fluidInput(type.getName()) || club.heiqi.qz_architect.gtnh.forge.content.GregTechMultiInputBinding.supportedType(type.getName()) || outputBus(type.getName()) || OUTPUT.equals(type.getName()) || GIANT_OUTPUT.equals(type.getName())) {
            kind = club.heiqi.qz_architect.gtnh.forge.content.GregTechMultiInputBinding.supportedType(type.getName()) ? MULTI_INPUT_KIND : fluidInput(type.getName()) ? FLUID_INPUT_KIND
                : outputBus(type.getName()) ? ITEM_OUTPUT_KIND : FLUID_OUTPUT_KIND;
            pose = null;
            String specific = kind == FLUID_INPUT_KIND || kind == MULTI_INPUT_KIND ? GregTechHatchProfiles.FLUID_INPUT_ID
                : kind == ITEM_OUTPUT_KIND ? GregTechHatchProfiles.ITEM_OUTPUT_ID : GregTechHatchProfiles.FLUID_OUTPUT_ID;
            if (!definition.profiles.has(specific) || GregTechMetaProfiles.values(state, specific) == null)
                throw gap("标准输入/输出仓缺少固定正式配置");
            if (COMPRESSED_OUTPUT.equals(type.getName())) {
                if (!definition.profiles.has(GregTechCompressedInputProfile.ID)) throw gap("压缩OutputBus缺少固定配置与资源owner");
                String configProblem = GregTechCompressedInputProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechCompressedInputProfile.ID));
                if (!configProblem.isEmpty()) throw gap(configProblem);
            }
            if (kind == MULTI_INPUT_KIND) {
                if (!definition.profiles.has(GregTechMultiInputProfile.ID)) throw gap("普通MultiInput缺少固定四槽布局profile");
                String layoutProblem = GregTechMultiInputProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechMultiInputProfile.ID));
                if (!layoutProblem.isEmpty()) throw gap(layoutProblem);
            }
        } else if (VOID_FLUID.equals(type.getName()) || VOID_ITEM.equals(type.getName())) {
            kind = VOID_FLUID.equals(type.getName()) ? VOID_FLUID_KIND : VOID_ITEM_KIND; pose = null;
            String profile = kind == VOID_FLUID_KIND ? GregTechHatchProfiles.FLUID_OUTPUT_ID : "gregtech:void_hatch";
            if (!definition.profiles.has(profile) || GregTechMetaProfiles.values(state, profile) == null)
                throw gap("虚空仓缺少所属过滤配置");
        } else if (LENS_INDICATOR.equals(type.getName())) {
            kind = LENS_INDICATOR_KIND; pose = null;
            lens(definition, state, true);
        } else if (meKind >= 0 || meOutputKind >= 0) {
            kind = meKind >= 0 ? meKind : meOutputKind; pose = null;
        } else if (dataPortKind >= 0) {
            kind = dataPortKind; pose = null;
        } else if (club.heiqi.qz_architect.gtnh.forge.content.GregTechLockedFluidHatchBinding.TYPE.equals(type.getName())) {
            kind = LOCKED_FLUID_KIND; pose = null;
            String id = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLockedFluidHatchProfile.ID;
            if (!definition.profiles.has(id)) throw gap("固定流体仓缺少所属配置");
            String problem = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLockedFluidHatchProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, id), state);
            if (!problem.isEmpty()) throw gap(problem);
        } else if (gtppKind >= 0) {
            kind = gtppKind; pose = null;
        } else if (MUFFLER.equals(type.getName())) {
            kind = MUFFLER_KIND; pose = null;
        } else if (sensorKind >= 0) {
            kind = sensorKind; pose = null;
            String profile = kind == HEAT_SENSOR_KIND ? GregTechHeatSensorProfile.ID : kind == PH_SENSOR_KIND ? GregTechPHSensorProfile.ID
                : kind == TOXIC_SENSOR_KIND ? GregTechToxicSensorProfile.ID : GregTechNeutronSensorProfile.ID;
            int metaId = kind == HEAT_SENSOR_KIND ? 3009 : kind == PH_SENSOR_KIND ? 9407 : kind == TOXIC_SENSOR_KIND ? 3019 : 32012;
            if (definition.pipe || definition.id != metaId || !definition.profiles.has(profile))
                throw gap("传感器缺少精确型号与固定所属profile");
        } else if (energyKind >= 0) {
            kind = energyKind; pose = null;
        } else if (DOWNLINK.equals(type.getName())) {
            kind = DOWNLINK_KIND;
            SemanticValue config = GregTechMetaProfiles.values(state, GregTechDroneProfiles.DOWNLINK_ID);
            if (!definition.profiles.has(GregTechDroneProfiles.DOWNLINK_ID) || !GregTechDroneProfiles.DOWNLINK.validate(config).isEmpty())
                throw gap("Downlink缺少固定key/rotation配置");
            if (facing < 0 || facing > 5 || !GregTechMetaState.SIDES.get(facing).equals(SemanticFields.text(state, "facing")))
                throw gap("Downlink正式front与共同六侧不符");
            pose = new GregTechMachineTextures.Pose(GregTechAlignmentProfile.rotationPose(GregTechMetaState.SIDES.get(facing),
                GregTechDroneProfiles.ROTATIONS.indexOf(SemanticFields.text(config, "rotation")), 0));
        } else throw gap("尚未声明该Hatch原型的前面材质：" + type.getName());
        if (!definition.profiles.has(GregTechHatchProfiles.APPEARANCE_ID)) throw gap("仓室缺少固定背景观察能力");
        // 捕获背景只作预览；新旧资料统一由纯入口读取，施工时默认或控制器派生归其它职责。
        final SemanticValue appearance = GregTechHatchAppearance.observed(state);
        String appearanceProblem = GregTechHatchAppearance.validate(appearance);
        if (!appearanceProblem.isEmpty()) throw gap("仓室背景观察不可用：" + appearanceProblem);
        if (color < -1 || color > 15 || facing < 0 || facing > 5) throw gap("颜色或六侧朝向无效");
        int tier, amperes;
        IIconContainer module;
        try {
            Abi abi = ABIS.get(type);
            if (abi == null) { abi = new Abi(type); ABIS.put(type, abi); }
            tier = abi.tier.getByte(prototype);
            if (meKind >= 0 && tier != meInputTier(definition, meKind, (String) abi.metaName.invoke(prototype), abi.autoPullAvailable.getBoolean(prototype)))
                throw gap("ME输入仓等级与精确原注册型号不符");
            if (meOutputKind >= 0 && tier != meOutputTier(definition, meOutputKind, (String) abi.metaName.invoke(prototype)))
                throw gap("ME输出仓等级与精确原注册型号不符");
            if (dataPortKind >= 0 && tier != dataPortTier(definition, dataPortKind, (String) abi.metaName.invoke(prototype)))
                throw gap("数据仓等级与精确原注册型号不符");
            if (gtppKind >= 0 && tier != gtppTier(definition, gtppKind, (String) abi.metaName.invoke(prototype)))
                throw gap("GT++仓等级与精确原注册型号不符");
            amperes = kind == DYNAMO_BUFFER_KIND ? 4 : abi.maxAmperes == null ? 2 : abi.maxAmperes.getInt(prototype);
            if (energyKind >= 0) {
                int minimumTier = kind == ENERGY_MULTI_KIND ? 4 : kind == DYNAMO_MULTI_KIND ? 3 : 0;
                if (tier < minimumTier || tier > 13 || amperes <= 0) throw gap("能源仓原型等级或final安培规格超出已核域");
            }
            if (energyKind >= 0 || meKind >= 0 || meOutputKind >= 0 || dataPortKind >= 0 || gtppKind >= 0
                || LENS_HOUSING.equals(type.getName()) || LENS_INDICATOR.equals(type.getName())) {
                Object rawTextures = abi.textures.get(prototype);
                if (!(rawTextures instanceof Object[][][]) || ((Object[][][]) rawTextures).length != 0)
                    throw gap("能源仓、ME仓、数据仓或GT++仓原Hatch材质集不再为空，存在尚未解释的附加层");
            }
            if ((LENS_HOUSING.equals(type.getName()) || LENS_INDICATOR.equals(type.getName()))
                && (tier != 8 || !(LENS_HOUSING.equals(type.getName()) ? "hatch.lenshousing" : "hatch.lensindicator").equals(abi.metaName.invoke(prototype))))
                throw gap("透镜仓原型等级或canonical与固定型号不符");
            module = abi.module == null ? null : (IIconContainer) abi.module.get(null);
            if (kind == LENS_INDICATOR_KIND && (module != Textures.BlockIcons.OVERLAY_HATCH_PH_SENSOR
                || abi.lensGlow.get(null) != Textures.BlockIcons.OVERLAY_HATCH_PH_SENSOR_GLOW))
                throw gap("透镜指示仓原静态前口图标与已核正常图层不符");
            if (kind == DOWNLINK_KIND && module == null) throw gap("Downlink原moduleActive图标尚未注册");
            if (sensorKind >= 0 && module == null) throw gap("传感器原前口图标尚未注册");
            if (dataPortKind >= 0 && module == null) throw gap("数据仓原静态前口图标尚未注册");
            if (kind == ADVANCED_MUFFLER_KIND && (module == null || module.getClass() != abi.module.getType()))
                throw gap("高级Muffler原静态图标未注册或不属已核CustomIcon");
        } catch (ReflectiveOperationException | SecurityException error) {
            throw gap("265标准Hatch材质ABI不可用：" + error.getClass().getSimpleName());
        }
        if (tier < 0 || tier >= 15) throw gap("原型等级超出265机壳纹理表");
        if (kind == MUFFLER_KIND && (tier < 1 || tier > 9)) throw gap("普通Muffler原型等级超出1..9");
        if (sensorKind >= 0 && tier != (sensorKind == NEUTRON_SENSOR_KIND ? 5 : 7)) throw gap("传感器原型等级与固定型号不符");
        if (HUMONGOUS.equals(type.getName()) && tier != 13) throw gap("Humongous输入仓原型不是固定tier13");
        if (COMPRESSED_INPUT.equals(type.getName()) && (tier < 6 || tier > 13)) throw gap("压缩InputBus原型等级超出6..13");
        if (COMPRESSED_OUTPUT.equals(type.getName()) && (tier < 6 || tier > 13)) throw gap("压缩OutputBus原型等级超出6..13");
        if (kind == MULTI_INPUT_KIND && (tier < 4 || tier > 13)) throw gap("普通MultiInput原型等级超出4..13");
        GregTechHatchContext contexts = definition.profiles.hatchContext();
        final int textureId;
        try { textureId = contexts.textureId(appearance); }
        catch (IOException unavailable) { throw gap(unavailable.getMessage()); }
        long revision = GregTechMachineResources.revision(), blocks = GregTechBlockResources.revision();
        if (revision != resourceRevision || blocks != blockResourceRevision || contexts.revision != blockTableRevision) {
            LAYERS.clear(); ENERGY_LAYERS.clear(); resourceRevision = revision; blockResourceRevision = blocks; blockTableRevision = contexts.revision;
        }
        boolean indicators = energyKind < 0 && sensorKind < 0 && meKind < 0 && meOutputKind < 0 && dataPortKind < 0 && kind != LENS_INDICATOR_KIND && kind != MULTI_INPUT_KIND && kind != MUFFLER_KIND && kind != ADVANCED_MUFFLER_KIND && GregTechMachineResources.hatchIndicators();
        // 能源口层由原型final规格冻结；Definition身份隔离同tier的多安培原型，运行Amperes不参与。
        ForgeGregTechMachines.Definition energyDefinition = energyKind >= 0 ? definition : null;
        return side -> layers(kind, tier, color, facing == side, side, indicators, revision, blocks, contexts, appearance, textureId, pose, module, energyDefinition, amperes, source);
    }

    private static synchronized List<GregTechMachineTextures.Layer> layers(int kind, int tier, int color, boolean front, int side,
        boolean indicators, long revision, long blocks, GregTechHatchContext contexts, SemanticValue appearance, int textureId,
        GregTechMachineTextures.Pose pose, IIconContainer module, ForgeGregTechMachines.Definition energyDefinition, int amperes, ForgeBlockContent source) {
        if (side < 0 || side > 5) throw new IllegalArgumentException("Hatch材质面超出六侧");
        if (revision != GregTechMachineResources.revision() || blocks != GregTechBlockResources.revision())
            throw gap("资源代次已变化，等待重编译");
        int style = ((((kind * 15 + tier) * 17 + color + 1) * 6 + side) * 2 + (front ? 1 : 0)) * 2 + (indicators ? 1 : 0);
        long sourceRevision = GregTechActiveCasingSemantics.CASING.equals(SemanticFields.text(appearance, "identity")) ? source.revision() : 0;
        LayerKey key = new LayerKey(appearance, contexts.revision, style, pose == null ? null : pose.value, sourceRevision);
        Map<LayerKey, List<GregTechMachineTextures.Layer>> cache = energyDefinition == null ? LAYERS
            : ENERGY_LAYERS.computeIfAbsent(energyDefinition, ignored -> new HashMap<>());
        Object background = background(contexts, appearance, textureId, tier, color, source);
        List<GregTechMachineTextures.Layer> result = cache.get(key);
        if (result != null) return result;
        if (energyDefinition != null) {
            // 已核本地能源口两态相同；仅正式front叠原能源图标，命名背景保持世界面原编码。
            result = GregTechMachineTextures.layers(front ? new Object[] {background, energyOverlay(kind, tier, amperes)}
                : new Object[] {background}, side);
            if (result.isEmpty()) throw gap("能源仓机壳与口层不可见");
        } else if (kind == ADVANCED_MUFFLER_KIND) {
            // 原两态均为高级排气静态图标；过滤器、污染与粒子归原机运行，APP背景保持共同闭包。
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {background}, side));
            if (layers.isEmpty()) throw gap("高级Muffler机壳背景不可见");
            if (front) layers.addAll(GregTechMachineTextures.iconLayers(module, side, 0xFFFFFF, false));
            result = Collections.unmodifiableList(layers);
        } else if (kind == MUFFLER_KIND) {
            // 原两态口层相同，只按正式front叠图标；污染、粒子和活动观察不进入外观选择。
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {background}, side));
            if (layers.isEmpty()) throw gap("普通Muffler机壳背景不可见");
            if (front) layers.addAll(GregTechMachineTextures.iconLayers(Textures.BlockIcons.OVERLAY_MUFFLER, side, 0xFFFFFF, false));
            result = Collections.unmodifiableList(layers);
        } else if (kind == ME_ITEM_KIND || kind == ME_FLUID_KIND) {
            // 原inactive类型标志的规范静态外观；原active使用另一图标，AE活动不进入本叶，也不叠普通输入管口。
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {background}, side));
            if (layers.isEmpty()) throw gap("ME输入仓机壳背景不可见");
            if (front) {
                IIconContainer icon = kind == ME_ITEM_KIND ? Textures.BlockIcons.OVERLAY_ME_INPUT_HATCH : Textures.BlockIcons.OVERLAY_ME_INPUT_FLUID_HATCH;
                if (icon == null) throw gap("ME输入仓原静态前口图标未注册");
                layers.addAll(GregTechMachineTextures.iconLayers(icon, side, 0xFFFFFF, false));
            }
            result = Collections.unmodifiableList(layers);
        } else if (kind == ME_ITEM_OUTPUT_KIND || kind == ME_FLUID_OUTPUT_KIND) {
            // 原inactive类型标志的规范静态外观；active另图标及AE活动不进入本叶，也不叠普通输出管口。
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {background}, side));
            if (layers.isEmpty()) throw gap("ME输出仓机壳背景不可见");
            if (front) {
                IIconContainer icon = kind == ME_ITEM_OUTPUT_KIND ? Textures.BlockIcons.OVERLAY_ME_HATCH : Textures.BlockIcons.OVERLAY_ME_FLUID_HATCH;
                if (icon == null) throw gap("ME输出仓原静态前口图标未注册");
                layers.addAll(GregTechMachineTextures.iconLayers(icon, side, 0xFFFFFF, false));
            }
            result = Collections.unmodifiableList(layers);
        } else if (kind == VOID_FLUID_KIND || kind == VOID_ITEM_KIND) {
            // 两类原生active/inactive均为背景加同一虚空标记，过滤模板与销毁过程不参与图层。
            IIconContainer icon = kind == VOID_FLUID_KIND ? Textures.BlockIcons.FLUID_VOID_SIGN : Textures.BlockIcons.ITEM_VOID_SIGN;
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {background}, side));
            if (front) layers.addAll(GregTechMachineTextures.iconLayers(icon, side, 0xFFFFFF, false));
            result = Collections.unmodifiableList(layers);
        } else if (kind == DATA_ACCESS_KIND || kind == PATTERN_PROVIDER_KIND) {
            // 原两态仅同一静态图标；APP背景及正式front共用自有Layer，资料内容与运行活动不参与。
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {background}, side));
            if (layers.isEmpty()) throw gap("数据仓机壳背景不可见");
            if (front) layers.addAll(GregTechMachineTextures.iconLayers(module, side, 0xFFFFFF, false));
            result = Collections.unmodifiableList(layers);
        } else if (kind == LENS_INDICATOR_KIND) {
            // 正常物品放置的initDefaultModes将active设为true；运行isOn仅控制红石，不参与构造外观。
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {background}, side));
            if (layers.isEmpty()) throw gap("透镜指示仓机壳背景不可见");
            if (front) {
                layers.addAll(GregTechMachineTextures.iconLayers(module, side, 0xFFFFFF, false));
                layers.addAll(GregTechMachineTextures.iconLayers(Textures.BlockIcons.OVERLAY_HATCH_PH_SENSOR_GLOW, side, 0xFFFFFF, true));
            }
            result = Collections.unmodifiableList(layers);
        } else if (kind == HEAT_SENSOR_KIND || kind == PH_SENSOR_KIND || kind == TOXIC_SENSOR_KIND || kind == NEUTRON_SENSOR_KIND) {
            // 原两态共有的静态前口层；active特有glow属于运行外观，本片段不读取active或传感器读数。
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {background}, side));
            if (layers.isEmpty()) throw gap("传感器机壳背景不可见");
            if (front) layers.addAll(GregTechMachineTextures.iconLayers(module, side, 0xFFFFFF, false));
            result = Collections.unmodifiableList(layers);
        } else if (kind == MULTI_INPUT_KIND) {
            // 原MultiInput两态只有2x2入口及颜色层，四液槽序号不参与空间变换或图层选择。
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {background}, side));
            if (layers.isEmpty()) throw gap("MultiInput机壳背景不可见");
            if (front) {
                IIconContainer[] colors = Textures.BlockIcons.OVERLAY_INPUT_HATCH_2x2_COLORS;
                if (colors == null || colors.length != 17 || colors[color + 1] == null || Textures.BlockIcons.OVERLAY_INPUT_HATCH_2x2 == null)
                    throw gap("原MultiInput 2x2入口或17色图标容器缺失");
                layers.addAll(GregTechMachineTextures.iconLayers(Textures.BlockIcons.OVERLAY_INPUT_HATCH_2x2, side, 0xFFFFFF, false));
                layers.addAll(GregTechMachineTextures.iconLayers(colors[color + 1], side, 0xFFFFFF, false));
            }
            result = Collections.unmodifiableList(layers);
        } else if (kind == DOWNLINK_KIND) {
            // 背景保持世界面原编码；只有moduleActive口层消费正式ExtendedFacing的UV。
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {background}, side));
            if (layers.isEmpty()) throw gap("Downlink机壳背景不可见");
            if (front) layers.addAll(GregTechMachineTextures.extendedIcon(module, side, pose));
            result = Collections.unmodifiableList(layers);
        } else if (kind == LOCKED_FLUID_KIND) {
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {background}, side));
            if (front) {
                layers.addAll(GregTechMachineTextures.iconLayers(Textures.BlockIcons.OVERLAY_PIPE_IN, side, 0xFFFFFF, false));
                if (indicators) layers.addAll(GregTechMachineTextures.iconLayers(Textures.BlockIcons.FLUID_STEAM_IN_SIGN, side, 0xFFFFFF, false));
            }
            result = Collections.unmodifiableList(layers);
        } else if (kind == INPUT_KIND || kind == FLUID_INPUT_KIND || kind == CHISEL_BUS_KIND || kind == SOLIDIFIER_KIND) {
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {background}, side));
            if (front) {
                if (Textures.BlockIcons.OVERLAY_PIPE_COLORS == null || Textures.BlockIcons.OVERLAY_PIPE_COLORS.length != 17)
                    throw gap("原生输入管口颜色表缺失");
                boolean fluid = kind == FLUID_INPUT_KIND || kind == SOLIDIFIER_KIND;
                if (Textures.BlockIcons.OVERLAY_PIPE_IN == null || Textures.BlockIcons.OVERLAY_PIPE_COLORS[color + 1] == null
                    || indicators && (fluid ? Textures.BlockIcons.FLUID_IN_SIGN == null : Textures.BlockIcons.ITEM_IN_SIGN == null))
                    throw gap("原生输入管口或指示图标容器缺失");
                // 直接解释原普通图标资料，等价于原白色/非glow/标准朝向包装，输入族共用且不构造ITexture。
                layers.addAll(GregTechMachineTextures.iconLayers(Textures.BlockIcons.OVERLAY_PIPE_IN, side, 0xFFFFFF, false));
                layers.addAll(GregTechMachineTextures.iconLayers(Textures.BlockIcons.OVERLAY_PIPE_COLORS[color + 1], side, 0xFFFFFF, false));
                if (indicators) layers.addAll(GregTechMachineTextures.iconLayers(fluid ? Textures.BlockIcons.FLUID_IN_SIGN
                    : Textures.BlockIcons.ITEM_IN_SIGN, side, 0xFFFFFF, false));
            }
            result = Collections.unmodifiableList(layers);
        } else {
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {background}, side));
            if (front) {
                // 265两种输出仓active/inactive相同：背景、输出口、可选item/fluid标记；输出口无输入染色层。
                if (Textures.BlockIcons.OVERLAY_PIPE_OUT == null || indicators && (kind == ITEM_OUTPUT_KIND
                    ? Textures.BlockIcons.ITEM_OUT_SIGN == null : Textures.BlockIcons.FLUID_OUT_SIGN == null))
                    throw gap("原生输出管口或指示图标容器缺失");
                // 普通及压缩输出共用同一数据入口；白色、非glow、标准UV与原Factory包装保持一致。
                layers.addAll(GregTechMachineTextures.iconLayers(Textures.BlockIcons.OVERLAY_PIPE_OUT, side, 0xFFFFFF, false));
                if (indicators) layers.addAll(GregTechMachineTextures.iconLayers(kind == ITEM_OUTPUT_KIND ? Textures.BlockIcons.ITEM_OUT_SIGN
                    : Textures.BlockIcons.FLUID_OUT_SIGN, side, 0xFFFFFF, false));
            }
            result = Collections.unmodifiableList(layers);
        }
        if (revision != GregTechMachineResources.revision() || blocks != GregTechBlockResources.revision())
            throw gap("材质准备期间资源代次已变化");
        cache.put(key, result);
        return result;
    }

    private static void lens(ForgeGregTechMachines.Definition definition, SemanticValue state, boolean indicator) {
        String problem = GregTechLensBinding.requiredAppearance(definition);
        if (!problem.isEmpty()) throw gap(problem);
        if (definition.pipe || definition.id != (indicator ? 9411 : 9410) || !definition.profiles.has(GregTechLensProfile.ID))
            throw gap("透镜仓不属已核固定注册型号与profile");
        problem = GregTechLensProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechLensProfile.ID));
        if (!problem.isEmpty()) throw gap(problem);
    }

    /** 已核exact InputBus共用相同口层，不按AE接口或机器名前缀扩大准入。 */
    private static boolean inputBus(String type) { return INPUT.equals(type) || COMPRESSED_INPUT.equals(type) || LENS_HOUSING.equals(type) || club.heiqi.qz_architect.gtnh.forge.content.GregTechExtrusionBinding.TYPE.equals(type); }

    /** 两个exact OutputBus共享原输出口层；AE库存与GUI权限不参与外观选择。 */
    private static boolean outputBus(String type) { return OUTPUT_BUS.equals(type) || COMPRESSED_OUTPUT.equals(type); }

    /** Humongous只复用Input口层；容量与原型/现场槽数分别归非客户端能力。 */
    private static boolean fluidInput(String type) { return FLUID_INPUT.equals(type) || HUMONGOUS.equals(type) || BW_COMPRESSED_INPUT.equals(type); }

    /** 已核本地能源口；缓冲动力仓具有专属口层，TT输入大于64A也使用独立原生图标。 */
    private static int energyKind(String type) {
        return ENERGY.equals(type) ? ENERGY_KIND : DYNAMO.equals(type) ? DYNAMO_KIND
            : club.heiqi.qz_architect.gtnh.forge.content.GregTechHatchBindings.DYNAMO_BUFFER.equals(type) ? DYNAMO_BUFFER_KIND
            : ENERGY_MULTI.equals(type) ? ENERGY_MULTI_KIND : DYNAMO_MULTI.equals(type) ? DYNAMO_MULTI_KIND : -1;
    }
    /** 已核传感器型号共用标准前口资料入口，不读取threshold、active、被测对象或其它运行态。 */
    private static int sensorKind(String type) {
        return HEAT_SENSOR.equals(type) ? HEAT_SENSOR_KIND : PH_SENSOR.equals(type) ? PH_SENSOR_KIND
            : TOXIC_SENSOR.equals(type) ? TOXIC_SENSOR_KIND : NEUTRON_SENSOR.equals(type) ? NEUTRON_SENSOR_KIND : -1;
    }
    /** 注册身份决定固定成品等级；AE网络、自动拉取及库存资料均不作为外观输入。 */
    private static int meInputKind(String type) { return ME_INPUT_BUS.equals(type) ? ME_ITEM_KIND : ME_INPUT.equals(type) ? ME_FLUID_KIND : -1; }
    private static int meInputTier(ForgeGregTechMachines.Definition definition, int kind, String actualCanonical, boolean automaticAvailable) {
        String canonical; int tier;
        if (kind == ME_ITEM_KIND && definition.id == 2711) { canonical = "hatch.input_bus.me"; tier = 6; }
        else if (kind == ME_ITEM_KIND && definition.id == 2718) { canonical = "hatch.input_bus.me.basic"; tier = 4; }
        else if (kind == ME_FLUID_KIND && definition.id == 2712) { canonical = "hatch.input.me"; tier = 9; }
        else if (kind == ME_FLUID_KIND && definition.id == 2717) { canonical = "hatch.input.me.basic"; tier = 8; }
        else throw gap("ME输入仓不是已核四个精确注册型号");
        String profile = kind == ME_ITEM_KIND ? "gregtech:me_item_input" : "gregtech:me_fluid_input";
        if (definition.pipe || !canonical.equals(actualCanonical) || automaticAvailable != (definition.id == 2711 || definition.id == 2712)
            || !definition.profiles.has(profile))
            throw gap("ME输入仓canonical或本次固定配置能力不符");
        return tier;
    }
    /** ME输出只由固定成品身份选静态类型标志，缓存内容与AE活动归原机运行。 */
    private static int meOutputKind(String type) { return ME_OUTPUT_BUS.equals(type) ? ME_ITEM_OUTPUT_KIND : ME_OUTPUT.equals(type) ? ME_FLUID_OUTPUT_KIND : -1; }
    private static int meOutputTier(ForgeGregTechMachines.Definition definition, int kind, String actualCanonical) {
        String canonical, profile;
        if (kind == ME_ITEM_OUTPUT_KIND && definition.id == 2710) { canonical = "hatch.output_bus.me"; profile = "gregtech:me_item_output"; }
        else if (kind == ME_FLUID_OUTPUT_KIND && definition.id == 2713) { canonical = "hatch.output.me"; profile = "gregtech:me_fluid_output"; }
        else throw gap("ME输出仓不是已核两个精确注册型号");
        if (definition.pipe || !canonical.equals(actualCanonical) || !definition.profiles.has(profile))
            throw gap("ME输出仓canonical或本次固定配置能力不符");
        return 4;
    }
    /** 数据仓按exact class、原注册id/canonical与final等级准入，玩家配置和实物仍归所属模块。 */
    private static int dataPortKind(String type) { return DATA_ACCESS.equals(type) ? DATA_ACCESS_KIND : PATTERN_PROVIDER.equals(type) ? PATTERN_PROVIDER_KIND : -1; }
    private static int dataPortTier(ForgeGregTechMachines.Definition definition, int kind, String actualCanonical) {
        String canonical; int tier;
        if (kind == DATA_ACCESS_KIND && definition.id == 145) { canonical = "hatch.dataaccess"; tier = 4; }
        else if (kind == DATA_ACCESS_KIND && definition.id == 146) { canonical = "hatch.dataaccess.adv"; tier = 6; }
        else if (kind == DATA_ACCESS_KIND && definition.id == 147) { canonical = "hatch.dataaccess.auto"; tier = 8; }
        else if (kind == PATTERN_PROVIDER_KIND && definition.id >= 2719 && definition.id <= 2723) {
            tier = definition.id - 2714; canonical = "hatch.pattern_provider.crafting.tier.0" + tier;
        } else throw gap("数据仓不是已核八个精确注册型号");
        if (definition.pipe || !canonical.equals(actualCanonical)) throw gap("数据仓canonical与原注册身份不符");
        return tier;
    }

    /** 三个GT++ exact只按固定成品身份选静态层；phantom、模具和过滤器由所属非客户端能力解释。 */
    private static int gtppKind(String type) {
        return CHISEL_BUS.equals(type) ? CHISEL_BUS_KIND : SOLIDIFIER.equals(type) ? SOLIDIFIER_KIND
            : ADVANCED_MUFFLER.equals(type) ? ADVANCED_MUFFLER_KIND : -1;
    }
    private static int gtppTier(ForgeGregTechMachines.Definition definition, int kind, String actualCanonical) {
        String canonical; int tier;
        if (kind == CHISEL_BUS_KIND && definition.id >= 31778 && definition.id <= 31780) {
            tier = definition.id - 31777; canonical = "hatch.chisel.tier.0" + tier;
        } else if (kind == SOLIDIFIER_KIND && definition.id >= 31781 && definition.id <= 31784) {
            tier = definition.id - 31776; canonical = "hatch.solidifier.tier.0" + tier;
        } else if (kind == ADVANCED_MUFFLER_KIND && definition.id >= 30001 && definition.id <= 30009) {
            tier = definition.id - 30000; canonical = "hatch.muffler.adv.tier.0" + tier;
        } else throw gap("GT++仓不是已核三个exact的精确注册型号");
        if (definition.pipe || !canonical.equals(actualCanonical)) throw gap("GT++仓canonical与原注册身份不符");
        return tier;
    }

    private static int energyBand(int amperes) { return amperes > 64 ? 4 : amperes > 16 ? 3 : amperes > 4 ? 2 : amperes > 2 ? 1 : 0; }
    private static Object energyOverlay(int kind, int tier, int amperes) {
        if (kind == DYNAMO_BUFFER_KIND) {
            Object[] table = Textures.BlockIcons.OVERLAYS_ENERGY_OUT_MULTI_BUFFER;
            int index = tier + 1;
            if (table == null || index < 0 || index >= table.length || table[index] == null) throw gap("缓冲动力仓原生口层资料缺失");
            return table[index];
        }
        boolean input = kind == ENERGY_KIND || kind == ENERGY_MULTI_KIND;
        Object[][] tables = input ? new Object[][] { Textures.BlockIcons.OVERLAYS_ENERGY_IN_MULTI_2A,
            Textures.BlockIcons.OVERLAYS_ENERGY_IN_MULTI_4A, Textures.BlockIcons.OVERLAYS_ENERGY_IN_MULTI_16A,
            Textures.BlockIcons.OVERLAYS_ENERGY_IN_MULTI_64A, Textures.BlockIcons.OVERLAYS_ENERGY_IN_MULTI_LASER }
            : new Object[][] { Textures.BlockIcons.OVERLAYS_ENERGY_OUT_MULTI_2A, Textures.BlockIcons.OVERLAYS_ENERGY_OUT_MULTI_4A,
                Textures.BlockIcons.OVERLAYS_ENERGY_OUT_MULTI_16A, Textures.BlockIcons.OVERLAYS_ENERGY_OUT_MULTI_64A,
                Textures.BlockIcons.OVERLAYS_ENERGY_OUT_MULTI_256A };
        Object[] table = tables[energyBand(amperes)];
        int index = tier + 1;
        if (table == null || index < 0 || index >= table.length || table[index] == null) throw gap("能源仓等级/安培口层原资料缺失");
        return table[index];
    }

    /** 已通过所属profile、Binding与图标资格的普通前口；固定背景源与普通图标UV保持各自语义。 */
    static IntFunction<List<GregTechMachineTextures.Layer>> preparePort(GregTechHatchContext contexts, SemanticValue appearance,
        int tier, int color, int facing, IIconContainer front, ForgeBlockContent source, long revision, String family) {
        final int texture;
        try { texture = contexts.textureId(appearance); }
        catch (IOException unavailable) { throw new VanillaBlockAppearance.Unavailable(unavailable.getMessage()); }
        if (revision != GregTechMachineResources.revision()) throw new VanillaBlockAppearance.Unavailable(family + "材质准备期间资源代次变化");
        return side -> {
            if (side < 0 || side > 5 || revision != GregTechMachineResources.revision())
                throw new VanillaBlockAppearance.Unavailable(family + "资源代次或面已变化，等待重编译");
            Object background = background(contexts, appearance, texture, tier, color, source);
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {background}, side));
            if (layers.isEmpty()) throw new VanillaBlockAppearance.Unavailable(family + "背景不可见");
            if (side == facing) layers.addAll(GregTechMachineTextures.iconLayers(front, side, 0xFFFFFF, false));
            if (revision != GregTechMachineResources.revision()) throw new VanillaBlockAppearance.Unavailable(family + "材质准备期间资源代次变化");
            return Collections.unmodifiableList(layers);
        };
    }

    /** 同包所属仓口复用固定背景解析，资源代次与Active owner校验由此入口统一维护。 */
    static Object background(GregTechHatchContext contexts, SemanticValue appearance, int textureId, int tier, int color, ForgeBlockContent source) {
        if (textureId != 0) {
            Object texture = Textures.BlockIcons.getCasingTextureForId(textureId);
            try {
                GregTechBlockContent.NamedBlock named = contexts.sourceBlock(appearance);
                if (named == null) throw gap("命名背景缺少所属固定块投影");
                String problem = named.problem();
                if (!problem.isEmpty()) throw gap(problem);
                if (GregTechActiveCasingSemantics.CASING.equals(named.identity)) {
                    // 固定part源与本Catalog必须持同一Active owner；不读取LIVE表或把观察态叠入基础背景。
                    ForgeBlockContent.Adapter adapter = source.adapter(named.identity);
                    if (!(adapter instanceof GregTechActiveCasingContent) || named.activeSource != adapter) throw gap("Casings1背景与固定源ActiveAdapter不一致");
                    GregTechActiveCasingContent active = (GregTechActiveCasingContent) adapter;
                    SemanticValue data = GregTechActiveCasingSemantics.defaults(named.identity,
                        SemanticValue.properties(SemanticValue.property("variant", SemanticValue.text(named.variant))));
                    problem = active.appearanceProblem(data);
                    if (!problem.isEmpty()) throw gap(problem);
                    int metadata = active.appearanceMetadata(data);
                    Block block = active.block();
                    if (!named.identity.equals(active.identity()) || block != named.block || metadata != named.metadata || metadata < 1 || metadata > 15)
                        throw gap("Casings1背景variant与原生块/metadata不符或占用tier_default哨兵");
                    if (!(texture instanceof IBlockContainer) || ((IBlockContainer) texture).getBlock() != block || ((IBlockContainer) texture).getMeta() != metadata)
                        throw gap("Casings1背景纹理未指回固定源块");
                } else if (named.activeSource != null) throw gap("命名背景尚未声明该Active机壳族");
                contexts.verifyTexture(appearance, texture);
            } catch (IOException unavailable) { throw gap(unavailable.getMessage()); }
            return texture;
        }
        Object[][] casings = Textures.BlockIcons.MACHINE_CASINGS;
        if (casings == null || tier >= casings.length || casings[tier] == null || casings[tier].length != 17
            || casings[tier][color + 1] == null) throw gap("原生等级/染色机壳底纹缺失");
        return casings[tier][color + 1];
    }
    /** 命名背景、完整pose和所属块表版本参与缓存；Active背景另含固定part源代次，普通背景仍0。 */
    private static final class LayerKey {
        final SemanticValue appearance, pose;
        final long blockRevision, sourceRevision;
        final int style;
        LayerKey(SemanticValue appearance, long blockRevision, int style, SemanticValue pose, long sourceRevision) {
            this.appearance = appearance; this.blockRevision = blockRevision; this.style = style; this.pose = pose; this.sourceRevision = sourceRevision;
        }
        @Override public int hashCode() { return 31 * (31 * (31 * appearance.hashCode() + Long.hashCode(blockRevision)) + style) + Objects.hashCode(pose) + Long.hashCode(sourceRevision); }
        @Override public boolean equals(Object other) {
            if (!(other instanceof LayerKey)) return false;
            LayerKey key = (LayerKey) other;
            return style == key.style && blockRevision == key.blockRevision && sourceRevision == key.sourceRevision
                && appearance.equals(key.appearance) && Objects.equals(pose, key.pose);
        }
    }

    /** 只缓存方法声明、final等级与原静态图标；不调用材质/绘制回调或创建TE。 */
    private static final class Abi {
        final Field tier, module, lensGlow, maxAmperes, textures, autoPullAvailable;
        final Method metaName;
        Abi(Class<?> type) throws ReflectiveOperationException {
            boolean downlink = DOWNLINK.equals(type.getName()), humongous = HUMONGOUS.equals(type.getName()), multiInput = club.heiqi.qz_architect.gtnh.forge.content.GregTechMultiInputBinding.supportedType(type.getName()),
                compressedInput = COMPRESSED_INPUT.equals(type.getName()), compressedOutput = COMPRESSED_OUTPUT.equals(type.getName()),
                muffler = MUFFLER.equals(type.getName()), sensor = sensorKind(type.getName()) >= 0, meInput = meInputKind(type.getName()) >= 0,
                meOutput = meOutputKind(type.getName()) >= 0, dataPort = dataPortKind(type.getName()) >= 0,
                patternProvider = PATTERN_PROVIDER.equals(type.getName()), chisel = CHISEL_BUS.equals(type.getName()),
                solidifier = SOLIDIFIER.equals(type.getName()), advancedMuffler = ADVANCED_MUFFLER.equals(type.getName()),
                gtpp = chisel || solidifier || advancedMuffler,
                lensHousing = LENS_HOUSING.equals(type.getName()), lensIndicator = LENS_INDICATOR.equals(type.getName()),
                lens = lensHousing || lensIndicator;
            int energyKind = energyKind(type.getName());
            metaName = meInput || meOutput || dataPort || gtpp || lens ? type.getMethod("getMetaName") : null;
            autoPullAvailable = meInput ? type.getField("autoPullAvailable") : null;
            if (autoPullAvailable != null && (autoPullAvailable.getDeclaringClass() != type || autoPullAvailable.getType() != boolean.class
                || !Modifier.isFinal(autoPullAvailable.getModifiers()) || Modifier.isStatic(autoPullAvailable.getModifiers())))
                throw gap("ME输入仓自动拉取可用性不是本类final成品规格");
            if (metaName != null && (!COMMON.equals(metaName.getDeclaringClass().getName()) || metaName.getReturnType() != String.class
                || Modifier.isStatic(metaName.getModifiers()))) throw gap("仓室原canonical公开ABI不符");
            if (hasType(type, "gregtech.common.render.IMTERenderer")
                || !downlink && hasType(type, "com.gtnewhorizon.structurelib.alignment.IAlignmentProvider"))
                throw gap("原型声明额外几何或对齐能力");
            if (muffler || sensor) {
                Class<?> ancestor = type.getSuperclass();
                for (String expected : new String[] {HATCH, BASIC_TANK, TIERED, ROOT + "MetaTileEntity", COMMON}) {
                    if (ancestor == null || !expected.equals(ancestor.getName())) throw gap("Muffler或传感器精确继承闭包已变化");
                    ancestor = ancestor.getSuperclass();
                }
            }
            if (lens && type.getSuperclass() != Class.forName(lensHousing ? INPUT : HATCH, false, type.getClassLoader()))
                throw gap("透镜仓精确原父类已变化");
            if (humongous || multiInput || compressedInput || compressedOutput) {
                Class<?> ancestor = type.getSuperclass();
                if (club.heiqi.qz_architect.gtnh.forge.content.GregTechMultiInputBinding.HUMONGOUS.equals(type.getName())) {
                    if (ancestor != Class.forName(MULTI_INPUT, false, type.getClassLoader())) throw gap("巨量四仓精确原父类已变化");
                    ancestor = ancestor.getSuperclass();
                }
                for (String expected : new String[] {compressedOutput ? OUTPUT_BUS : compressedInput ? INPUT : FLUID_INPUT, HATCH, BASIC_TANK, TIERED}) {
                    if (ancestor == null || !expected.equals(ancestor.getName())) throw gap("派生仓精确继承闭包已变化");
                    ancestor = ancestor.getSuperclass();
                }
            }
            if (meInput || meOutput) {
                Class<?> ancestor = type.getSuperclass();
                String portBase = meOutput ? (ME_OUTPUT_BUS.equals(type.getName()) ? OUTPUT_BUS : OUTPUT) : (ME_INPUT_BUS.equals(type.getName()) ? INPUT : FLUID_INPUT);
                for (String expected : new String[] {portBase, HATCH, BASIC_TANK, TIERED, ROOT + "MetaTileEntity", COMMON}) {
                    if (ancestor != Class.forName(expected, false, type.getClassLoader())) throw gap("ME仓精确继承/classSpace闭包已变化");
                    ancestor = ancestor.getSuperclass();
                }
            }
            if (dataPort) {
                if (type != Class.forName(type.getName(), false, Textures.BlockIcons.class.getClassLoader()))
                    throw gap("数据仓精确classSpace不符");
                Class<?> ancestor = type.getSuperclass();
                String[] ancestors = patternProvider ? new String[] {INPUT, HATCH, BASIC_TANK, TIERED, ROOT + "MetaTileEntity", COMMON}
                    : new String[] {HATCH, BASIC_TANK, TIERED, ROOT + "MetaTileEntity", COMMON};
                for (String expected : ancestors) {
                    if (ancestor != Class.forName(expected, false, type.getClassLoader())) throw gap("数据仓精确继承/classSpace闭包已变化");
                    ancestor = ancestor.getSuperclass();
                }
            }
            if (gtpp) {
                if (type != Class.forName(type.getName(), false, Textures.BlockIcons.class.getClassLoader()))
                    throw gap("GT++仓精确classSpace不符");
                Class<?> ancestor = type.getSuperclass();
                for (String expected : new String[] {chisel ? INPUT : solidifier ? FLUID_INPUT : MUFFLER, HATCH, BASIC_TANK, TIERED, ROOT + "MetaTileEntity", COMMON}) {
                    if (ancestor != Class.forName(expected, false, type.getClassLoader())) throw gap("GT++仓精确继承/classSpace闭包已变化");
                    ancestor = ancestor.getSuperclass();
                }
                if (chisel || solidifier) {
                    icon(Textures.BlockIcons.class, "OVERLAY_PIPE_IN", IIconContainer.class);
                    icon(Textures.BlockIcons.class, "OVERLAY_PIPE_COLORS", IIconContainer[].class);
                    icon(Textures.BlockIcons.class, chisel ? "ITEM_IN_SIGN" : "FLUID_IN_SIGN", IIconContainer.class);
                }
            }
            if (downlink) {
                if (type.getSuperclass() == null || !MAINTENANCE.equals(type.getSuperclass().getName())
                    || type.getSuperclass().getSuperclass() == null || !HATCH.equals(type.getSuperclass().getSuperclass().getName())
                    || !hasType(type, "com.gtnewhorizon.structurelib.alignment.IAlignment")) throw gap("Downlink精确Maintenance对齐继承闭包已变化");
                // 外观姿态消费正式rotation与facing；原生对齐读写接口归配置绑定。
                module = type.getDeclaredField("moduleActive");
                if (module.getType() != IIconContainer.class || !Modifier.isStatic(module.getModifiers()) || !Modifier.isFinal(module.getModifiers()))
                    throw gap("Downlink原静态moduleActive图标声明已变化");
                module.setAccessible(true);
            } else if (sensor || lensIndicator) {
                module = type.getDeclaredField(HEAT_SENSOR.equals(type.getName()) ? "TEXTURE_FRONT" : "textureFont");
                if (module.getType() != IIconContainer.class || !Modifier.isStatic(module.getModifiers()) || !Modifier.isFinal(module.getModifiers()))
                    throw gap("传感器原前口图标不属自身static final资料");
                module.setAccessible(true);
            } else if (dataPort) {
                module = Textures.BlockIcons.class.getDeclaredField(patternProvider ? "OVERLAY_HATCH_PATTERN_PROVIDER" : "OVERLAY_DATA_ACCESS");
                if (module.getType() != IIconContainer.class
                    || !Modifier.isPublic(module.getModifiers()) || !Modifier.isStatic(module.getModifiers()) || !Modifier.isFinal(module.getModifiers()))
                    throw gap("数据仓原图标不属BlockIcons公开static final资料");
            } else if (advancedMuffler) {
                // 265部署ABI的高级排气图标资源名为OVERLAY_MUFFLER_ADV，字段实际声明在TexturesGtBlock。
                Class<?> owner = Class.forName(GTPP_TEXTURES, false, type.getClassLoader()),
                    iconType = Class.forName(GTPP_TEXTURES + "$CustomIcon", false, type.getClassLoader());
                if (!IIconContainer.class.isAssignableFrom(iconType)) throw gap("高级Muffler原CustomIcon接口不符");
                module = icon(owner, "Overlay_Hatch_Muffler_Adv", iconType);
            } else module = null;
            if (lensIndicator) {
                lensGlow = type.getDeclaredField("textureFont_Glow");
                if (lensGlow.getType() != IIconContainer.class
                    || !Modifier.isStatic(lensGlow.getModifiers()) || !Modifier.isFinal(lensGlow.getModifiers()))
                    throw gap("透镜指示仓原发光图标不属自身static final资料");
                lensGlow.setAccessible(true);
            } else lensGlow = null;
            tier = type.getField("mTier");
            if (!tier.getDeclaringClass().getName().equals(TIERED) || tier.getType() != byte.class
                || !Modifier.isFinal(tier.getModifiers()) || Modifier.isStatic(tier.getModifiers())) throw gap("等级字段不属于固定MTETieredMachineBlock");
            Class<?> texture = Class.forName("gregtech.api.interfaces.ITexture", false, type.getClassLoader());
            Class<?> textureArray = Array.newInstance(texture, 0).getClass();
            if (energyKind >= 0) {
                String[] ancestors = energyKind == DYNAMO_MULTI_KIND || energyKind == DYNAMO_BUFFER_KIND ? new String[] {DYNAMO, HATCH, BASIC_TANK, TIERED}
                    : new String[] {HATCH, BASIC_TANK, TIERED};
                Class<?> ancestor = type.getSuperclass();
                for (String expected : ancestors) {
                    if (ancestor == null || !expected.equals(ancestor.getName())) throw gap("能源仓精确继承闭包已变化");
                    ancestor = ancestor.getSuperclass();
                }
                textures = type.getField("mTextures");
                if (!TIERED.equals(textures.getDeclaringClass().getName()) || textures.getType() != Array.newInstance(texture, 0, 0, 0).getClass()
                    || !Modifier.isFinal(textures.getModifiers()) || Modifier.isStatic(textures.getModifiers())) throw gap("能源仓原final材质集ABI不符");
                if (energyKind == ENERGY_MULTI_KIND || energyKind == DYNAMO_MULTI_KIND) {
                    maxAmperes = type.getField("maxAmperes");
                    if (!type.equals(maxAmperes.getDeclaringClass()) || maxAmperes.getType() != int.class
                        || !Modifier.isFinal(maxAmperes.getModifiers()) || Modifier.isStatic(maxAmperes.getModifiers())) throw gap("TT能源仓maxAmperes不是自身final规格");
                } else maxAmperes = null;
            } else if (meInput || meOutput || dataPort || gtpp || lens) {
                textures = type.getField("mTextures");
                if (!TIERED.equals(textures.getDeclaringClass().getName()) || textures.getType() != Array.newInstance(texture, 0, 0, 0).getClass()
                    || !Modifier.isFinal(textures.getModifiers()) || Modifier.isStatic(textures.getModifiers()))
                    throw gap("ME仓、数据仓或GT++仓原final材质集ABI不符");
                maxAmperes = null;
            } else { textures = null; maxAmperes = null; }
            require(type, "getTexture", HATCH, textureArray, IGregTechTileEntity.class, ForgeDirection.class,
                ForgeDirection.class, int.class, boolean.class, boolean.class);
            require(type, "getTextureSet", HATCH, Array.newInstance(texture, 0, 0, 0).getClass(), textureArray);
            require(type, "getCasingTexture", HATCH, texture);
            String portOwner = multiInput ? MULTI_INPUT : compressedOutput ? OUTPUT_BUS : compressedInput || chisel || lensHousing || club.heiqi.qz_architect.gtnh.forge.content.GregTechExtrusionBinding.TYPE.equals(type.getName()) ? INPUT : humongous || solidifier || BW_COMPRESSED_INPUT.equals(type.getName()) ? FLUID_INPUT : GIANT_OUTPUT.equals(type.getName()) ? OUTPUT : type.getName();
            require(type, "getTexturesActive", portOwner, textureArray, texture);
            require(type, "getTexturesInactive", portOwner, textureArray, texture);
            // 外观消费正式facing绘制六面，不调用原生放置朝向判定；其继承声明不构成材质门槛。
            require(type, "renderInWorld", COMMON, boolean.class, ISBRWorldContext.class);
            require(type, "getCollisionBoundingBoxFromPool", COMMON, AxisAlignedBB.class, World.class, int.class, int.class, int.class);
        }
        private static Field icon(Class<?> owner, String name, Class<?> type) throws ReflectiveOperationException {
            Field field = owner.getDeclaredField(name);
            if (field.getType() != type || !Modifier.isPublic(field.getModifiers())
                || !Modifier.isStatic(field.getModifiers()) || !Modifier.isFinal(field.getModifiers()))
                throw gap("仓室原图标不属已核owner的public static final资料：" + name);
            return field;
        }
        private static void require(Class<?> type, String name, String owner, Class<?> result, Class<?>... parameters)
            throws ReflectiveOperationException {
            Method method = type.getMethod(name, parameters);
            if (!method.getDeclaringClass().getName().equals(owner) || method.getReturnType() != result)
                throw gap("材质方法声明或返回型不符：" + name);
        }
        private static boolean hasType(Class<?> type, String name) {
            if (type == null) return false;
            if (type.getName().equals(name) || hasType(type.getSuperclass(), name)) return true;
            for (Class<?> contract : type.getInterfaces()) if (hasType(contract, name)) return true;
            return false;
        }
    }

    private static VanillaBlockAppearance.Unavailable gap(String reason) {
        return new VanillaBlockAppearance.Unavailable("GT标准仓外观：" + reason);
    }
}
