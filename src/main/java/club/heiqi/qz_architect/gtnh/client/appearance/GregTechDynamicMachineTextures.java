package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntFunction;

import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Dyes;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.render.ISBRWorldContext;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.client.appearance.VanillaGhostTextures;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.client.model.ObjModel;
import club.heiqi.qz_architect.gtnh.client.model.ObjModelResources;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchAppearance;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechHatchContext;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** GT265 冰淇淋机和视线舱的施工态外观。 */
@SideOnly(Side.CLIENT)
final class GregTechDynamicMachineTextures {
    private static final String ICE_CREAM = "gregtech.common.tileentities.machines.basic.MTEIceCreamMachine";
    private static final String LINE_OF_SIGHT = "tectech.thing.metaTileEntity.hatch.bec.MTEHatchLoS";
    private static final String FACTORY_HATCH = "tectech.thing.metaTileEntity.hatch.MTEBaseFactoryHatch";
    private static final String IMPLEMENTATIONS = "gregtech.api.metatileentity.implementations.";
    private static final String COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    private static final String MODEL = "gregtech:textures/model/ice_cream_machine.obj";
    private static final String TEXTURE = "gregtech:textures/model/ice_cream_machine.png";
    private static final int HATCH_TIER = 11;
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechDynamicMachineTextures::gap);
    private static final GregTechResourceModels<Port> PORTS = new GregTechResourceModels<>(GregTechDynamicMachineTextures::gap);

    private GregTechDynamicMachineTextures() {}

    static void installResources() {
        VanillaGhostTextures.registerResource(TEXTURE);
        ObjModelResources.registerResource(MODEL);
        ObjModelResources.install();
    }

    static boolean matchesIceCream(ForgeGregTechMachines.Definition definition) {
        return matches(definition, 20000, ICE_CREAM);
    }

    static boolean matchesLineOfSight(ForgeGregTechMachines.Definition definition) {
        return matches(definition, 15481, LINE_OF_SIGHT);
    }

    static String problem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        if (!matchesLineOfSight(definition)) return "";
        String background = GregTechHatchAppearance.observed(state) == null ? "未记录成型机壳，预览采用默认等级机壳。" : "";
        return background + "视线舱预览显示静止舱体。端点配对、主机活动状态和动态光束由现场重新决定。";
    }

    static Prepared prepareIceCream(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        if (!matchesIceCream(definition)) throw gap("冰淇淋机与已核原型不符");
        // MTEIceCreamMachine.renderTESR 以 mMainFacing 旋转，基座的 facing 是独立方向。
        int main = GregTechMetaState.SIDES.indexOf(SemanticFields.text(state, "main_facing"));
        int[] basis;
        switch (ForgeDirection.getOrientation(main)) {
            case EAST: basis = new int[] {1, 2, 3}; break;
            case NORTH: basis = new int[] {3, 2, -1}; break;
            case WEST: basis = new int[] {-1, 2, -3}; break;
            case SOUTH: basis = new int[] {-3, 2, 1}; break;
            default: throw gap("冰淇淋机需要正式水平主朝向 main_facing");
        }
        GregTechMachineResources.Token resources = GregTechMachineResources.token();
        long models = ObjModelResources.revision(), textures = VanillaGhostTextures.revision();
        ObjModel model = ObjModelResources.snapshot(MODEL);
        IIcon icon;
        try { icon = VanillaGhostTextures.icon(TEXTURE); }
        catch (IllegalArgumentException | IllegalStateException error) {
            throw gap("冰淇淋机当前模型贴图不可用，" + error.getMessage());
        }
        Prepared prepared = new Prepared(model, icon, basis, resources, models, textures);
        prepared.requireCurrent();
        return prepared;
    }

    static IntFunction<List<GregTechMachineTextures.Layer>> prepareLineOfSight(ForgeGregTechMachines.Definition definition,
        SemanticValue state, int color, ForgeBlockContent source) {
        int front = GregTechMetaState.SIDES.indexOf(SemanticFields.text(state, "facing"));
        if (!matchesLineOfSight(definition) || front < 0 || color < -1 || color > 15)
            throw gap("视线舱需要已核原型、正式六侧朝向及合法染色");
        Port port = PORTS.get(definition, revision -> loadPort(definition, revision));
        SemanticValue observed = GregTechHatchAppearance.observed(state);
        SemanticValue background = observed == null ? GregTechHatchAppearance.tierDefault() : observed;
        GregTechHatchContext contexts = definition.profiles.hatchContext();
        final int texture;
        try { texture = contexts.textureId(background); }
        catch (IOException error) { throw gap(error.getMessage()); }
        int tint = GregTechMachineTextures.rgb(Dyes.getModulation(color, Dyes.MACHINE_METAL.getRGBA()));
        return GregTechResourceModels.faces(port.revision, GregTechDynamicMachineTextures::gap, side -> {
            Object casing = GregTechHatchTextures.background(contexts, background, texture, HATCH_TIER, color, source);
            List<GregTechMachineTextures.Layer> base = GregTechMachineTextures.layers(new Object[] {casing}, side);
            if (base.isEmpty()) throw gap("视线舱机壳底纹不可见");
            if (side != front) return base;
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(base);
            layers.addAll(GregTechMachineTextures.iconLayers(port.inactive, side, tint, false));
            layers.addAll(GregTechMachineTextures.iconLayers(port.connector, side, 0xFFFFFF, false));
            return Collections.unmodifiableList(layers);
        });
    }

    private static Port loadPort(ForgeGregTechMachines.Definition definition, long revision) {
        Class<?> type = definition.prototype().getClass();
        try {
            String hatch = IMPLEMENTATIONS + "MTEHatch";
            ABI.parents(type, FACTORY_HATCH, hatch);
            ABI.method(type, "getTexture", hatch, ITexture[].class, IGregTechTileEntity.class,
                ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class);
            ABI.method(type, "getTextureSet", hatch, ITexture[][][].class, ITexture[].class);
            ABI.method(type, "getCasingTexture", hatch, ITexture.class);
            ABI.method(type, "getTexturesInactive", FACTORY_HATCH, ITexture[].class, ITexture.class);
            ABI.method(type, "renderInWorld", COMMON, boolean.class, ISBRWorldContext.class);
            ABI.method(type, "getCollisionBoundingBoxFromPool", COMMON, AxisAlignedBB.class, World.class, int.class, int.class, int.class);
            GregTechHatchTextures.requireEmptyTextures(definition.prototype());
            Field tier = ABI.immutableField(type, "mTier", IMPLEMENTATIONS + "MTETieredMachineBlock", byte.class);
            if (tier.getByte(definition.prototype()) != HATCH_TIER) throw gap("视线舱原型等级与注册值不符");
            Class<?> owner = type.getSuperclass();
            return new Port(icon(owner, "EM_D_SIDES"), icon(owner, "EM_D_CONN"), revision);
        } catch (ReflectiveOperationException | SecurityException error) {
            throw gap("视线舱原生材质声明不可用，" + error.getMessage());
        }
    }

    private static IIconContainer icon(Class<?> owner, String name) throws ReflectiveOperationException {
        Field field = owner.getDeclaredField(name);
        int flags = field.getModifiers();
        if (field.getType() != IIconContainer.class || !Modifier.isPublic(flags) || !Modifier.isStatic(flags)
            || !Modifier.isFinal(flags)) throw gap("视线舱原图标声明变化，" + name);
        IIconContainer icon = (IIconContainer) field.get(null);
        if (icon == null) throw gap("视线舱原图标未注册，" + name);
        return icon;
    }

    private static boolean matches(ForgeGregTechMachines.Definition definition, int id, String type) {
        return definition != null && !definition.pipe && definition.id == id
            && type.equals(definition.prototype().getClass().getName());
    }

    static final class Prepared implements GregTechMachineStrategies.Geometry {
        private final ObjModel model;
        private final IIcon icon;
        private final int[] basis;
        private final GregTechMachineResources.Token resources;
        private final long models, textures;

        private Prepared(ObjModel model, IIcon icon, int[] basis, GregTechMachineResources.Token resources,
            long models, long textures) {
            this.model = model;
            this.icon = icon;
            this.basis = basis;
            this.resources = resources;
            this.models = models;
            this.textures = textures;
        }

        @Override
        public int faceCount() {
            return model.faceCount();
        }

        /** 调用方先从共享面预算扣除 faceCount，再追加整台 OBJ。 */
        @Override
        public void append(AppearanceMesh.Builder output) {
            requireCurrent();
            AppearanceMesh.Builder local = AppearanceMesh.builder().limitQuads(faceCount());
            GregTechEffectGeometry.obj(local, model, icon, new GregTechEffectGeometry.Matrix(), basis, 1, 1, 1, 1);
            AppearanceMesh mesh = local.build();
            // 共用 OBJ 网格以块中心为原点，冰淇淋机原生 TESR 的原点在顶面中心。
            for (int i = 0; i < mesh.getVertexCount(); i++) {
                float y = mesh.get(i, 1) + .5f;
                if (!Float.isFinite(y)) throw gap("冰淇淋机模型高度超出有限坐标");
                output.vertex(mesh.get(i, 0), y, mesh.get(i, 2), mesh.get(i, 3), mesh.get(i, 4),
                    mesh.get(i, 5), mesh.get(i, 6), mesh.get(i, 7), mesh.get(i, 8));
            }
            requireCurrent();
        }

        @Override
        public void requireCurrent() {
            resources.requireCurrent(GregTechDynamicMachineTextures::gap);
            if (models != ObjModelResources.revision() || textures != VanillaGhostTextures.revision())
                throw gap("冰淇淋机模型或贴图资源版本变化，等待重编译");
        }
    }

    private static final class Port {
        final IIconContainer inactive, connector;
        final long revision;

        Port(IIconContainer inactive, IIconContainer connector, long revision) {
            this.inactive = inactive;
            this.connector = connector;
            this.revision = revision;
        }
    }

    private static VanillaBlockAppearance.Unavailable gap(String reason) {
        return new VanillaBlockAppearance.Unavailable("GT 动态机器外观：" + reason);
    }
}
