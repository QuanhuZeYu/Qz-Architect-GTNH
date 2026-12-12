package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntFunction;
import net.minecraft.block.Block;
import net.minecraftforge.common.util.ForgeDirection;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.IBlockContainer;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchAppearance;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechActiveCasingSemantics;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechHatchContext;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechActiveCasingContent;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechBlockContent;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 标准仓共同cube声明、背景与普通前口组装；具体族的认领与固定事实归各自策略。 */
@SideOnly(Side.CLIENT)
final class GregTechHatchTextures {
    private static final GregTechCubeAbi CUBE_ABI = new GregTechCubeAbi(GregTechHatchTextures::gap);
    private static final String HATCH = "gregtech.api.metatileentity.implementations.MTEHatch";
    private static final String TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock";
    private GregTechHatchTextures() {}

    /** 标准仓共同 cube 声明；各族明确提供口层 owner，族资格与型号由所属策略负责。 */
    static void requirePortAbi(Class<?> type, String portOwner, boolean aligned) throws ReflectiveOperationException {
        Class<?> texture = Class.forName("gregtech.api.interfaces.ITexture", false, type.getClassLoader());
        Class<?> array = Array.newInstance(texture, 0).getClass();
        CUBE_ABI.method(type, "getTexture", HATCH, array, IGregTechTileEntity.class, ForgeDirection.class,
            ForgeDirection.class, int.class, boolean.class, boolean.class);
        CUBE_ABI.method(type, "getTextureSet", HATCH, Array.newInstance(texture, 0, 0, 0).getClass(), array);
        CUBE_ABI.method(type, "getCasingTexture", HATCH, texture);
        CUBE_ABI.method(type, "getTexturesActive", portOwner, array, texture);
        CUBE_ABI.method(type, "getTexturesInactive", portOwner, array, texture);
        CUBE_ABI.geometry(type, aligned);
    }

    /** 原型空材质集是只解释背景与所属口层的前提，不调用原生纹理回调。 */
    static void requireEmptyTextures(Object prototype) throws ReflectiveOperationException {
        Class<?> texture = Class.forName("gregtech.api.interfaces.ITexture", false, prototype.getClass().getClassLoader());
        Field field = CUBE_ABI.immutableField(prototype.getClass(), "mTextures", TIERED, Array.newInstance(texture, 0, 0, 0).getClass());
        Object value = field.get(prototype);
        if (!(value instanceof Object[][][]) || ((Object[][][]) value).length != 0) throw gap("原Hatch材质集含尚未解释的附加层");
    }

    /** 族已完成事实与图标准入后，统一冻结背景观察和资源代次。 */
    static IntFunction<List<GregTechMachineTextures.Layer>> preparePort(ForgeGregTechMachines.Definition definition,
        SemanticValue state, int tier, int color, int facing, IIconContainer front, ForgeBlockContent source, long revision, String family) {
        return preparePort(definition, state, tier, color, facing, new IIconContainer[] {front}, source, revision, family);
    }
    /** 同一前口的普通静态层由所属族声明顺序，共同冻结后仅在正式front叠加。 */
    static IntFunction<List<GregTechMachineTextures.Layer>> preparePort(ForgeGregTechMachines.Definition definition,
        SemanticValue state, int tier, int color, int facing, IIconContainer[] fronts, ForgeBlockContent source, long revision, String family) {
        SemanticValue appearance = appearance(definition, state, tier, color, facing, family);
        return preparePort(definition.profiles.hatchContext(), appearance, tier, color, facing, fronts.clone(), source,
            revision, family);
    }

    /** 来源激活观察只决定前口发光；配置、正常初始化与所属图标 ABI 仍由各叶负责。 */
    static IntFunction<List<GregTechMachineTextures.Layer>> withActiveFront(
        IntFunction<List<GregTechMachineTextures.Layer>> normal, SemanticValue state, int facing,
        IIconContainer glow, long revision, String family) {
        SemanticValue observed = SemanticFields.get(SemanticFields.get(state, "properties"), "mActive");
        if (observed != null && observed.type != SemanticValue.Type.BYTE)
            throw new VanillaBlockAppearance.Unavailable(family + "来源激活观察须为BYTE");
        boolean active = observed != null && observed.bits() != 0;
        return GregTechResourceModels.faces(revision, reason -> new VanillaBlockAppearance.Unavailable(family + reason), side -> {
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(normal.apply(side));
            if (active && side == facing) layers.addAll(GregTechMachineTextures.iconLayers(glow, side, 0xFFFFFF, true));
            return Collections.unmodifiableList(layers);
        });
    }

    /** 各族共用正式六侧、染色和已冻结背景观察的资格。 */
    static SemanticValue appearance(ForgeGregTechMachines.Definition definition, SemanticValue state,
        int tier, int color, int facing, String family) {
        if (color < -1 || color > 15 || facing < 0 || facing > 5 || tier < 0 || tier >= 15) throw gap(family + "等级、染色或六侧朝向无效");
        if (!definition.profiles.has(GregTechHatchProfiles.APPEARANCE_ID)) throw gap(family + "缺少固定背景观察能力");
        SemanticValue appearance = GregTechHatchAppearance.observed(state);
        String problem = GregTechHatchAppearance.validate(appearance);
        if (!problem.isEmpty()) throw gap(family + "背景观察不可用：" + problem);
        return appearance;
    }

    /** 已通过所属profile、Binding与图标资格的普通前口；固定背景源与普通图标UV保持各自语义。 */
    static IntFunction<List<GregTechMachineTextures.Layer>> preparePort(GregTechHatchContext contexts, SemanticValue appearance,
        int tier, int color, int facing, IIconContainer front, ForgeBlockContent source, long revision, String family) {
        return preparePort(contexts, appearance, tier, color, facing, new IIconContainer[] {front}, source, revision, family);
    }
    private static IntFunction<List<GregTechMachineTextures.Layer>> preparePort(GregTechHatchContext contexts, SemanticValue appearance,
        int tier, int color, int facing, IIconContainer[] fronts, ForgeBlockContent source, long revision, String family) {
        final int texture;
        try { texture = contexts.textureId(appearance); }
        catch (IOException unavailable) { throw new VanillaBlockAppearance.Unavailable(unavailable.getMessage()); }
        Object background = background(contexts, appearance, texture, tier, color, source);
        return GregTechResourceModels.faces(revision, reason -> new VanillaBlockAppearance.Unavailable(family + reason), side -> {
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {background}, side));
            if (layers.isEmpty()) throw new VanillaBlockAppearance.Unavailable(family + "背景不可见");
            if (side == facing) for (IIconContainer front : fronts)
                layers.addAll(GregTechMachineTextures.iconLayers(front, side, 0xFFFFFF, false));
            return Collections.unmodifiableList(layers);
        });
    }

    /** 每次准备只核一次命名来源与 Active owner；六侧在同一资源代次内分别解释该背景的面层。 */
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
    private static VanillaBlockAppearance.Unavailable gap(String reason) {
        return new VanillaBlockAppearance.Unavailable("GT标准仓外观：" + reason);
    }
}
