package club.heiqi.qz_architect.gtnh.client.appearance;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntFunction;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.render.ISBRWorldContext;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAlignmentProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDroneProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechDroneBinding;

/** GT265 无人机中心的双面控制器方块。原 TESR 的运行态派生外观需独立适配。 */
@SideOnly(Side.CLIENT)
final class GregTechDroneCentreTextures {
    private static final String TYPE = GregTechDroneBinding.CENTRE;
    private static final String COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    // Casings.SolidSteelMachineCasing 的原生纹理 ID 为 16（页 0、索引 16）。
    private static final int CASING_TEXTURE_ID = 16;
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechDroneCentreTextures::gap);
    private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechDroneCentreTextures::gap);

    private GregTechDroneCentreTextures() {}

    static boolean matches(ForgeGregTechMachines.Definition definition) {
        return !definition.pipe && (definition.id == 9400 || definition.id == 15568)
            && GregTechDroneBinding.isCentre(definition.prototype());
    }

    static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        if (!definition.profiles.has(GregTechAlignmentProfile.ID) || !definition.profiles.has(GregTechDroneProfiles.CENTRE_ID))
            throw gap("固定原型缺少姿态或中心配置绑定");
        SemanticValue alignment = GregTechMetaProfiles.values(state, GregTechAlignmentProfile.ID);
        GregTechMachineTextures.Pose pose = new GregTechMachineTextures.Pose(alignment);
        int front = GregTechMetaState.SIDES.indexOf(SemanticFields.text(alignment, "forward"));
        // 共同规范化已检查并移除旧 facing，控制器的唯一正面来源是正式 alignment。
        if (front < 2 || pose.rotation != 0) throw gap("正式姿态需要水平正面与默认旋转");
        int back = ForgeDirection.getOrientation(front).getOpposite().ordinal();
        Model model = MODELS.get(definition, revision -> model(definition, revision));
        return GregTechResourceModels.faces(model.revision, GregTechDroneCentreTextures::gap, side -> {
            List<GregTechMachineTextures.Layer> base = GregTechMachineTextures.layers(new Object[] {model.background}, side);
            if (base.isEmpty()) throw gap("原实心钢机壳底纹不可见");
            if (side != front && side != back) return base;
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(base);
            // 施工态用 INACTIVE 正脸，背面固定 FACE。两张原生图均只声明 extFacing，未启用 glow。
            IIconContainer overlay = side == front ? model.front : model.back;
            layers.addAll(GregTechMachineTextures.extendedIcon(overlay, side, pose));
            return Collections.unmodifiableList(layers);
        });
    }

    private static Model model(ForgeGregTechMachines.Definition definition, long revision) {
        if (!matches(definition)) throw gap("原型不属于已核的 9400/15568 中心");
        Class<?> type = definition.prototype().getClass();
        try {
            ABI.parents(type, "gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase");
            ABI.method(type, "getTexture", TYPE, ITexture[].class, IGregTechTileEntity.class,
                ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class);
            ABI.method(type, "getCasingTexture", TYPE, ITexture.class);
            ABI.method(type, "renderInWorld", COMMON, boolean.class, ISBRWorldContext.class);
            ABI.method(type, "getCollisionBoundingBoxFromPool", COMMON, AxisAlignedBB.class, World.class, int.class, int.class, int.class);
            Object background = Textures.BlockIcons.getCasingTextureForId(CASING_TEXTURE_ID);
            if (background == null) throw gap("原实心钢机壳底纹未注册");
            return new Model(background, icon(type, "INACTIVE"), icon(type, "FACE"), revision);
        } catch (ReflectiveOperationException | SecurityException unavailable) {
            throw gap("265 外观 ABI 不可用：" + unavailable.getMessage());
        }
    }

    private static IIconContainer icon(Class<?> type, String name) throws ReflectiveOperationException {
        Field field = type.getDeclaredField(name);
        int flags = field.getModifiers();
        if (field.getType() != IIconContainer.class || !Modifier.isStatic(flags) || !Modifier.isFinal(flags))
            throw gap("原静态图标声明变化：" + name);
        field.setAccessible(true);
        IIconContainer icon = (IIconContainer) field.get(null);
        if (icon == null) throw gap("原静态图标缺失：" + name);
        return icon;
    }

    private static final class Model {
        final Object background;
        final IIconContainer front, back;
        final long revision;

        Model(Object background, IIconContainer front, IIconContainer back, long revision) {
            this.background = background;
            this.front = front;
            this.back = back;
            this.revision = revision;
        }
    }

    private static VanillaBlockAppearance.Unavailable gap(String reason) {
        return new VanillaBlockAppearance.Unavailable("GT 无人机中心外观：" + reason);
    }
}
