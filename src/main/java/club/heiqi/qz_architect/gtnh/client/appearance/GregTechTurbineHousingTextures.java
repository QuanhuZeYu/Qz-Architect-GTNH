package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.util.List;
import java.util.function.IntFunction;
import gregtech.api.enums.Textures;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechTurbineHousingProfile;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechTurbineHousingBinding;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 补给仓继承普通输入口的原生图层，投影由自有六面网格生成。 */
public final class GregTechTurbineHousingTextures {
    private static final String INPUT_BUS = "gregtech.api.metatileentity.implementations.MTEHatchInputBus";
    private static final String LABEL = "涡轮补给仓";
    private GregTechTurbineHousingTextures() {}

    public static boolean matches(ForgeGregTechMachines.Definition definition) {
        return definition != null && !definition.pipe && definition.id == GregTechTurbineHousingProfile.NATIVE_ID
            && GregTechTurbineHousingBinding.supported(definition.prototype());
    }
    public static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
        SemanticValue state, int color, int facing, ForgeBlockContent source) {
        long revision = GregTechMachineResources.revision();
        if (!matches(definition) || !definition.profiles.has(GregTechTurbineHousingProfile.ID))
            throw new VanillaBlockAppearance.Unavailable(LABEL + "缺少固定精确成品");
        String invalid = GregTechTurbineHousingProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechTurbineHousingProfile.ID));
        if (!invalid.isEmpty()) throw new VanillaBlockAppearance.Unavailable(invalid);
        try {
            int tier = GregTechTurbineHousingBinding.requireAppearance(definition);
            GregTechHatchTextures.requirePortAbi(definition.prototype().getClass(), INPUT_BUS, false);
            return GregTechHatchTextures.preparePort(definition, state, tier, color, facing,
                GregTechStandardHatchTextures.inputIcons(color, GregTechStandardHatchTextures.indicators(), Textures.BlockIcons.ITEM_IN_SIGN),
                source, revision, LABEL);
        } catch (ReflectiveOperationException | IOException unavailable) {
            throw new VanillaBlockAppearance.Unavailable(LABEL + "原生静止材质不可用", GregTechAbi.expectedFailure(unavailable));
        }
    }
}
