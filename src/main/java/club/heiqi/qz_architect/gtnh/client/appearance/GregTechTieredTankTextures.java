package club.heiqi.qz_architect.gtnh.client.appearance;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntFunction;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechTieredTankProfile;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechTieredTankBinding;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 原罐世界UP面固定顶图标，其余五面侧图标；液量、活动和前向不改变静止层。 */
public final class GregTechTieredTankTextures {
    private GregTechTieredTankTextures() {}
    public static boolean matches(ForgeGregTechMachines.Definition definition) { return definition != null && !definition.pipe && GregTechTieredTankProfile.tier(definition.id) >= 0 && GregTechTieredTankBinding.supported(definition.prototype()); }
    public static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, SemanticValue state, int color, int facing, ForgeBlockContent source) {
        final long revision = GregTechMachineResources.revision();
        if (!matches(definition) || color < -1 || color > 15 || !definition.profiles.has(GregTechTieredTankProfile.ID)
            || !GregTechTieredTankProfile.values(definition.id).equals(GregTechMetaProfiles.values(state, GregTechTieredTankProfile.ID))) throw gap("精确成品/固有等级/染色不符");
        int tier = GregTechTieredTankProfile.tier(definition.id); Object prototype = definition.prototype(); Class<?> type = prototype.getClass();
        try {
            Field tierField = type.getField("mTier");
            if (!"gregtech.api.metatileentity.implementations.MTETieredMachineBlock".equals(tierField.getDeclaringClass().getName()) || tierField.getType() != byte.class || tierField.getByte(prototype) != tier
                || !GregTechTieredTankBinding.TYPE.equals(type.getMethod("getTexture", gregtech.api.interfaces.tileentity.IGregTechTileEntity.class, net.minecraftforge.common.util.ForgeDirection.class, net.minecraftforge.common.util.ForgeDirection.class, int.class, boolean.class, boolean.class).getDeclaringClass().getName())
                || !GregTechTieredTankProfile.machine(definition.id).equals(type.getMethod("getMetaName").invoke(prototype))) throw gap("原罐静止图层声明变化");
        } catch (java.lang.reflect.InvocationTargetException failure) {
            throw new IllegalStateException("GregTechTieredTankTextures原生材质事实执行失败：id=" + definition.id + "，type=" + type.getName(), failure.getCause());
        } catch (ReflectiveOperationException unavailable) { throw gap("静止材质ABI不可用：" + unavailable.getClass().getSimpleName()); }
        Object[][] casings = Textures.BlockIcons.MACHINE_CASINGS;
        if (casings == null || tier >= casings.length || casings[tier] == null || casings[tier].length != 17 || casings[tier][color + 1] == null) throw gap("固有等级/染色机壳未注册");
        final Object background = casings[tier][color + 1];
        final IIconContainer top = Textures.BlockIcons.OVERLAY_TOP_FLUIDTANK, sideIcon = Textures.BlockIcons.OVERLAY_SIDE_FLUIDTANK;
        if (top == null || sideIcon == null) throw gap("原顶面或侧面图标未注册");
        return GregTechResourceModels.faces(revision, GregTechTieredTankTextures::gap, side -> {
            if (side < 0 || side > 5) throw new IllegalArgumentException("TieredTank材质面超出六侧");
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {background}, side));
            if (layers.isEmpty()) throw gap("机壳背景不可见");
            layers.addAll(GregTechMachineTextures.iconLayers(side == 1 ? top : sideIcon, side, 0xFFFFFF, false)); return Collections.unmodifiableList(layers);
        });
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("GT++分级罐外观：" + reason); }
}
