package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverState;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechCoverContent;

/** 盖板只消费现有机器材质解释和自有mesh；原生ITexture只提供数据，不调用其绘制回调。 */
@SideOnly(Side.CLIENT)
public final class GregTechCoverAppearance {
    private GregTechCoverAppearance() {}
    /** 当前一次模型编译内使用；禁止跨MachineResources.revision留存图标和UV。 */
    public static final class Prepared {
        private final List<List<GregTechMachineTextures.Layer>> layers;
        private final boolean[] occupied;
        private final boolean pipe;
        private final int faceCount;
        private final long resourceRevision;
        private Prepared(List<List<GregTechMachineTextures.Layer>> layers, boolean[] occupied, boolean pipe, int faceCount, long revision) {
            this.layers = Collections.unmodifiableList(new ArrayList<>(layers)); this.occupied = occupied.clone();
            this.pipe = pipe; this.faceCount = faceCount; this.resourceRevision = revision;
        }
        public int faceCount() { return faceCount; }
        /** 265机器追加侧层；管道盖板完整替换该worldSide的外表面。 */
        public boolean replacesSide(int worldSide) { return pipe && occupied[worldSide]; }
        public void append(AppearanceMesh.Builder output, int worldSide) {
            if (resourceRevision != GregTechMachineResources.revision()) throw new VanillaBlockAppearance.Unavailable("盖板图集版本已变化，等待当前资源重新编译");
            for (GregTechMachineTextures.Layer layer : layers.get(worldSide)) layer.append(output, worldSide);
        }
    }
    /** 主体先准备自身面层；把真实剩余maximumFaces传入，准入完成后才创建Builder。 */
    public static Prepared prepare(SemanticValue state, boolean pipe, GregTechCoverContent.Snapshot snapshot, int maximumFaces) {
        long resourceRevision = GregTechMachineResources.revision();
        List<List<GregTechMachineTextures.Layer>> layers = new ArrayList<>(6);
        for (int side = 0; side < 6; side++) layers.add(Collections.emptyList());
        boolean[] occupied = new boolean[6];
        int count = 0;
        try {
            SemanticValue covers = GregTechCoverContent.covers(state, snapshot);
            if (covers != null) for (Map.Entry<String, SemanticValue> side : covers.propertyValues().entrySet()) {
                int worldSide = GregTechCoverState.SIDES.indexOf(side.getKey());
                club.heiqi.qz_architect.gtnh.forge.content.GregTechFacadeCoverBinding.Resolved facade =
                    GregTechCoverContent.facadeTarget(side.getValue(), snapshot);
                List<GregTechMachineTextures.Layer> face;
                if (facade != null) face = GregTechFacadeCoverAppearance.layers(facade.block, facade.metadata, worldSide);
                else {
                    Object texture = GregTechCoverContent.texture(side.getValue(), pipe, snapshot);
                    if (texture == null) throw new VanillaBlockAppearance.Unavailable("盖板注册缺少当前侧面纹理");
                    face = GregTechMachineTextures.layers(new Object[] { texture }, worldSide);
                }
                layers.set(worldSide, face); occupied[worldSide] = true;
                count = Math.addExact(count, face.size());
                if (count > maximumFaces) throw new VanillaBlockAppearance.BudgetUnavailable("盖板外观超过当前共享剩余面预算");
            }
        } catch (IOException gap) { throw new VanillaBlockAppearance.Unavailable(gap.getMessage()); }
        if (resourceRevision != GregTechMachineResources.revision()) throw new VanillaBlockAppearance.Unavailable("盖板材质准备期间资源版本变化");
        return new Prepared(layers, occupied, pipe, count, resourceRevision);
    }
    /** 仅需独立附件mesh的消费者使用；机器主体可直接按侧调用Prepared.append，避免复制网格。 */
    public static AppearanceMesh compile(SemanticValue state, boolean pipe, GregTechCoverContent.Snapshot snapshot, int maximumFaces) {
        Prepared prepared = prepare(state, pipe, snapshot, maximumFaces);
        AppearanceMesh.Builder output = AppearanceMesh.builder();
        for (int side = 0; side < 6; side++) prepared.append(output, side);
        return output.build();
    }
}
