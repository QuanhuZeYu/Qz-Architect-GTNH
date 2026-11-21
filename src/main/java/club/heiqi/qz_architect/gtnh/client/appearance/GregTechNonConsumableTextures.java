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
import gtPlusPlus.xmod.gregtech.common.blocks.textures.TexturesGtBlock;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechNonConsumableBinding;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 两叶相同active/inactive三层：真实背景、所属前口、始终发光的前口；由自有cube消费。 */
@SideOnly(Side.CLIENT)
final class GregTechNonConsumableTextures {
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechNonConsumableTextures::gap);
    private GregTechNonConsumableTextures() {}
    static boolean matches(ForgeGregTechMachines.Definition definition) { return definition != null && !definition.pipe && GregTechNonConsumableBinding.supported(definition.prototype()); }
    static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, SemanticValue state, int color, int facing, ForgeBlockContent content) {
        try {
            int tier = GregTechNonConsumableBinding.requireAppearance(definition); Class<?> type = definition.prototype().getClass();
            ABI.parents(type, "gregtech.api.metatileentity.implementations.MTEHatchNonConsumableBase", "gregtech.api.metatileentity.implementations.MTEHatch", "gregtech.api.metatileentity.implementations.MTEBasicTank", "gregtech.api.metatileentity.implementations.MTETieredMachineBlock", "gregtech.api.metatileentity.MetaTileEntity", "gregtech.api.metatileentity.CommonMetaTileEntity");
            GregTechHatchTextures.requirePortAbi(type, type.getName(), false); GregTechHatchTextures.requireEmptyTextures(definition.prototype());
            IIconContainer front = definition.id == 9415 ? Textures.BlockIcons.OVERLAY_NANITE_HATCH : TexturesGtBlock.Overlay_Bus_Catalyst;
            IIconContainer glow = definition.id == 9415 ? Textures.BlockIcons.OVERLAY_NANITE_HATCH_GLOW : TexturesGtBlock.Overlay_Bus_Catalyst;
            long revision = GregTechMachineResources.revision();
            // preparePort严格消费正式背景观察；原生不保存背景，缺根不得补成tier_default。
            IntFunction<List<GregTechMachineTextures.Layer>> normal = GregTechHatchTextures.preparePort(definition, state, tier, color, facing, front, content, revision, "非消耗舱");
            return GregTechResourceModels.faces(revision, GregTechNonConsumableTextures::gap, side -> {
                List<GregTechMachineTextures.Layer> layers = new ArrayList<>(normal.apply(side));
                if (side == facing) layers.addAll(GregTechMachineTextures.iconLayers(glow, side, 0xFFFFFF, true));
                return Collections.unmodifiableList(layers);
            });
        } catch (ReflectiveOperationException | IOException | LinkageError unavailable) {
            throw gap("所属原型/材质ABI不可用：" + GregTechAbi.expectedFailure(unavailable).getMessage());
        }
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("GT非消耗舱外观：" + reason); }
}
