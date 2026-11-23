package club.heiqi.qz_architect.gtnh.client.appearance;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntFunction;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.TAE;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAlignmentProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPowerSubstationProfile;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;

/** 812自有六面：front/back壳24，四侧壳23，后背端口随正式姿态与输出配置变化。 */
@SideOnly(Side.CLIENT)
final class GregTechPowerSubstationTextures {
    private static final String TYPE = "gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.storage.MTEPowerSubStation";
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechPowerSubstationTextures::gap);
    private GregTechPowerSubstationTextures() {}
    static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        Object prototype = definition == null ? null : definition.prototype();
        if (prototype == null || definition.id != 812 || !TYPE.equals(prototype.getClass().getName())) throw gap("精确812身份变化");
        int inputTier, outputTier;
        try {
            Class<?> type = prototype.getClass();
            if (!"substation.01.input.single".equals(ABI.method(type, "getMetaName", "gregtech.api.metatileentity.CommonMetaTileEntity", String.class).invoke(prototype))) throw gap("实际canonical变化");
            ABI.parents(type, "gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.base.GTPPMultiBlockBase");
            ABI.geometry(type, true);
            ABI.method(type, "getTexture", TYPE, ITexture[].class, IGregTechTileEntity.class, ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class);
            inputTier = Math.toIntExact((Long) ABI.method(type, "getInputTier", "gregtech.api.metatileentity.MetaTileEntity", long.class).invoke(prototype));
            outputTier = Math.toIntExact((Long) ABI.method(type, "getOutputTier", "gregtech.api.metatileentity.MetaTileEntity", long.class).invoke(prototype));
        } catch (ReflectiveOperationException | ArithmeticException failure) { throw gap("原型只读外观ABI不可用：" + failure); }
        SemanticValue configuration = GregTechMetaProfiles.values(state, GregTechPowerSubstationProfile.ID);
        String problem = GregTechPowerSubstationProfile.INSTANCE.validate(configuration); if (!problem.isEmpty()) throw gap(problem);
        SemanticValue pose = GregTechMetaProfiles.values(state, GregTechAlignmentProfile.ID);
        problem = new GregTechAlignmentProfile().validate(pose); if (!problem.isEmpty()) throw gap(problem);
        int forward = GregTechMetaState.SIDES.indexOf(SemanticFields.text(pose, "forward"));
        if (forward < 0 || forward >= 6) throw gap("正式forward无效");
        int back = ForgeDirection.getOrientation(forward).getOpposite().ordinal();
        boolean outputting = GregTechPowerSubstationProfile.outputting(configuration);
        ITexture[] ports = outputting ? Textures.BlockIcons.OVERLAYS_ENERGY_OUT_MULTI_2A : Textures.BlockIcons.OVERLAYS_ENERGY_IN_MULTI_2A;
        int portIndex = (outputting ? outputTier : inputTier) + 1;
        if (ports == null || portIndex < 0 || portIndex >= ports.length || ports[portIndex] == null) throw gap("实际端口等级图层缺席");
        ITexture endBody = Textures.BlockIcons.getCasingTextureForId(TAE.GTPP_INDEX(24));
        ITexture sideBody = Textures.BlockIcons.getCasingTextureForId(TAE.GTPP_INDEX(23));
        if (endBody == null || sideBody == null) throw gap("实际GTPP机壳23/24缺席");
        IntFunction<List<GregTechMachineTextures.Layer>> front = GregTechAlignedControllerCube.prepare(definition, state, endBody, Textures.BlockIcons.OVERLAY_FRONT_DISASSEMBLER, null);
        long revision = GregTechMachineResources.revision();
        @SuppressWarnings("unchecked") List<GregTechMachineTextures.Layer>[] faces = (List<GregTechMachineTextures.Layer>[]) new List<?>[6];
        for (int side = 0; side < faces.length; side++) {
            if (side == forward) faces[side] = front.apply(side);
            else {
                List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {side == back ? endBody : sideBody}, side));
                if (side == back) layers.addAll(GregTechMachineTextures.layers(new Object[] {ports[portIndex]}, side));
                if (layers.isEmpty()) throw gap("机壳图层不可见");
                faces[side] = Collections.unmodifiableList(layers);
            }
        }
        return GregTechResourceModels.faces(revision, GregTechPowerSubstationTextures::gap, side -> faces[side]);
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("GT储能站六面：" + reason); }
}
