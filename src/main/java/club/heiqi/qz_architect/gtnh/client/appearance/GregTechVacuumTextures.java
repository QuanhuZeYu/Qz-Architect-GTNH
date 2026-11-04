package club.heiqi.qz_architect.gtnh.client.appearance;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntFunction;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;
import net.minecraft.client.renderer.texture.TextureMap;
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
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiblockProfile;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;

/** MIT；精确GT265真空冷冻机的只读底纹与正式姿态，不委托原生材质或绘制回调。 */
@SideOnly(Side.CLIENT)
final class GregTechVacuumTextures {
    private static final String TYPE = "gregtech.common.tileentities.machines.multi.MTEVacuumFreezer";
    private static final String COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    private GregTechVacuumTextures() {}

    static boolean matches(ForgeGregTechMachines.Definition definition) {
        return definition.prototype() != null && TYPE.equals(definition.prototype().getClass().getName());
    }

    static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        if (!matches(definition) || definition.id != 1002 || definition.pipe || !"multimachine.vacuumfreezer".equals(SemanticFields.text(state, "machine")))
            throw gap("不是已核1002命名原型");
        if (!definition.profiles.has(GregTechAlignmentProfile.ID) || !definition.profiles.has(GregTechMultiblockProfile.ID))
            throw gap("固定Definition缺少姿态或标准配置绑定");
        SemanticValue pose = GregTechMetaProfiles.values(state, GregTechAlignmentProfile.ID),
            mode = GregTechMetaProfiles.values(state, GregTechMultiblockProfile.ID);
        String problem = new GregTechAlignmentProfile().validate(pose);
        if (!problem.isEmpty()) throw gap(problem);
        problem = new GregTechMultiblockProfile().validate(mode);
        if (!problem.isEmpty()) throw gap(problem);
        verify(definition.prototype().getClass());
        int forward = GregTechMetaState.SIDES.indexOf(SemanticFields.text(pose, "forward")),
            up = GregTechMetaState.SIDES.indexOf(SemanticFields.text(pose, "up"));
        boolean horizontal = SemanticFields.flag(pose, "mirrored");
        int rotation = rotation(forward, up, horizontal);
        SemanticValue activeValue = SemanticFields.get(SemanticFields.get(state, "properties"), "mActive");
        if (activeValue != null && (activeValue.type != SemanticValue.Type.BYTE || activeValue.bits() < 0 || activeValue.bits() > 1))
            throw gap("来源mActive不是0/1 BYTE");
        boolean active = activeValue != null && activeValue.bits() != 0;
        long revision = GregTechMachineResources.revision();
        boolean fixedBottom = GregTechMachineResources.fixedBottom(), glow = GregTechMachineResources.glowEnabled();
        Object[][] pages = Textures.BlockIcons.casingTexturePages;
        if (pages == null || pages.length == 0 || pages[0] == null || pages[0].length <= 17 || pages[0][17] == null)
            throw gap("FrostProof page0/index17实际底纹缺失");
        Object background = pages[0][17];
        @SuppressWarnings("unchecked")
        List<GregTechMachineTextures.Layer>[] faces = (List<GregTechMachineTextures.Layer>[]) new List<?>[6];
        for (int side = 0; side < faces.length; side++) {
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {background}, side));
            if (layers.isEmpty()) throw gap("FrostProof底纹不可见");
            if (side == forward) {
                GregTechMachineTextures.Uv uv = GregTechMachineTextures.Uv.extended(side, rotation, horizontal, fixedBottom);
                add(layers, active ? Textures.BlockIcons.OVERLAY_FRONT_VACUUM_FREEZER_ACTIVE : Textures.BlockIcons.OVERLAY_FRONT_VACUUM_FREEZER, uv, false);
                if (glow) add(layers, active ? Textures.BlockIcons.OVERLAY_FRONT_VACUUM_FREEZER_ACTIVE_GLOW : Textures.BlockIcons.OVERLAY_FRONT_VACUUM_FREEZER_GLOW, uv, true);
            }
            faces[side] = Collections.unmodifiableList(layers);
        }
        if (revision != GregTechMachineResources.revision()) throw gap("准备材质时资源代次已变化");
        // 每次编译只捕获本资源代次的六面，旧sprite不跨revision复用；共同cube仍负责盖板与面预算。
        return side -> {
            if (side < 0 || side > 5) throw gap("材质面超出六侧");
            if (revision != GregTechMachineResources.revision()) throw gap("资源代次已变化，等待重编译");
            return faces[side];
        };
    }

    private static void add(List<GregTechMachineTextures.Layer> layers, IIconContainer container, GregTechMachineTextures.Uv uv, boolean emissive) {
        if (container == null) throw gap("正面图标容器缺失");
        if (!TextureMap.locationBlocksTexture.equals(container.getTextureFile()) || container.getIconPasses() != 1
            || container.getRenderIconPass() != 0 || !container.canRenderInPass(0) || container.canRenderInPass(1))
            throw gap("正面图标要求非方块图集或额外pass");
        // 原生builder默认RGB白色；container的独立overlay也固定白色，glow资格随所属层保留。
        icon(layers, container.getIcon(), uv, emissive);
        IIcon overlay = container.getOverlayIcon();
        if (overlay != null) icon(layers, overlay, uv, emissive);
    }
    private static void icon(List<GregTechMachineTextures.Layer> layers, IIcon icon, GregTechMachineTextures.Uv uv, boolean emissive) {
        if (icon == Textures.InvisibleIcon.INVISIBLE_ICON) return;
        layers.add(new GregTechMachineTextures.Layer(GregTechMachineResources.icon(icon, "真空冷冻机正面"), 0xFFFFFF, emissive, uv));
    }

    /** 非verticalFlip的唯一物理姿态；right/up基底和quarter-turn均用独立整数向量表达。 */
    static int rotation(int forward, int up, boolean mirrored) {
        if (forward < 0 || forward > 5 || up < 0 || up > 5 || forward / 2 == up / 2) throw gap("姿态方向不正交");
        int[] right = {4, 5, 4, 5, 3, 2}, normalUp = {2, 2, 1, 1, 1, 1};
        int a = mirrored ? right[forward] ^ 1 : right[forward], b = normalUp[forward];
        int[] candidates = {b, a, b ^ 1, a ^ 1};
        for (int rotation = 0; rotation < candidates.length; rotation++) if (up == candidates[rotation]) return rotation;
        throw gap("正式姿态不能映射为已核canonicalUV");
    }

    private static void verify(Class<?> type) {
        if (hasType(type, "gregtech.common.render.IMTERenderer")) throw gap("原型声明额外TESR几何");
        try {
            require(type, "getTexture", TYPE, ITexture[].class, IGregTechTileEntity.class, ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class);
            require(type, "getCasingTexture", TYPE, ITexture.class);
            require(type, "renderInWorld", COMMON, boolean.class, ISBRWorldContext.class);
            Method bounds = type.getMethod("getCollisionBoundingBoxFromPool", World.class, int.class, int.class, int.class);
            if (!COMMON.equals(bounds.getDeclaringClass().getName()) || bounds.getReturnType() != AxisAlignedBB.class)
                throw gap("原型声明非标准完整cube边界");
        } catch (ReflectiveOperationException | SecurityException error) { throw gap("265标准cube ABI不可用：" + error.getClass().getSimpleName()); }
    }
    private static void require(Class<?> type, String name, String owner, Class<?> result, Class<?>... parameters) throws ReflectiveOperationException {
        Method method = type.getMethod(name, parameters);
        if (!owner.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result) throw gap("未知方法声明或返回型：" + name);
    }
    private static boolean hasType(Class<?> type, String name) {
        if (type == null) return false;
        if (name.equals(type.getName()) || hasType(type.getSuperclass(), name)) return true;
        for (Class<?> value : type.getInterfaces()) if (hasType(value, name)) return true;
        return false;
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("GT真空冷冻机外观：" + reason); }
}
