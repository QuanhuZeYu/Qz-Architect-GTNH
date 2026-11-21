package club.heiqi.qz_architect.gtnh.forge.content;

import net.minecraftforge.common.util.ForgeDirection;

/** 固定型号的原生输入域和规范写域；物理姿态语义仍由AlignmentProfile/StructureLib共同解释。 */
final class GregTechControllerAlignmentDomain {
    private enum Kind { DEFAULT, HORIZONTAL, UP }
    private final Kind kind;
    private GregTechControllerAlignmentDomain(Kind kind) { this.kind = kind; }
    static GregTechControllerAlignmentDomain of(Object prototype, boolean horizontalOnly) {
        GregTechStandardControllerType descriptor = GregTechStandardControllerType.find(prototype);
        return new GregTechControllerAlignmentDomain(descriptor == GregTechStandardControllerType.MOLECULAR_LEGACY
            ? Kind.UP : horizontalOnly ? Kind.HORIZONTAL : Kind.DEFAULT);
    }
    static String initialOwner(GregTechStandardControllerType descriptor) {
        return descriptor == GregTechStandardControllerType.MOLECULAR_LEGACY || descriptor.horizontalAlignment()
            ? descriptor.type : GregTechStandardControllerType.ENHANCED;
    }
    boolean accepts(ForgeDirection forward, int rotation, int flip) {
        if (forward == null || forward.ordinal() >= 6 || rotation < 0 || rotation > 3 || flip < 0 || flip > 3) return false;
        if (kind == Kind.UP) return forward == ForgeDirection.UP;
        return flip < 2 && (kind != Kind.HORIZONTAL || forward.ordinal() >= 2 && rotation == 0);
    }
    /** Legacy接受垂直翻转别名；每个物理基底仅以合法flip0/1作为writer，不改输入含义。 */
    boolean canonicalWriter(int flip) { return kind != Kind.UP || flip < 2; }
    int nativeCount() { return kind == Kind.UP ? 16 : kind == Kind.HORIZONTAL ? 8 : 48; }
    int physicalCount() { return kind == Kind.DEFAULT ? 48 : 8; }
    static int key(int forward, int rotation, int flip) { return (forward * 4 + rotation) * 4 + flip; }
}
