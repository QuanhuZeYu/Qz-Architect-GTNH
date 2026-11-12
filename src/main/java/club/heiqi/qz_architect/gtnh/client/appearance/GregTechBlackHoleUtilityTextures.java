package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntFunction;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechBlackHoleUtilityBinding;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechSensorBindingBase.Source;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 黑洞工具舱沿共同Hatch背景；active观察在前口追加发光层，mode与isOn均不决定外观。 */
@SideOnly(Side.CLIENT)
public final class GregTechBlackHoleUtilityTextures {
    private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechBlackHoleUtilityTextures::gap);
    private GregTechBlackHoleUtilityTextures() {}

    public static boolean matches(ForgeGregTechMachines.Definition definition) {
        return GregTechBlackHoleUtilityBinding.appearanceMatches(definition);
    }
    public static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
        SemanticValue state, int color, int facing, ForgeBlockContent source) {
        final Source fixed;
        try {
            fixed = GregTechBlackHoleUtilityBinding.requireAppearance(definition);
            GregTechHatchTextures.requireEmptyTextures(definition.prototype());
        } catch (ReflectiveOperationException | IOException | LinkageError failure) {
            throw unavailable("固定来源或空材质集不可用", failure);
        }
        Model model = MODELS.get(definition, revision -> new Model(fixed, revision));
        IntFunction<List<GregTechMachineTextures.Layer>> normal = GregTechHatchTextures.preparePort(definition, state,
            fixed.tierValue, color, facing, model.front, source, model.revision, "黑洞工具舱");
        SemanticValue observed = SemanticFields.get(SemanticFields.get(state, "properties"), "mActive");
        if (observed != null && observed.type != SemanticValue.Type.BYTE) throw gap("来源激活观察须为BYTE");
        boolean active = observed != null && observed.bits() != 0;
        return GregTechResourceModels.faces(model.revision, GregTechBlackHoleUtilityTextures::gap, side -> {
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(normal.apply(side));
            if (active && side == facing) layers.addAll(GregTechMachineTextures.iconLayers(model.glow, side, 0xFFFFFF, true));
            return Collections.unmodifiableList(layers);
        });
    }
    /** 缓存只持有公开图标和资源代次；不持有Definition或原生renderer。 */
    private static final class Model {
        final IIconContainer front, glow;
        final long revision;
        Model(Source source, long revision) {
            this.revision = revision;
            try {
                if (source.type != Class.forName(GregTechBlackHoleUtilityBinding.TYPE, false, Textures.BlockIcons.class.getClassLoader()))
                    throw gap("原型classSpace不符");
                GregTechHatchTextures.requirePortAbi(source.type, GregTechBlackHoleUtilityBinding.TYPE, false);
                // 265静态初始化直接引用这两个公开资源；只核实际消费合同，不反射私有别名。
                front = Textures.BlockIcons.OVERLAY_HATCH_HEAT_SENSOR;
                glow = Textures.BlockIcons.OVERLAY_HATCH_HEAT_SENSOR_GLOW;
                if (front == null || glow == null) throw gap("原生前口图标缺失");
            } catch (ReflectiveOperationException | LinkageError failure) {
                throw unavailable("固定外观ABI不可用", failure);
            }
        }
    }
    private static VanillaBlockAppearance.Unavailable unavailable(String context, Throwable failure) {
        GregTechAbi.expectedFailure(failure);
        return new VanillaBlockAppearance.Unavailable("黑洞工具舱" + context, failure);
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) {
        return new VanillaBlockAppearance.Unavailable("黑洞工具舱" + reason);
    }
}
