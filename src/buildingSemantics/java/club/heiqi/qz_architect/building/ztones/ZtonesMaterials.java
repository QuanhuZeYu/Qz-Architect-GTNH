package club.heiqi.qz_architect.building.ztones;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import club.heiqi.qz_architect.building.material.DecorativeFamily;

/** ChiselTones 只扩充凿刻配方，成品与现场仍属于原 Ztones 系列。 */
public final class ZtonesMaterials {
    private static final String PROVIDER = "qz:ztones";
    public static final List<DecorativeFamily> FAMILIES = families();

    private ZtonesMaterials() {}

    private static List<DecorativeFamily> families() {
        List<DecorativeFamily> all = new ArrayList<>();
        for (String name : new String[] {
            "agon", "azur", "bitt", "cray", "fort", "iszm", "jelt", "korp", "kryp",
            "lair", "lave", "mint", "myst", "reds", "reed", "roen", "sols", "sync",
            "tank", "test", "vect", "vena", "zane", "zech", "zest", "zeta", "zion",
            "zkul", "zoea", "zome", "zone", "zorg", "ztyl", "zyth"
        }) {
            all.add(series(name, name + "Block"));
        }
        all.add(series("glaxx", "glaxx"));
        for (String name : new String[] { "stoneTile", "auroraBlock", "cleanDirt" }) {
            String identity = "Ztones:" + name;
            all.add(new DecorativeFamily(identity, PROVIDER, Collections.singletonList(identity)));
        }
        for (String name : new String[] { "lampf", "lampb", "lampt" }) {
            all.add(DecorativeFamily.panel("Ztones:" + name, PROVIDER));
        }
        return Collections.unmodifiableList(all);
    }

    private static DecorativeFamily series(String name, String block) {
        List<String> variants = new ArrayList<>();
        // 花色编号是原系列的款式名，玻璃与石材各有独立的同名编号。
        for (int design = 0; design < 16; design++) {
            variants.add("Ztones:" + name + "/" + design);
        }
        return new DecorativeFamily("Ztones:tile." + block, PROVIDER, variants);
    }

    public static void install() {
        for (DecorativeFamily family : FAMILIES) {
            family.install();
        }
    }
}
