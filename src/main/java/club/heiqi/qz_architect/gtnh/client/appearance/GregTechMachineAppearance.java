package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.IntFunction;

import net.minecraft.block.Block;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEBasicMachine;
import gregtech.api.render.ISBRWorldContext;
import club.heiqi.qz_architect.client.PreviewPart;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.AppearanceTransforms;
import club.heiqi.qz_architect.client.appearance.BlockAccess;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/**
 * MIT；GTNH2.9.0/GT5.09.54.265的BasicMachine与已声明InputBus共用标准cube网格。
 * 只读取同一ForgeBlockContent快照的Definition原型；标准cube来自公共渲染定义，未知覆写逐项拒绝。
 * 客户端外部覆盖层与资源包CTM的范围由problem公开报告，主控覆盖统计须合并该结果。
 */
@SideOnly(Side.CLIENT)
public final class GregTechMachineAppearance {
    private static final String PROVIDER = "qz:gregtech-machine";
    private static final String BASIC = "gregtech.api.metatileentity.implementations.MTEBasicMachine";
    private static final String COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    private static final String[] IDENTITIES = {GregTechContracts.BASIC_MACHINE, ForgeGregTechMachines.HOST,
        GregTechContracts.META_TILE, GregTechContracts.META_PIPE};
    private static final Map<ForgeBlockContent, Snapshot> SNAPSHOTS = new WeakHashMap<>();
    private static long resourceRevision = Long.MIN_VALUE;
    private static boolean transformsInstalled;
    private static final VanillaBlockAppearance.Renderer PIPE_RENDERER = GregTechPipeAppearance.renderer();

    private GregTechMachineAppearance() {}

    public static void install(VanillaBlockAppearance models) {
        GregTechMachineResources.install();
        VanillaBlockAppearance.Renderer renderer = new VanillaBlockAppearance.Renderer() {
            public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain) {
                return pipe(part, cell) ? PIPE_RENDERER.compile(part, cell, terrain)
                    : GregTechMachineAppearance.compile(part, cell, terrain, Integer.MAX_VALUE);
            }
            public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain, int maximumFaces) {
                return pipe(part, cell) ? PIPE_RENDERER.compile(part, cell, terrain, maximumFaces)
                    : GregTechMachineAppearance.compile(part, cell, terrain, maximumFaces);
            }
            public String problem(PreviewPart part, PreviewPart.Cell cell) {
                return pipe(part, cell) ? PIPE_RENDERER.problem(part, cell) : GregTechMachineAppearance.problem(part, cell);
            }
        };
        for (String identity : IDENTITIES) models.registry().register(identity, PROVIDER, null, renderer);
        installTransforms();
    }

    /** 内容族来自同一part的正式解释，连接及外观资格由对应提供者分别核对。 */
    private static boolean pipe(PreviewPart part, PreviewPart.Cell cell) {
        Interpretation value = part.contentStates.get(new PreviewPart.Key(cell.x, cell.y, cell.z));
        String family = value == null ? null : SemanticFields.text(value.state, "family");
        return "cable".equals(family) || "fluid_pipe".equals(family) || "item_pipe".equals(family);
    }

    private static synchronized void installTransforms() {
        if (transformsInstalled) return;
        for (String identity : IDENTITIES)
            AppearanceTransforms.registry().register(identity, PROVIDER, AppearanceTransforms.registry().find(identity) == null ? null : "qz:vanilla", GregTechMachineAppearance::transform);
        transformsInstalled = true;
    }

    private static AppearanceTransforms.Result transform(PreviewPart part, PreviewPart.Key key, ContentRecord record,
        SpatialTransform transform) {
        Interpretation before = part.contentStates.get(key);
        if (before == null) return new AppearanceTransforms.Result(record, null, "GT机器缺少共同正式内容状态");
        try {
            Interpretation after = part.semantics.transform(before, transform);
            return new AppearanceTransforms.Result(record, part.appearanceData.get(key),
                after.semanticComplete ? null : after.problem, after);
        } catch (IOException error) { throw new IllegalArgumentException("GT机器共同姿态变换失败", error); }
    }

    /**
     * 供覆盖报告消费；空网格或成功编译均不代表外部客户端覆盖层已被捕获。
     * 实际材质缺口优先返回，随后报告不属于机器自身状态的上下文差距。
     */
    public static String problem(PreviewPart part, PreviewPart.Cell cell) {
        try {
            Prepared prepared = prepare(part, cell);
            for (int side = 0; side < 6; side++) prepared.layers(side);
            GregTechCoverAppearance.prepare(prepared.state, false, prepared.host.coverTable(), Integer.MAX_VALUE);
            return GregTechMachineResources.contextProblem();
        } catch (VanillaBlockAppearance.Unavailable gap) { return gap.getMessage(); }
    }

    private static AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain, int maximumFaces) {
        Prepared prepared = prepare(part, cell);
        @SuppressWarnings("unchecked")
        List<GregTechMachineTextures.Layer>[] faces = (List<GregTechMachineTextures.Layer>[]) new List<?>[6];
        BlockAccess access = terrain ? new BlockAccess(part, true) : null;
        int x = terrain ? Math.toIntExact(cell.x) : 0, y = terrain ? Math.toIntExact(cell.y) : 0,
            z = terrain ? Math.toIntExact(cell.z) : 0;
        long count = 0;
        for (int side = 0; side < 6; side++) {
            // 先解释六侧材质：隐藏面上的未知材质也保留准确的整机能力缺口。
            List<GregTechMachineTextures.Layer> layers = prepared.layers(side);
            ForgeDirection direction = ForgeDirection.getOrientation(side);
            // BlockMachines继承Block的完整cube规则；直接读取邻格，避开共享Block的临时bounds。
            if (terrain && access.getBlock(x + direction.offsetX, y + direction.offsetY, z + direction.offsetZ).isOpaqueCube()) continue;
            faces[side] = layers;
            count += layers.size();
        }
        if (maximumFaces < 0 || count > maximumFaces)
            throw new VanillaBlockAppearance.BudgetUnavailable("GT机器真实材质层超过当前共享面预算；需要" + count + "面，可用" + maximumFaces + "面");
        // 附件只有六侧合计面数；隐藏侧保守计入预算，实际只追加可见侧。
        GregTechCoverAppearance.Prepared covers = GregTechCoverAppearance.prepare(prepared.state, false,
            prepared.host.coverTable(), maximumFaces - (int) count);
        AppearanceMesh.Builder output = AppearanceMesh.builder();
        for (int side = 0; side < 6; side++) if (faces[side] != null) {
            if (!covers.replacesSide(side))
                for (GregTechMachineTextures.Layer layer : faces[side]) layer.append(output, side);
            covers.append(output, side);
        }
        return output.build();
    }

    private static Prepared prepare(PreviewPart part, PreviewPart.Cell cell) {
        Interpretation value = part.contentStates.get(new PreviewPart.Key(cell.x, cell.y, cell.z));
        if (value == null || !value.semanticComplete) throw gap("缺少完整共同正式内容状态");
        boolean basic = GregTechContracts.BASIC_MACHINE.equals(value.identity);
        if (!basic && !GregTechContracts.META_TILE.equals(value.identity))
            throw gap("当前标准cube材质尚未声明该正式合同：" + value.identity);
        SemanticValue state = value.state;
        int color = SemanticFields.integer(state, "color", -1);
        if (color < -1 || color > 15) throw gap("染色索引超出-1..15");
        ForgeGregTechMachines host = ForgeGregTechMachines.from(part.blockContent);
        ForgeGregTechMachines.Definition definition;
        try { definition = host.definition(state); }
        catch (ForgeBlockContent.HostEncodingGap error) { throw gap(error.getMessage()); }
        String identity = part.blockContent.installationIdentity(value);
        Block block = Block.getBlockFromName(identity);
        if (!ForgeGregTechMachines.HOST.equals(identity)
            || block == null || !identity.equals(Block.blockRegistry.getNameForObject(block))
            || !"gregtech.common.blocks.BlockMachines".equals(block.getClass().getName()))
            throw gap("宿主缺少265实际BlockMachines定义");
        if (!basic && GregTechOwnerDetectorTextures.matches(definition))
            return new Prepared(host, state, GregTechOwnerDetectorTextures.prepare(definition, state, color));
        if (!basic && GregTechBuckTextures.matches(definition))
            return new Prepared(host, state, GregTechBuckTextures.prepare(definition, state, color, direction(state, "facing")));
        if (!basic && GregTechDiodeTextures.matches(definition))
            return new Prepared(host, state, GregTechDiodeTextures.prepare(definition, color, direction(state, "facing")));
        if (!basic && GregTechBasicGeneratorTextures.matches(definition))
            return new Prepared(host, state, GregTechBasicGeneratorTextures.prepare(definition, color, direction(state, "facing")));
        if (!basic && GregTechModificationTableTextures.matches(definition))
            return new Prepared(host, state, GregTechModificationTableTextures.prepare(definition, color));
        if (!basic && GregTechChargingTextures.matches(definition))
            return new Prepared(host, state, GregTechChargingTextures.prepare(definition, color, direction(state, "facing")));
        if (!basic && GregTechZeroSlotMachineTextures.matches(definition))
            return new Prepared(host, state, GregTechZeroSlotMachineTextures.prepare(definition, state, color));
        if (GregTechJukeboxTextures.matches(definition))
            return new Prepared(host, state, GregTechJukeboxTextures.prepare(definition, color, direction(state, "facing")));
        if (!basic && GregTechLongDistanceAppearance.matches(definition))
            return new Prepared(host, state, GregTechLongDistanceAppearance.prepare(definition, color, direction(state, "facing")));
        if (!basic && GregTechEnergyModeTextures.matches(definition))
            return new Prepared(host, state, GregTechEnergyModeTextures.prepare(definition, state, color, direction(state, "facing")));
        if (!basic && GregTechBufferTextures.matches(definition))
            return new Prepared(host, state, GregTechBufferTextures.prepare(definition, color, direction(state, "facing")));
        if (!basic && GregTechStorageTextures.matches(definition))
            return new Prepared(host, state, GregTechStorageTextures.prepare(definition, color, direction(state, "facing")));
        if (!basic && GregTechVacuumTextures.matches(definition))
            return new Prepared(host, state, GregTechVacuumTextures.prepare(definition, state));
        if (!basic && GregTechMaintenanceTextures.matches(definition)) return new Prepared(host, state,
            GregTechMaintenanceTextures.prepare(definition, state, color, -1, part.blockContent));
        if (!basic && GregTechCokeTextures.matches(definition)) return new Prepared(host, state,
            GregTechCokeTextures.prepare(definition, state, color));
        if (club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles.values(state,
            club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAlignmentProfile.ID) != null)
            throw gap("控制器forward/up/mirrored尚缺自有材质编码");
        if (!basic && GregTechLockerTextures.matches(definition)) return new Prepared(host, state,
            GregTechLockerTextures.prepare(definition, state, color, direction(state, "facing"), part.blockContent));
        if (!basic && GregTechGtppBusTextures.matches(definition)) return new Prepared(host, state,
            GregTechGtppBusTextures.prepare(definition, state, color, direction(state, "facing"), part.blockContent));
        if (!basic && GregTechTieredTankTextures.matches(definition)) return new Prepared(host, state,
            GregTechTieredTankTextures.prepare(definition, state, color, direction(state, "facing"), part.blockContent));
        if (!basic && GregTechDataEndpointTextures.matches(definition)) return new Prepared(host, state,
            GregTechDataEndpointTextures.prepare(definition, state, color, direction(state, "facing"), part.blockContent));
        if (!basic && GregTechAirIntakeTextures.matches(definition)) return new Prepared(host, state,
            GregTechAirIntakeTextures.prepare(definition, state, color, direction(state, "facing"), part.blockContent));
        if (!basic && GregTechRackTextures.matches(definition)) return new Prepared(host, state,
            GregTechRackTextures.prepare(definition, state, color, direction(state, "facing"), part.blockContent));
        if (!basic && GregTechObjectHolderTextures.matches(definition)) return new Prepared(host, state,
            GregTechObjectHolderTextures.prepare(definition, state, color, direction(state, "facing"), part.blockContent));
        if (!basic && GregTechUncertaintyTextures.matches(definition)) return new Prepared(host, state,
            GregTechUncertaintyTextures.prepare(definition, state, color, direction(state, "facing"), part.blockContent));
        if (!basic && GregTechBrickedBlastFurnaceTextures.matches(definition)) return new Prepared(host, state,
            GregTechBrickedBlastFurnaceTextures.prepare(definition, state, color, direction(state, "facing"), part.blockContent));
        if (!basic && GregTechCraftingInputTextures.matches(definition)) return new Prepared(host, state,
            GregTechCraftingInputTextures.prepare(definition, state, color, direction(state, "facing"), part.blockContent));
        if (!basic) return new Prepared(host, state,
            GregTechHatchTextures.prepare(definition, state, color, direction(state, "facing"), part.blockContent));
        if (club.heiqi.qz_architect.gtnh.forge.content.GregTechNameRemoverBinding.supported(definition.prototype())) {
            String problem = club.heiqi.qz_architect.gtnh.forge.content.GregTechNameRemoverBinding.requiredAppearance(definition);
            if (!problem.isEmpty()) throw gap(problem);
        }
        int main = direction(state, "main_facing"), output = direction(state, "facing");
        if (main < 2) throw gap("首批BasicMachine需要正式水平main_facing");
        if (main == output) throw gap("主面与输出面不能相同");
        Machine machine = machine(part.blockContent, definition);
        return new Prepared(host, state, side -> {
            // getTexture的水平主面分支；showPipeFacing准入声明为常量true。
            int row = side == main ? 2 : side == output ? (side == 0 ? 8 : side == 1 ? 10 : 12)
                : side == 0 ? 6 : side == 1 ? 4 : 0;
            // 投影表达新放置后的静止外观；运行活动量由原机生命周期产生。
            return machine.layers(row + 1, color + 1, side);
        });
    }

    private static int direction(SemanticValue state, String field) {
        int side = GregTechMetaState.SIDES.indexOf(SemanticFields.text(state, field));
        if (side < 0) throw gap("缺少明确正式方向：" + field);
        return side;
    }

    private static synchronized Machine machine(ForgeBlockContent content, ForgeGregTechMachines.Definition definition) {
        long current = GregTechMachineResources.revision();
        if (current != resourceRevision) {
            SNAPSHOTS.clear();
            resourceRevision = current;
        }
        Snapshot snapshot = SNAPSHOTS.get(content);
        if (snapshot == null || snapshot.revision != content.revision()) {
            snapshot = new Snapshot(content.revision());
            SNAPSHOTS.put(content, snapshot);
        }
        Machine result = snapshot.machines.get(definition);
        if (result == null) {
            result = new Machine(definition.prototype(), current);
            snapshot.machines.put(definition, result);
        }
        return result;
    }

    private static VanillaBlockAppearance.Unavailable gap(String reason) {
        return new VanillaBlockAppearance.Unavailable("GT机器外观：" + reason);
    }

    private static final class Snapshot {
        final long revision;
        final Map<ForgeGregTechMachines.Definition, Machine> machines = new IdentityHashMap<>();
        Snapshot(long revision) { this.revision = revision; }
    }

    private static final class Machine {
        final Object[][][] textures;
        final GregTechMachineTextures.LayerMatrix layers;
        Machine(Object prototype, long resourceRevision) {
            if (!(prototype instanceof MTEBasicMachine)) throw gap("Definition原型不是MTEBasicMachine");
            Class<?> type = prototype.getClass();
            if (hasType(type, "gregtech.common.render.IMTERenderer")) throw gap(type.getName() + "声明自定义TESR几何");
            if (hasType(type, "com.gtnewhorizon.structurelib.alignment.IAlignmentProvider"))
                throw gap(type.getName() + "声明额外对齐姿态，首批BasicMachine尚未表达");
            try {
                require(type.getMethod("getTexture", IGregTechTileEntity.class, ForgeDirection.class,
                    ForgeDirection.class, int.class, boolean.class, boolean.class).getDeclaringClass(), BASIC, "getTexture");
                require(type.getMethod("showPipeFacing").getDeclaringClass(), BASIC, "showPipeFacing");
                require(type.getMethod("renderInWorld", ISBRWorldContext.class).getDeclaringClass(), COMMON, "renderInWorld");
                require(type.getMethod("getCollisionBoundingBoxFromPool", World.class, int.class, int.class, int.class)
                    .getDeclaringClass(), COMMON, "自定义边界");
            } catch (ReflectiveOperationException | SecurityException error) {
                throw gap(type.getName() + "缺少265标准cube材质ABI：" + error.getClass().getSimpleName());
            }
            Object[][][] source = ((MTEBasicMachine) prototype).mTextures;
            if (source == null || source.length != 14) throw gap(type.getName() + "没有14组BasicMachine纹理表");
            textures = new Object[14][17][];
            for (int row = 0; row < 14; row++) {
                if (source[row] == null || source[row].length != 17) throw gap(type.getName() + "染色纹理表不是17组");
                for (int color = 0; color < 17; color++)
                    textures[row][color] = source[row][color] == null ? null : source[row][color].clone();
            }
            layers = new GregTechMachineTextures.LayerMatrix(textures, resourceRevision, GregTechMachineAppearance::gap);
        }
        List<GregTechMachineTextures.Layer> layers(int row, int color, int side) {
            return layers.layers(row, color, side);
        }
        private static void require(Class<?> owner, String expected, String method) {
            if (!owner.getName().equals(expected)) throw gap(method + "由未知声明者覆写：" + owner.getName());
        }
        private static boolean hasType(Class<?> type, String name) {
            if (type == null) return false;
            if (type.getName().equals(name) || hasType(type.getSuperclass(), name)) return true;
            for (Class<?> contract : type.getInterfaces()) if (hasType(contract, name)) return true;
            return false;
        }
    }

    private static final class Prepared {
        final ForgeGregTechMachines host;
        final SemanticValue state;
        final IntFunction<List<GregTechMachineTextures.Layer>> faces;
        Prepared(ForgeGregTechMachines host, SemanticValue state, IntFunction<List<GregTechMachineTextures.Layer>> faces) {
            this.host = host;
            this.state = state;
            this.faces = faces;
        }
        List<GregTechMachineTextures.Layer> layers(int side) { return faces.apply(side); }
    }
}
