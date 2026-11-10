package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraftforge.common.util.ForgeDirection;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Dyes;
import gregtech.api.enums.MaterialIconRegistry;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTECable;
import gregtech.api.metatileentity.implementations.MTEFluidPipe;
import gregtech.api.metatileentity.implementations.MTEItemPipe;
import gregtech.api.render.ISBRWorldContext;
import club.heiqi.qz_architect.client.PreviewPart;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.BlockAccess;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverState;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechCoverContent;

/**
 * MIT；265标准电缆、GT++ Cable、流体管、物品管的自有面网格。
 * 纹理和几何只消费同一宿主快照的原型事实与正式目标连接，玩家工具的临时隐藏模式归现场显示。
 * 本类不注册Frame或覆盖已有分发；主控按正式family把本renderer接入既有外观注册入口。
 */
@SideOnly(Side.CLIENT)
public final class GregTechPipeAppearance {
    private static final String ROOT = "gregtech.api.metatileentity.";
    private static final String CABLE = ROOT + "implementations.MTECable";
    private static final String FLUID = ROOT + "implementations.MTEFluidPipe";
    private static final String ITEM = ROOT + "implementations.MTEItemPipe";
    private static final String PIPE = ROOT + "MetaPipeEntity";
    private static final int[][] BORDER_SIDES = {{2, 3, 5, 4}, {2, 3, 4, 5}, {1, 0, 5, 4},
        {1, 0, 4, 5}, {1, 0, 2, 3}, {1, 0, 3, 2}};
    private static final VanillaBlockAppearance.Renderer RENDERER = new VanillaBlockAppearance.Renderer() {
        public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain) {
            return GregTechPipeAppearance.compile(part, cell, terrain, Integer.MAX_VALUE);
        }
        public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain, int maximumFaces) {
            return GregTechPipeAppearance.compile(part, cell, terrain, maximumFaces);
        }
        public String problem(PreviewPart part, PreviewPart.Cell cell) { return GregTechPipeAppearance.problem(part, cell); }
    };

    private GregTechPipeAppearance() {}

    /** 交由共同内容分发选择三种正式family；本类保持Frame与其他MTE提供者的注册所有权。 */
    public static VanillaBlockAppearance.Renderer renderer() { return RENDERER; }

    public static String problem(PreviewPart part, PreviewPart.Cell cell) {
        try {
            prepare(part, cell, false, Integer.MAX_VALUE);
            return Loader.isModLoaded("angelica") ? "当前预览显示管线自身材质，资源包连接纹理尚未随邻接变化" : "";
        } catch (VanillaBlockAppearance.Unavailable gap) { return gap.getMessage(); }
    }

    private static AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain, int maximumFaces) {
        Prepared prepared = prepare(part, cell, terrain, maximumFaces);
        prepared.requireResources();
        AppearanceMesh.Builder output = AppearanceMesh.builder();
        for (DrawFace face : prepared.faces)
            for (GregTechMachineTextures.Layer layer : face.layers) face.geometry.append(output, layer);
        prepared.requireResources();
        return output.build();
    }

    private static Prepared prepare(PreviewPart part, PreviewPart.Cell cell, boolean terrain, int maximumFaces) {
        if (maximumFaces < 0) throw budget(0, maximumFaces);
        long revision = GregTechMachineResources.revision();
        Interpretation value = part.contentStates.get(new PreviewPart.Key(cell.x, cell.y, cell.z));
        if (value == null || !value.semanticComplete || !GregTechContracts.META_PIPE.equals(value.identity))
            throw gap("缺少完整共同管线正式状态");
        SemanticValue state = value.state;
        ForgeGregTechMachines host = ForgeGregTechMachines.from(part.blockContent, value.identity);
        ForgeGregTechMachines.Definition definition;
        try { definition = host.definition(state); }
        catch (IOException invalid) { throw gap(invalid.getMessage()); }
        Prototype prototype = new Prototype(definition);
        String identity = part.blockContent.installationIdentity(value);
        Block block = Block.getBlockFromName(identity);
        if (!ForgeGregTechMachines.HOST.equals(identity)
            || block == null || !identity.equals(Block.blockRegistry.getNameForObject(block))
            || !"gregtech.common.blocks.BlockMachines".equals(block.getClass().getName()))
            throw gap("宿主缺少265实际BlockMachines定义");
        int connections = mask(state, "connections", true);
        SemanticValue flags = SemanticFields.get(state, "connection_flags");
        if (flags != null) {
            if (flags.type != SemanticValue.Type.INT) throw gap("非方向连接标记不是INT");
            if (flags.bits() != 0) throw gap("非方向连接标记尚无已证明的265外观：" + flags.bits());
        } else {
            SemanticValue raw = SemanticFields.get(SemanticFields.get(state, "properties"), "mConnections");
            if (raw != null && raw.type == SemanticValue.Type.BYTE && (raw.bits() & 192) != 0)
                throw gap("来源含尚未解释的非方向连接标记：" + (raw.bits() & 192));
        }
        int disabled = mask(state, "input_disabled", false);
        if (disabled != 0 && !FLUID.equals(prototype.type)) throw gap("输入禁用侧纹理需要标准流体管");
        int color = SemanticFields.integer(state, "color", -1);
        if (color < -1 || color > 15) throw gap("染色索引超出-1..15");
        Object[] coverTextures = new Object[6];
        int coverMask = 0;
        try {
            SemanticValue covers = GregTechCoverContent.covers(state, host.coverTable());
            if (covers != null) for (Map.Entry<String, SemanticValue> entry : covers.propertyValues().entrySet()) {
                int side = GregTechCoverState.SIDES.indexOf(entry.getKey());
                if (side < 0) throw gap("盖板缺少命名世界侧");
                Object texture = GregTechCoverContent.texture(entry.getValue(), true, host.coverTable());
                if (texture == null) throw gap("盖板缺少当前管线侧材质：" + entry.getKey());
                coverTextures[side] = texture;
                coverMask |= 1 << side;
            }
        } catch (IOException invalid) { throw gap(invalid.getMessage()); }
        int textureConnections = normalizedTextureConnections(connections);
        List<List<GregTechMachineTextures.Layer>> body = new ArrayList<>(6);
        for (int side = 0; side < 6; side++) {
            // BaseMetaPipeEntity按world normal一次选材质；所有同normal的连接臂表面共享此选择。
            boolean connected = textureConnections == 0 || (textureConnections & (1 << side)) != 0;
            body.add(prototype.layers(side, connected, color, disabled));
        }
        List<GregTechPipeGeometry.Facet> geometry = GregTechPipeGeometry.describe(prototype.thickness, connections, coverMask);
        List<List<List<GregTechMachineTextures.Layer>>> coverLayers = new ArrayList<>(6);
        for (int side = 0; side < 6; side++) coverLayers.add(new ArrayList<>(Collections.nCopies(6, null)));
        BlockAccess access = terrain ? new BlockAccess(part, true) : null;
        int x = terrain ? Math.toIntExact(cell.x) : 0, y = terrain ? Math.toIntExact(cell.y) : 0,
            z = terrain ? Math.toIntExact(cell.z) : 0;
        List<DrawFace> output = new ArrayList<>(geometry.size());
        long count = 0;
        for (GregTechPipeGeometry.Facet facet : geometry) {
            List<GregTechMachineTextures.Layer> layers;
            if (facet.coverSide < 0) layers = body.get(facet.normal);
            else {
                List<List<GregTechMachineTextures.Layer>> normals = coverLayers.get(facet.coverSide);
                layers = normals.get(facet.normal);
                if (layers == null) {
                    // 盖板每个内、外、侧面按自身normal解层，保留Sided材质的真实朝向。
                    layers = GregTechMachineTextures.layers(new Object[] {coverTextures[facet.coverSide]}, facet.normal);
                    normals.set(facet.normal, layers);
                }
            }
            if (terrain && facet.fullCubeFace()) {
                ForgeDirection direction = ForgeDirection.getOrientation(facet.normal);
                if (access.getBlock(x + direction.offsetX, y + direction.offsetY, z + direction.offsetZ).isOpaqueCube()) continue;
            }
            count = Math.addExact(count, layers.size());
            output.add(new DrawFace(facet, layers));
        }
        if (count > maximumFaces) throw budget(count, maximumFaces);
        Prepared result = new Prepared(output, revision);
        result.requireResources();
        return result;
    }

    private static int normalizedTextureConnections(int connections) {
        if (connections == 1 || connections == 2) return 3;
        if (connections == 4 || connections == 8) return 12;
        if (connections == 16 || connections == 32) return 48;
        return connections;
    }

    private static int mask(SemanticValue state, String name, boolean required) {
        SemanticValue value = SemanticFields.get(state, name);
        if (value == null) {
            if (required) throw gap("缺少明确正式六侧集合：" + name);
            return 0;
        }
        if (value.type != SemanticValue.Type.LIST) throw gap("六侧集合不是LIST：" + name);
        int mask = 0;
        for (SemanticValue side : value.list()) {
            int index = side.type == SemanticValue.Type.TEXT ? GregTechMetaState.SIDES.indexOf(side.text()) : -1;
            if (index < 0 || (mask & (1 << index)) != 0) throw gap("六侧集合含未知或重复方向：" + name);
            mask |= 1 << index;
        }
        return mask;
    }

    private static VanillaBlockAppearance.Unavailable gap(String detail) {
        return new VanillaBlockAppearance.Unavailable("GT管线外观：" + detail);
    }
    private static VanillaBlockAppearance.BudgetUnavailable budget(long faces, int available) {
        return new VanillaBlockAppearance.BudgetUnavailable("GT管线真实材质面超过当前共享预算；需要" + faces + "面，可用" + available + "面");
    }

    private static final class Prepared {
        final List<DrawFace> faces;
        final long resourceRevision;
        Prepared(List<DrawFace> faces, long revision) {
            this.faces = Collections.unmodifiableList(new ArrayList<>(faces));
            resourceRevision = revision;
        }
        void requireResources() {
            if (resourceRevision != GregTechMachineResources.revision())
                throw gap("材质资源代次已变化，等待重新编译");
        }
    }
    private static final class DrawFace {
        final GregTechPipeGeometry.Facet geometry;
        final List<GregTechMachineTextures.Layer> layers;
        DrawFace(GregTechPipeGeometry.Facet geometry, List<GregTechMachineTextures.Layer> layers) {
            this.geometry = geometry; this.layers = layers;
        }
    }

    /** 每次编译读取本次Definition的不可变原型字段；不调用getTexture或getThickness。 */
    private static final class Prototype {
        final String type;
        final float thickness;
        final Materials material;
        final boolean insulated, restrictive;
        final int channels;
        final short[] rgba;
        final boolean cable;
        final IIconContainer cableIcon;
        Prototype(ForgeGregTechMachines.Definition definition) {
            Object value = definition.prototype(); String family = definition.family;
            if (value == null) throw gap("固定Definition缺少原型");
            Class<?> actual = value.getClass();
            type = actual.getName();
            if (GregTechGtppCableTextures.matches(definition)) {
                GregTechGtppCableTextures.Facts facts = GregTechGtppCableTextures.describe(definition);
                thickness = facts.thickness; insulated = facts.insulated; cableIcon = facts.wireIcon; rgba = facts.rgba();
                material = null; cable = true; restrictive = false; channels = 1;
                return;
            }
            cable = CABLE.equals(type);
            if (CABLE.equals(type) && "cable".equals(family)) {
                MTECable cable = (MTECable) value;
                thickness = cable.mThickNess; material = cable.mMaterial; insulated = cable.mInsulated;
                restrictive = false; channels = 1;
            } else if (FLUID.equals(type) && "fluid_pipe".equals(family)) {
                MTEFluidPipe pipe = (MTEFluidPipe) value;
                thickness = pipe.mThickNess; material = pipe.mMaterial; channels = pipe.mPipeAmount;
                insulated = restrictive = false;
            } else if (ITEM.equals(type) && "item_pipe".equals(family)) {
                MTEItemPipe pipe = (MTEItemPipe) value;
                thickness = pipe.mThickNess; material = pipe.mMaterial; restrictive = pipe.mIsRestrictive;
                insulated = false; channels = 1;
            } else throw gap("尚未准入的精确管线类或能力族：" + type + "/" + family);
            requireAbi(actual);
            if (!Float.isFinite(thickness) || thickness <= 0 || thickness > 1)
                throw gap("实际管线直径超出已解释范围：" + thickness);
            if (material == null || material.mIconSet == null || material.mRGBa == null || material.mRGBa.length != 4)
                throw gap(type + "缺少实际材料图标或四通道颜色");
            if (channels <= 0) throw gap("流体通道数量无效：" + channels);
            rgba = material.mRGBa.clone();
            cableIcon = cable ? materialIcon(MaterialIconRegistry.IconType.WIRE.ordinal()) : null;
        }
        private void requireAbi(Class<?> actual) {
            try {
                owner(actual.getMethod("renderInWorld", ISBRWorldContext.class), PIPE);
                owner(actual.getMethod("getThickness"), PIPE);
                owner(actual.getMethod("getCollisionThickness"), type);
                owner(actual.getMethod("renderInside", ForgeDirection.class), type);
                owner(actual.getMethod("getTexture", IGregTechTileEntity.class, ForgeDirection.class,
                    int.class, int.class, boolean.class, boolean.class), type);
                if (FLUID.equals(type)) {
                    owner(actual.getDeclaredMethod("getBaseTexture", boolean.class, int.class), FLUID);
                    owner(actual.getMethod("isInputDisabledAtSide", ForgeDirection.class), FLUID);
                }
            } catch (ReflectiveOperationException | SecurityException invalid) {
                throw gap(type + "缺少265标准管线材质ABI：" + invalid.getClass().getSimpleName());
            }
        }
        private static void owner(Method method, String expected) {
            if (!expected.equals(method.getDeclaringClass().getName()))
                throw gap(method.getName() + "由未知声明者覆写：" + method.getDeclaringClass().getName());
        }
        List<GregTechMachineTextures.Layer> layers(int side, boolean connected, int color, int disabled) {
            List<GregTechMachineTextures.Layer> result = new ArrayList<>();
            if (cable) cable(result, side, connected, color);
            else {
                OrePrefixes prefix;
                if (!connected) prefix = OrePrefixes.pipe;
                else if (FLUID.equals(type) && channels >= 9) prefix = OrePrefixes.pipeNonuple;
                else if (FLUID.equals(type) && channels >= 4) prefix = OrePrefixes.pipeQuadruple;
                else prefix = endPrefix(thickness);
                result.addAll(GregTechMachineTextures.iconLayers(materialIcon(prefix.getTextureIndex()), side, modulation(color, rgba), false));
                if (restrictive) result.addAll(GregTechMachineTextures.iconLayers(Textures.BlockIcons.PIPE_RESTRICTOR, side, 0xFFFFFF, false));
                if (FLUID.equals(type) && disabled != 0) {
                    int border = 0;
                    for (int index = 0; index < 4; index++)
                        if ((disabled & (1 << BORDER_SIDES[side][index])) != 0) border |= 1 << index;
                    IIconContainer icon = restrictor(border);
                    if (icon != null) result.addAll(GregTechMachineTextures.iconLayers(icon, side, 0xFFFFFF, false));
                }
            }
            return Collections.unmodifiableList(result);
        }
        private void cable(List<GregTechMachineTextures.Layer> result, int side, boolean connected, int color) {
            IIconContainer wire = cableIcon;
            if (!insulated) result.addAll(GregTechMachineTextures.iconLayers(wire, side, modulation(color, rgba), false));
            else if (!connected || thickness < .124F)
                result.addAll(GregTechMachineTextures.iconLayers(Textures.BlockIcons.INSULATION_FULL, side, modulation(color, Dyes.CABLE_INSULATION.getRGBA()), false));
            else {
                // 265绝缘电缆端面金属维持材料本色，仅绝缘层受染色替换。
                result.addAll(GregTechMachineTextures.iconLayers(wire, side, GregTechMachineTextures.rgb(rgba), false));
                IIconContainer insulation = thickness < .374F ? Textures.BlockIcons.INSULATION_TINY
                    : thickness < .499F ? Textures.BlockIcons.INSULATION_SMALL
                    : thickness < .624F ? Textures.BlockIcons.INSULATION_MEDIUM
                    : thickness < .749F ? Textures.BlockIcons.INSULATION_MEDIUM_PLUS
                    : thickness < .874F ? Textures.BlockIcons.INSULATION_LARGE : Textures.BlockIcons.INSULATION_HUGE;
                result.addAll(GregTechMachineTextures.iconLayers(insulation, side, modulation(color, Dyes.CABLE_INSULATION.getRGBA()), false));
            }
        }
        private IIconContainer materialIcon(int index) {
            IIconContainer[] icons = material.mIconSet.mTextures;
            if (index < 0 || index >= icons.length || icons[index] == null) throw gap(type + "缺少原型材料图标：" + index);
            return icons[index];
        }
    }

    private static int modulation(int color, short[] source) { return GregTechMachineTextures.rgb(Dyes.getModulation(color, source)); }
    private static OrePrefixes endPrefix(float thickness) {
        return thickness < .124F ? OrePrefixes.pipe : thickness < .374F ? OrePrefixes.pipeTiny
            : thickness < .499F ? OrePrefixes.pipeSmall : thickness < .749F ? OrePrefixes.pipeMedium
            : thickness < .874F ? OrePrefixes.pipeLarge : OrePrefixes.pipeHuge;
    }
    private static IIconContainer restrictor(int mask) {
        switch (mask) {
            case 0: return null;
            case 1: return Textures.BlockIcons.PIPE_RESTRICTOR_UP;
            case 2: return Textures.BlockIcons.PIPE_RESTRICTOR_DOWN;
            case 3: return Textures.BlockIcons.PIPE_RESTRICTOR_UD;
            case 4: return Textures.BlockIcons.PIPE_RESTRICTOR_LEFT;
            case 5: return Textures.BlockIcons.PIPE_RESTRICTOR_UL;
            case 6: return Textures.BlockIcons.PIPE_RESTRICTOR_DL;
            case 7: return Textures.BlockIcons.PIPE_RESTRICTOR_NR;
            case 8: return Textures.BlockIcons.PIPE_RESTRICTOR_RIGHT;
            case 9: return Textures.BlockIcons.PIPE_RESTRICTOR_UR;
            case 10: return Textures.BlockIcons.PIPE_RESTRICTOR_DR;
            case 11: return Textures.BlockIcons.PIPE_RESTRICTOR_NL;
            case 12: return Textures.BlockIcons.PIPE_RESTRICTOR_LR;
            case 13: return Textures.BlockIcons.PIPE_RESTRICTOR_ND;
            case 14: return Textures.BlockIcons.PIPE_RESTRICTOR_NU;
            case 15: return Textures.BlockIcons.PIPE_RESTRICTOR;
            default: throw gap("输入限制边框标记无效：" + mask);
        }
    }
}
