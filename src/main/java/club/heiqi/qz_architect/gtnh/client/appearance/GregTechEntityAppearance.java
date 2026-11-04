package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;

import net.minecraft.block.Block;
import net.minecraft.util.IIcon;

import club.heiqi.qz_architect.client.PreviewPart;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.EntityAppearance;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.client.appearance.VanillaGhostGeometry;
import club.heiqi.qz_architect.client.appearance.VanillaGhostTextures;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.EntityPose;
import club.heiqi.qz_architect.gtnh.client.model.ObjModel;
import club.heiqi.qz_architect.gtnh.client.model.ObjModelResources;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEntitySemantics;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechEntityContent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** 原资源包的几何与等级纹理经CPU编译，实体姿态与镜像统一交自有backend。 */
@SideOnly(Side.CLIENT)
public final class GregTechEntityAppearance {
    private static final String ROOT = "gregtech:textures/model/drone/";
    private static boolean installed;
    private GregTechEntityAppearance() {}
    public static void install() {
        if (installed) return;
        for (int level = 1; level <= 4; level++) VanillaGhostTextures.registerResource(ROOT + "drone" + level + ".png");
        ObjModelResources.registerResource(ROOT + "drone.obj");
        ObjModelResources.registerResource(ROOT + "drone_blade.obj");
        ObjModelResources.install();
        EntityAppearance.register(GregTechEntitySemantics.POWDER, GregTechEntitySemantics.PROVIDER, null, new EntityAppearance.Renderer() {
            @Override public AppearanceMesh compile(PreviewPart.EntityMark entity, int maximumFaces) { return powder(entity, maximumFaces); }
            @Override public SemanticValue visualState(club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation content) {
                return select(content.state, "fuse");
            }
        });
        EntityAppearance.register(GregTechEntitySemantics.DRONE, GregTechEntitySemantics.PROVIDER, null, new EntityAppearance.Renderer() {
            @Override public AppearanceMesh compile(PreviewPart.EntityMark entity, int maximumFaces) { return drone(entity, maximumFaces); }
            @Override public SemanticValue visualState(club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation content) {
                return select(content.state, "level", "model_frame", "appearance_tick");
            }
        });
        installed = true;
    }
    private static SemanticValue select(SemanticValue state, String... fields) {
        SemanticValue result = SemanticValue.properties();
        for (String field : fields) {
            SemanticValue value = SemanticFields.get(state, field);
            if (value != null) result = SemanticFields.with(result, field, value);
        }
        return result;
    }
    private static AppearanceMesh powder(PreviewPart.EntityMark entity, int maximumFaces) {
        if (maximumFaces < 6) throw new VanillaBlockAppearance.BudgetUnavailable("火药桶模型需要6面，当前共享面预算不足");
        try {
            net.minecraft.item.ItemStack item = GregTechEntityContent.powderItem();
            Block block = Block.getBlockFromItem(item.getItem());
            int metadata = item.getItemDamage();
            if (block == null) throw new VanillaBlockAppearance.Unavailable("GT火药桶实体的块材质当前不可用");
            int fuse = SemanticFields.integer(entity.state, "fuse", Integer.MIN_VALUE);
            if (fuse < -128 || fuse > 127) throw new VanillaBlockAppearance.Unavailable("火药桶缺少正式BYTE引信");
            float progress = Math.max(0, Math.min(1, 1 - (fuse + 1) / 10F));
            float squared = progress * progress, scale = 1 + squared * squared * .3F;
            AppearanceMesh.Builder output = AppearanceMesh.builder();
            for (int side = 0; side < 6; side++) {
                IIcon icon = block.getIcon(side, metadata);
                if (icon == null) throw new VanillaBlockAppearance.Unavailable("GT火药桶图集缺少侧面：" + side);
                float shade = VanillaGhostGeometry.shade(side);
                VanillaGhostGeometry.boundedFace(output, side, icon, 0, 0, 0,
                    -scale / 2, -scale / 2, -scale / 2, scale / 2, scale / 2, scale / 2, shade, shade, shade);
            }
            return output.build();
        } catch (IOException gap) { throw new VanillaBlockAppearance.Unavailable(gap.getMessage()); }
    }
    private static AppearanceMesh drone(PreviewPart.EntityMark entity, int maximumFaces) {
        int level = SemanticFields.integer(entity.state, "level", 0);
        if (level <= 0 || level > 4) throw new VanillaBlockAppearance.Unavailable("当前GT资源包没有该Drone等级的模型纹理：" + level);
        SemanticValue frame = SemanticFields.get(entity.state, "model_frame"), tick = SemanticFields.get(entity.state, "appearance_tick");
        if (frame == null || tick == null || tick.type != SemanticValue.Type.LONG) throw new VanillaBlockAppearance.Unavailable("Drone缺少来源模型姿态或外观采样tick");
        IIcon icon;
        try { icon = VanillaGhostTextures.icon(ROOT + "drone" + level + ".png"); }
        catch (IllegalArgumentException | IllegalStateException gap) { throw new VanillaBlockAppearance.Unavailable(gap.getMessage()); }
        ObjModel body = ObjModelResources.snapshot(ROOT + "drone.obj"), blade = ObjModelResources.snapshot(ROOT + "drone_blade.obj");
        long faces = body.faceCount() + 4L * blade.faceCount();
        if (faces > maximumFaces) throw new VanillaBlockAppearance.BudgetUnavailable("Drone当前资源包需要" + faces + "面，超过当前共享面预算" + maximumFaces);
        AppearanceMesh.Builder output = AppearanceMesh.builder();
        double time = tick.bits(), bob = Math.sin(time * .1) * .15, angle = time * 80 % 360;
        append(output, body, icon, frame, 0, bob, 0, 0);
        double offset = .845;
        append(output, blade, icon, frame, -offset, bob + 1.265, -offset, angle);
        append(output, blade, icon, frame, -offset, bob + 1.265, offset, -angle);
        append(output, blade, icon, frame, offset, bob + 1.265, -offset, -angle);
        append(output, blade, icon, frame, offset, bob + 1.265, offset, angle);
        return output.build();
    }
    private static void append(AppearanceMesh.Builder output, ObjModel model, IIcon icon, SemanticValue frame,
        double x, double y, double z, double angle) {
        double cosine = Math.cos(Math.toRadians(angle)), sine = Math.sin(Math.toRadians(angle));
        for (int face = 0; face < model.faceCount(); face++) for (int corner = 0; corner < 4; corner++) {
            int vertex = Math.min(corner, model.vertices(face) - 1);
            double vx = model.coordinate(face, vertex, 0), vy = model.coordinate(face, vertex, 1), vz = model.coordinate(face, vertex, 2);
            double[] point;
            try { point = EntityPose.vertex(frame, (x + cosine * vx + sine * vz) * .3, (y + vy) * .3, (z - sine * vx + cosine * vz) * .3); }
            catch (IOException invalid) { throw new VanillaBlockAppearance.Unavailable("Drone来源模型frame无效：" + invalid.getMessage()); }
            float u = model.texture(face, vertex, 0), v = model.texture(face, vertex, 1);
            if (u < -0.00001F || u > 1.00001F || v < -0.00001F || v > 1.00001F)
                throw new VanillaBlockAppearance.Unavailable("Drone资源包UV超出整图atlas可表达范围");
            output.vertex((float) point[0], (float) point[1], (float) point[2],
                icon.getInterpolatedU(Math.max(0, Math.min(1, u)) * 16), icon.getInterpolatedV((1 - Math.max(0, Math.min(1, v))) * 16), 1, 1, 1, 1);
        }
    }
}
