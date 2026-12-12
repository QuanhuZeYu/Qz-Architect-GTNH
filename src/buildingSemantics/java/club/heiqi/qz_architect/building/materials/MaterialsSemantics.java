package club.heiqi.qz_architect.building.materials;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import club.heiqi.qz_architect.building.material.DecorativeFamily;

/** 花色名称标识成品，注册表是否启用由宿主判定。 */
public final class MaterialsSemantics {
    static final DecorativeFamily NATURA = family("Natura:planks",
        "eucalyptus", "sakura", "ghostwood", "redwood", "bloodwood", "hopseed", "maple",
        "silverbell", "purpleheart", "tiger", "willow", "darkwood", "fusewood");
    static final DecorativeFamily BIOMES = family("BiomesOPlenty:planks",
        "sacred_oak", "cherry", "dark", "fir", "ethereal", "magic", "mangrove", "palm",
        "redwood", "willow", "bamboo_thatching", "pine", "hell_bark", "jacaranda", "mahogany");
    static final DecorativeFamily BRICK = bricks("TConstruct:decoration.multibrick");
    static final DecorativeFamily FANCY = bricks("TConstruct:decoration.multibrickfancy");
    static final DecorativeFamily METAL = family("TConstruct:decoration.multibrickmetal",
        "alumite", "ardite", "cobalt", "manyullyn",
        "fancy_alumite", "fancy_ardite", "fancy_cobalt", "fancy_manyullyn");
    public static final DecorativeFamily ELEVATOR = family("OpenBlocks:elevator",
        "white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
        "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black");

    public static final List<DecorativeFamily> FAMILIES = Collections.unmodifiableList(
        Arrays.asList(NATURA, BIOMES, BRICK, FANCY, METAL, ELEVATOR));

    private MaterialsSemantics() {}

    private static DecorativeFamily bricks(String identity) {
        // 只声明基础整砖，排除后续的红石、黏液等特殊款式。
        return family(identity, "obsidian", "sandstone", "netherrack", "refined_stone",
            "iron", "gold", "lapis", "diamond");
    }

    private static DecorativeFamily family(String identity, String... names) {
        List<String> variants = new ArrayList<>();
        for (String name : names) {
            variants.add(identity + "/" + name);
        }
        return new DecorativeFamily(identity, "qz:building_materials", variants);
    }

    public static void install() {
        for (DecorativeFamily family : FAMILIES) {
            family.install();
        }
    }
}
