package club.heiqi.qz_architect.gtnh.client.appearance;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** 方块资源与机器资源共用原生 atlas 生命周期；兼容既有发布入口。 */
@SideOnly(Side.CLIENT)
public final class GregTechBlockResources {
    private GregTechBlockResources() {}
    public static void install() { GregTechAtlasResources.install(); }
    public static void publish() { GregTechAtlasResources.publish(); }
    public static long revision() { return GregTechAtlasResources.token().revision; }
}
