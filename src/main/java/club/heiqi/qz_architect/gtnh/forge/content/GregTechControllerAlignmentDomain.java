package club.heiqi.qz_architect.gtnh.forge.content;

import net.minecraftforge.common.util.ForgeDirection;

/** 固定型号的原生输入域和规范写域；物理姿态语义由AlignmentProfile/StructureLib共同解释。 */
final class GregTechControllerAlignmentDomain {
    private enum Kind { NON_VERTICAL, HORIZONTAL_ALL_FLIPS, HEAT_EXCHANGER, DEFAULT, HORIZONTAL, UP, TURBINE_LEGACY, TURBINE_MODERN, TURBINE_XL_UP }
    private final Kind kind;
    private GregTechControllerAlignmentDomain(Kind kind) { this.kind = kind; }
    static GregTechControllerAlignmentDomain of(Object prototype, boolean horizontalOnly) {
        GregTechStandardControllerType descriptor = GregTechStandardControllerType.find(prototype);
        Kind kind = descriptor == GregTechStandardControllerType.MOLECULAR_LEGACY
            || descriptor == GregTechStandardControllerType.GTPP_SOLAR_TOWER || descriptor == GregTechStandardControllerType.FLOTATION_CELL_LEGACY ? Kind.UP
            : horizontalOnly ? Kind.HORIZONTAL : Kind.DEFAULT;
        if (descriptor == GregTechStandardControllerType.BLACK_HOLE_COMPRESSOR) kind = Kind.NON_VERTICAL;
        if (descriptor == GregTechStandardControllerType.STEAM_WASHER || descriptor == GregTechStandardControllerType.EXOFOUNDRY) kind = Kind.HORIZONTAL_ALL_FLIPS;
        if (descriptor != null && descriptor.heatExchangerAlignment()) kind = Kind.HEAT_EXCHANGER;
        if (descriptor != null && descriptor.turbineFamily()) {
            switch (descriptor.family) {
                case LEGACY_TURBINE: kind = Kind.TURBINE_LEGACY; break;
                case MODERN_TURBINE: kind = Kind.TURBINE_MODERN; break;
                case MODERN_XL_TURBINE: kind = Kind.DEFAULT; break;
                case XL_TURBINE: kind = Kind.TURBINE_XL_UP; break;
                default: throw new IllegalStateException("涡轮族姿态声明缺失");
            }
        }
        return new GregTechControllerAlignmentDomain(kind);
    }
    static String initialOwner(GregTechStandardControllerType descriptor) {
        if (descriptor.heatExchangerAlignment() || descriptor == GregTechStandardControllerType.STEAM_WASHER
            || descriptor == GregTechStandardControllerType.FLOTATION_CELL_LEGACY || descriptor == GregTechStandardControllerType.BLACK_HOLE_COMPRESSOR) return descriptor.type;
        if (descriptor.airFilterFamily()) return descriptor.parent;
        if (descriptor.drillerFamily()) return GregTechDrillerFacts.BASE;
        if (descriptor.modernXLTurbineFamily()) return GregTechStandardControllerType.ENHANCED;
        if (descriptor.turbineFamily()) return descriptor.parent;
        return descriptor == GregTechStandardControllerType.MOLECULAR_LEGACY || descriptor == GregTechStandardControllerType.GTPP_SOLAR_TOWER
            || descriptor.horizontalAlignment()
            ? descriptor.type : GregTechStandardControllerType.ENHANCED;
    }
    boolean accepts(ForgeDirection forward, int rotation, int flip) {
        if (forward == null || forward.ordinal() >= 6 || rotation < 0 || rotation > 3 || flip < 0 || flip > 3) return false;
        switch (kind) {
            case UP:
            case TURBINE_XL_UP: return forward == ForgeDirection.UP;
            case TURBINE_LEGACY: return rotation == 0 && flip == 0;
            case TURBINE_MODERN: return flip == 0;
            case HEAT_EXCHANGER: return rotation != 2 && flip < 2;
            case NON_VERTICAL: return forward.ordinal() >= 2;
            case HORIZONTAL_ALL_FLIPS: return forward.ordinal() >= 2 && rotation == 0;
            case HORIZONTAL: return flip < 2 && forward.ordinal() >= 2 && rotation == 0;
            default: return flip < 2;
        }
    }
    /** StructureLib实算：UP的16编码只有8物理基底，flip0/1恰好唯一覆盖；保留其余合法来源别名。 */
    boolean canonicalWriter(int flip) { return kind != Kind.UP && kind != Kind.TURBINE_XL_UP && kind != Kind.NON_VERTICAL || flip < 2; }
    int nativeCount() {
        switch (kind) {
            case NON_VERTICAL: return 64;
            case UP: case TURBINE_XL_UP: return 16;
            case HORIZONTAL_ALL_FLIPS: return 16;
            case HEAT_EXCHANGER: return 36;
            case HORIZONTAL: return 8;
            case TURBINE_LEGACY: return 6;
            case TURBINE_MODERN: return 24;
            default: return 48;
        }
    }
    int physicalCount() {
        switch (kind) {
            case NON_VERTICAL: return 32;
            case HORIZONTAL_ALL_FLIPS: return 16;
            case HEAT_EXCHANGER: return 36;
            case DEFAULT: return 48;
            case TURBINE_LEGACY: return 6;
            case TURBINE_MODERN: return 24;
            default: return 8;
        }
    }
    static int key(int forward, int rotation, int flip) { return (forward * 4 + rotation) * 4 + flip; }
}
