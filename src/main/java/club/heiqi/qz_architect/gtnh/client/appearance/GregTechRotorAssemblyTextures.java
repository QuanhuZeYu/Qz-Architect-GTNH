package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.util.List;
import java.util.function.IntFunction;
import gregtech.api.enums.Textures;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechRotorAssemblyProfile;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechRotorAssemblyBinding;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 空载单格中心；原生 RenderOverlay 的外围八格和动画不由同格 Cube 承担。 */
public final class GregTechRotorAssemblyTextures {
    private static final String LABEL = "转子组件空载中心";
    private GregTechRotorAssemblyTextures() {}

    public static boolean matches(ForgeGregTechMachines.Definition definition) {
        return definition != null && !definition.pipe && definition.id == GregTechRotorAssemblyProfile.NATIVE_ID
            && GregTechRotorAssemblyBinding.supported(definition.prototype());
    }
    public static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
        SemanticValue state, int color, int facing, ForgeBlockContent source) {
        long revision = GregTechMachineResources.revision();
        if (!matches(definition) || !definition.profiles.has(GregTechRotorAssemblyProfile.ID) || facing < 2 || facing > 5)
            throw new VanillaBlockAppearance.Unavailable(LABEL + "需要固定的水平转子组件");
        String invalid = GregTechRotorAssemblyProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechRotorAssemblyProfile.ID), state);
        if (!invalid.isEmpty()) throw new VanillaBlockAppearance.Unavailable(invalid);
        try {
            int tier = GregTechRotorAssemblyBinding.requireAppearance(definition);
            Class<?> type = definition.prototype().getClass();
            GregTechHatchTextures.requirePortAbi(type, type.getName(), false);
            return GregTechHatchTextures.preparePort(definition, state, tier, color, facing,
                Textures.BlockIcons.LARGETURBINE_NEW_EMPTY5, source, revision, LABEL);
        } catch (ReflectiveOperationException | IOException unavailable) {
            throw new VanillaBlockAppearance.Unavailable(LABEL + "原生材质不可用", GregTechAbi.expectedFailure(unavailable));
        }
    }
}
