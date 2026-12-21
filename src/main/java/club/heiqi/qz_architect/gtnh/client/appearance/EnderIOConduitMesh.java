package club.heiqi.qz_architect.gtnh.client.appearance;

import static club.heiqi.qz_architect.gtnh.client.appearance.EnderIOAppearance.box;
import static club.heiqi.qz_architect.gtnh.client.appearance.EnderIOAppearance.icon;
import static club.heiqi.qz_architect.gtnh.client.appearance.EnderIOAppearance.name;

import java.util.Map;

import net.minecraft.util.IIcon;
import net.minecraftforge.common.util.ForgeDirection;

import com.enderio.core.common.util.DyeColor;

import club.heiqi.qz_architect.client.PreviewPart;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance.Unavailable;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.enderio.conduit.ConduitSemantics;

/** 关系决定出臂，端口配置决定颜色。裁层和缺邻格都不应把手动断开的同类管重新画通。 */
final class EnderIOConduitMesh {
    // EnderCore 0.4.x 没有公开的 VALUES，预览只在类装载时取一次原生染料表。
    private static final DyeColor[] DYES = DyeColor.values();
    private static final String[] FLUID = { "", "Advanced", "Ender", "CrystallineEnder",
        "CrystallinePinkSlimeEnder", "MelodicEnder", "StellarEnder", "PrismaticNaquadahEnder", "FluxedEnder",
        "TranscendentEnder", "CosmicEnder" };
    private static final String[] POWER = { "", "Enhanced", "Ender" };
    private static final String[] ENDERGY = { "Crude", "Iron", "Aluminum", "Gold", "Copper", "Silver", "Electrum",
        "EnergeticSilver", "Crystalline", "CrystallinePinkSlime", "Melodic", "Stellar" };

    private EnderIOConduitMesh() {}

    static void draw(AppearanceMesh.Builder out, PreviewPart part, PreviewPart.Cell cell, SemanticValue state) {
        Map<String, SemanticValue> pipes = SemanticFields.get(state, "conduits").propertyValues();
        SemanticValue links = SemanticFields.get(SemanticFields.get(state, "relations"), "conduits");
        boolean bundle = pipes.size() > 1;
        IIcon joint = icon("enderIO:conduitConnector");
        if (bundle) {
            box(out, joint, 0xFFFFFF, 4, 4, 4, 12, 12, 12);
        }
        for (Map.Entry<String, SemanticValue> entry : pipes.entrySet()) {
            String type = entry.getKey();
            SemanticValue pipe = entry.getValue();
            IIcon skin = texture(type, pipe);
            if (!bundle) {
                box(out, skin, 0xFFFFFF, 6, 6, 6, 10, 10, 10);
            }
            SemanticValue faces = SemanticFields.get(pipe, "faces");
            SemanticValue ends = SemanticFields.get(links, type);
            for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
                String link = SemanticFields.text(ends, name(side));
                SemanticValue face = SemanticFields.get(faces, name(side));
                if (link == null || "none".equals(link) || "disabled".equals(SemanticFields.text(face, "mode"))) {
                    continue;
                }
                boolean external = "external".equals(link);
                boolean split = bundle || !external && multiple(part, cell, side);
                int lane = split ? lane(type) : 4;
                if (split && !bundle) {
                    arm(out, joint, side, 4, 6, 10, 3.75, 0xFFFFFF);
                }
                arm(out, skin, side, lane, bundle ? 12 : 10, external ? 15 : 16, split ? 1 : 1.5, 0xFFFFFF);
                if (external) {
                    port(out, side, lane, face);
                }
            }
        }
    }

    private static boolean multiple(PreviewPart part, PreviewPart.Cell cell, ForgeDirection side) {
        Interpretation next = part.contentStates.get(new PreviewPart.Key(cell.x + side.offsetX,
            cell.y + side.offsetY, cell.z + side.offsetZ));
        if (next == null || !ConduitSemantics.IDENTITY.equals(next.identity)) {
            return false;
        }
        SemanticValue pipes = SemanticFields.get(next.state, "conduits");
        return pipes != null && pipes.type == SemanticValue.Type.PROPERTIES && pipes.propertyValues().size() > 1;
    }

    private static void port(AppearanceMesh.Builder out, ForgeDirection side, int lane, SemanticValue face) {
        IIcon cap = icon("enderIO:conduitConnectorExternal");
        String mode = SemanticFields.text(face, "mode");
        int signal = SemanticFields.integer(face, "signal_color", -1);
        int input = SemanticFields.integer(face, "input_color", signal);
        int output = SemanticFields.integer(face, "output_color", signal);
        int inner = "output".equals(mode) ? output : input;
        int outer = "input".equals(mode) ? input : output;
        arm(out, cap, side, lane, 14.5, 15.25, 1.24, color(inner));
        arm(out, cap, side, lane, 15.25, 16, 1.24, color(outer));
    }

    private static int color(int dye) {
        return dye < 0 ? 0xFFFFFF : DYES[dye].getColor();
    }

    /** 相对两面使用同一横截面坐标系，邻格增减其他管种不改变已有管的接点。 */
    private static void arm(AppearanceMesh.Builder out, IIcon icon, ForgeDirection side, int lane,
        double from, double to, double radius, int rgb) {
        double u = 8 + (lane % 3 - 1) * 2.5;
        double v = 8 + (lane / 3 - 1) * 2.5;
        boolean reverse = side.offsetX + side.offsetY + side.offsetZ < 0;
        double lo = reverse ? 16 - to : from;
        double hi = reverse ? 16 - from : to;
        if (side.offsetY != 0) {
            box(out, icon, rgb, u - radius, lo, v - radius, u + radius, hi, v + radius);
        } else if (side.offsetX != 0) {
            box(out, icon, rgb, lo, v - radius, u - radius, hi, v + radius, u + radius);
        } else {
            box(out, icon, rgb, u - radius, v - radius, lo, u + radius, v + radius, hi);
        }
    }

    private static int lane(String type) {
        switch (type) {
            case "item": return 0;
            case "fluid": return 2;
            case "power": return 4;
            case "redstone": return 6;
            case "me": return 8;
            case "oc": return 1;
            case "gas": return 7;
            default: throw new Unavailable("Ender IO 缺少管束位置：" + type);
        }
    }

    private static IIcon texture(String type, SemanticValue pipe) {
        int tier = SemanticFields.integer(pipe, "damage", 0);
        switch (type) {
            case "item": return icon("itemConduit");
            case "fluid": return icon("liquidConduit" + FLUID[tier]);
            case "power":
                boolean endergy = "EnderIO:itemPowerConduitEndergy".equals(SemanticFields.text(pipe, "item"));
                return icon("powerConduit" + (endergy ? ENDERGY : POWER)[tier]);
            case "redstone": return icon(tier == 2 ? "redstoneInsulatedConduit" : "redstoneConduit");
            case "me": return icon(tier == 1 ? "meConduitDense" : "meConduit");
            case "oc": return icon("ocConduit");
            case "gas": return icon("gasConduit");
            default: throw new Unavailable("Ender IO 缺少管束纹理：" + type);
        }
    }
}
