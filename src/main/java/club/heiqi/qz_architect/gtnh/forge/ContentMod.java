package club.heiqi.qz_architect.gtnh.forge;

import java.util.Arrays;
import java.util.List;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModContainer;

/** 按各内容模组的实际发行版选择已核对的编码。方块、物品和原生方法仍由各适配器分别核实。 */
public enum ContentMod {
    // 早期 GT 缺少独立矿石、部分实体与机器接口，只加载普通方块的注册表及其外观。
    GREG_TECH_BLOCKS_ONLY("gregtech", "5.09.45.163", "5.09.45.168", "5.09.50.72", "5.09.50.103", "5.09.50.111",
        "5.09.50.114", "5.09.50.118", "5.09.50.119", "5.09.51.470", "5.09.51.476", "5.09.51.481", "5.09.51.482"),
    // 独立矿石先于机器接口稳定。这两版仍按 OrePrefixes 选图标。
    GREG_TECH_BLOCKS_AND_ORES("gregtech", "5.09.52.594", "5.09.54.20"),
    GREG_TECH("gregtech", "5.09.54.133", "5.09.54.183", "5.09.54.205", "5.09.54.265", "5.09.54.275", "5.09.54.277", "5.09.54.279"),
    ENDER_IO("EnderIO", "2.7.4", "2.7.6", "2.8.22", "2.8.24", "2.9.26", "2.9.27", "2.9.28", "2.10.30", "2.10.32",
        "2.10.44", "2.10.46", "2.10.48", "2.10.51", "2.10.55", "2.10.56"),
    ET_FUTURUM("etfuturum", "2.6.2.25-GTNH", "2.6.40-GTNH", "2.6.48-GTNH", "2.6.58-GTNH", "2.6.59-GTNH",
        "2.6.60-GTNH", "2.6.65-GTNH", "2.6.66-GTNH", "2.6.68-GTNH"),
    RAILCRAFT("Railcraft", "9.15.8", "9.15.15", "9.15.16", "9.15.17", "9.16.33", "9.17.26",
        "9.17.29", "9.17.31", "9.17.36", "9.17.37", "9.17.39"),
    BOTANIA("Botania", "1.10.12-GTNH", "1.10.13-GTNH", "1.11.5-GTNH", "1.11.6-GTNH", "1.11.7-GTNH",
        "1.12.26-GTNH", "1.12.27-GTNH", "1.12.28-GTNH", "1.13.25-GTNH", "1.13.26-GTNH",
        "1.13.34-GTNH", "1.13.36-GTNH", "1.13.37-GTNH", "1.13.42-GTNH", "1.13.44-GTNH", "1.13.46-GTNH");

    private final String id;
    private final List<String> versions;

    ContentMod(String id, String... versions) {
        this.id = id;
        this.versions = Arrays.asList(versions);
    }

    /** 捕获解释可能在后台执行，只比对随来源冻结的版本。 */
    public boolean supports(String version) {
        return versions.contains(version);
    }

    /** 通常以 FML 注册版本为准，保留各模组的发行后缀。 */
    public String installedVersion() {
        ModContainer mod = Loader.instance().getIndexedModList().get(id);
        if (mod == null || !Loader.isModLoaded(id)) return null;
        String version = mod.getVersion();
        // 早期 GT 的 @Mod 只写 MC1710，发行号保存在 mcmod.info。
        // 仅普通方块用 FML 显示版本核对已有清单，不能凭占位值启用机器和矿石。
        if (this == GREG_TECH_BLOCKS_ONLY && "MC1710".equals(version)) {
            return mod.getDisplayVersion();
        }
        return version;
    }

    public boolean supportedHost() {
        return supports(installedVersion());
    }

    public static boolean gregTechBlocks() {
        return gregTechOres() || GREG_TECH_BLOCKS_ONLY.supportedHost();
    }

    public static boolean gregTechOres() {
        return gregTechOres(GREG_TECH.installedVersion());
    }

    public static boolean gregTechOres(String version) {
        return GREG_TECH.supports(version) || GREG_TECH_BLOCKS_AND_ORES.supports(version);
    }

    public static boolean legacyOreTextures() {
        return GREG_TECH_BLOCKS_AND_ORES.supportedHost();
    }

    public static boolean oreGlow() {
        String version = GREG_TECH.installedVersion();
        return gregTechOres(version) && !"5.09.52.594".equals(version);
    }

    public static boolean fixedMeOutputRefresh() {
        String version = GREG_TECH.installedVersion();
        return "5.09.54.133".equals(version) || "5.09.54.183".equals(version);
    }
}
