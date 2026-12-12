package club.heiqi.qz_architect.building.chisel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import club.heiqi.qz_architect.building.material.DecorativeFamily;

/** 整格雕饰成品。花色名按族限定，避免同名图案在材料清单中合并。 */
public final class ChiselMaterials {
    public static final List<DecorativeFamily> FAMILIES = families();

    private ChiselMaterials() {}

    public static void install() {
        for (DecorativeFamily family : FAMILIES) {
            family.install();
        }
    }

    // 声明顺序用于与宿主对照；空槽、排序权重及物品编号均不进入蓝图。
    private static List<DecorativeFamily> families() {
        List<DecorativeFamily> families = new ArrayList<>();
        add(families, "marble",
            "raw", "brick", "classic_panel", "ornate_panel", "panel", "block", "dark_creeper", "light_creeper",
            "carved", "radial", "dented", "large_dent", "tiles", "arranged_tiles", "fancy_tiles", "blocks");
        add(families, "limestone",
            "raw", "small_tiles", "french_tiles", "alternate_french_tiles", "creeper_tiles", "small_bricks",
            "damaged_tiles", "smooth", "ornate_panel", "engraved_panel", "creeper_panel", "dented",
            "embossed_panel", "large_tiles", "light_panel", "dark_panel");
        add(families, "marble_pillar",
            "pillar", "original", "simple", "convex", "rough", "greek_ornate", "greek", "greek_plain",
            "plain_ornate", "plain_greek", "plain", "wide_ornate", "wide_greek", "wide_plain", "carved_cap",
            "ornamental_cap");
        add(families, "glass",
            "bubble", "chinese", "japanese", "dungeon", "light", "borderless", "ornate_steel", "screen", "shale",
            "steel_frame", "stone_frame", "streak", "thick_grid", "thin_grid", "iron_fence");
        add(families, "glass2", "leaded", "modern");
        add(families, "factoryblock",
            "dotted", "rusty", "heavily_rusted", "lightly_rusted", "wireframe", "purple_wireframe",
            "yellow_hazard", "orange_hazard", "circuit", "metal_box", "gold_circuit", "gold_plating",
            "construction", "vented_wall", "rusted_plates", "column");
        add(families, "factoryblock2", "neon_blue", "vertical_vent", "blue_circuit", "blue_wireframe");
        // 左右箭头是两个不同成品，不是同一个方块的放置朝向。
        add(families, "laboratoryblock",
            "wall_panel", "dotted_panel", "enamel_wall", "roundel", "vents", "large_tile", "small_tiles",
            "floor", "checkerboard", "clear_panel", "fuzzy_panel", "large_steel", "small_steel", "console_right",
            "console_left", "information_console");
        add(families, "technical",
            "scaffold", "caution_tape", "relic", "large_pipe", "fast_fan", "small_pipes", "idle_fan", "vent",
            "glowing_vent", "insulation", "gears", "cables", "rusty_panel", "grate", "broken_fan", "rusty_grate");
        add(families, "technical2", "open_scaffold", "fast_fan", "idle_fan", "broken_fan");
        add(families, "technical3", "large_fan", "large_hex_plating");
        add(families, "sheetmetal",
            "wall", "siding", "panel", "plate", "tread", "rusty_wall", "rusty_siding", "rusty_panel",
            "rusty_plate", "rusty_tread");
        add(families, "tyrian",
            "armor", "bleak", "purple", "faded", "rusted", "elaborate", "seamed", "platform", "tiled",
            "diagonal", "dented", "blue", "black", "black_tiles", "opening", "shiny");
        add(families, "stonebricksmooth",
            "neutral", "felsic", "mafic", "mixed", "small_bricks", "wide_bricks", "small_disordered_bricks",
            "disordered_bricks", "disordered_panels", "fancy_bricks", "ornate_tiles", "large_ornate_tiles",
            "panel", "sunken_panel", "ornate_panel", "poison");
        add(families, "brickCustom",
            "large", "mortarless", "varied", "mortar", "aged", "yellow", "tile", "panel", "brown", "modern",
            "white", "black", "sooty", "mossy", "neutral");
        add(families, "brickCustom2", "left_border", "right_border");
        add(families, "sandstone",
            "glyphs", "cobbled", "creeper", "faded", "pillar", "cap", "small_pillar", "base", "smooth",
            "smooth_cap", "small_smooth_pillar", "smooth_base", "block", "small_blocks", "mosaic",
            "stacked_tiles");
        add(families, "sandstone2", "bricks", "flat");
        add(families, "obsidian",
            "large_pillar", "pillar", "chiseled", "shiny_panel", "panel", "chunks", "growth", "crystal", "map",
            "region_map", "bright_panel", "blocks", "tiles", "greek", "crate");
        add(families, "nether_brick",
            "blue", "spattered", "guts", "dark_guts", "small_guts", "lava_blue", "brown", "obsidian", "stone",
            "meat", "red_meat", "small_meat", "small_red_meat", "red", "small_red");
        add(families, "end_Stone",
            "bricks", "disordered_bricks", "checkered_tiles", "circuit", "fancy_bricks", "pillar", "etched",
            "prismatic", "chunk", "framed_chunk", "arcane", "framed", "ornate", "large_tile");
        add(families, "purpur",
            "tiles", "pillar", "shulker", "small_tiles", "broken_tiles", "prismatic", "rough_bricks", "cracked",
            "arcane", "large_tile", "ornate");
        add(families, "voidstone",
            "raw", "large_tiles", "smooth", "skull", "rune", "metal_border", "eye", "beveled");
        add(families, "alabaster",
            "calcite", "chartreuse", "lavender", "lilac", "mauve", "french_grey", "peach", "periwinkle",
            "sage_green", "sky_blue", "cream");
        add(families, "brutalism",
            "cement", "bricks", "leafy", "flowering", "window", "weathered", "weathered_bricks", "reinforced",
            "rimmed", "lightly_weathered");
        add(families, "porcelain",
            "plain", "cracked", "kintsugi", "blue_tiles", "red_tiles", "blue_fish", "blue_flower", "red_dragon",
            "red_pillar", "red_blue_tiles", "kintsugi_tiles", "polished", "ivory");

        String[] cobblestone = {
            "aligned_bricks", "detailed_bricks", "small_bricks", "large_tiles", "small_tiles", "french_tiles",
            "alternate_french_tiles", "creeper_tiles", "damaged_tiles", "huge_tiles", "creeper_panel", "dented",
            "panel", "light_panel", "dark_panel"
        };
        add(families, "cobblestone", cobblestone);
        add(families, "mossy_cobblestone", cobblestone);

        String[] fantasyblock = {
            "brick", "faded_brick", "worn_brick", "damaged_bricks", "decoration", "decorated_block", "pillar",
            "decorated_pillar", "gold_snake", "gold_noise", "gold_engraving", "gold_chain", "plate", "block",
            "disordered_bricks", "worn_disordered_bricks"
        };
        add(families, "fantasyblock", fantasyblock);
        add(families, "fantasyblock2", fantasyblock);

        stone(families, "andesite", "weathered");
        stone(families, "diorite", "biotite", "hornblende");
        stone(families, "granite", "mineral_sand");
        stainedGlass(families);
        return Collections.unmodifiableList(families);
    }

    private static void stone(List<DecorativeFamily> families, String name, String... minerals) {
        List<String> patterns = new ArrayList<>();
        Collections.addAll(patterns,
            "raw", "polished", "pillar", "bricks", "ornate", "prismatic", "small_tiles", "cobbled", "mossy",
            "modern", "polished_modern");
        Collections.addAll(patterns, minerals);
        add(families, name, patterns.toArray(new String[0]));
    }

    private static void stainedGlass(List<DecorativeFamily> families) {
        String[] colors = {
            "white", "orange", "magenta", "lightblue", "yellow", "lime", "pink", "gray", "lightgray", "cyan",
            "purple", "blue", "brown", "green", "red", "black"
        };
        // 常规彩玻按首色命名，每组四色、每色四种花纹；林业风格单独按颜色分。
        for (int start = 0; start < colors.length; start += 4) {
            List<String> patterns = new ArrayList<>();
            for (int index = start; index < start + 4; index++) {
                String color = colors[index];
                Collections.addAll(patterns, color + "_bubble", color + "_panel",
                    color + "_fancy_panel", color + "_borderless");
            }
            add(families, "stained_glass_" + colors[start], patterns.toArray(new String[0]));
        }
        add(families, "stained_glass_forestry", colors);
    }

    private static void add(List<DecorativeFamily> families, String name, String... patterns) {
        String identity = "chisel:" + name;
        List<String> variants = new ArrayList<>();
        for (String pattern : patterns) {
            variants.add(identity + "." + pattern);
        }
        families.add(new DecorativeFamily(identity, "qz:chisel-decorative", variants));
    }
}
