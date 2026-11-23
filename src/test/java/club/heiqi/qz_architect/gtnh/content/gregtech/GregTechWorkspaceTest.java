package club.heiqi.qz_architect.gtnh.content.gregtech;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import org.junit.Test;

import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentRegistry;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.RecordRef;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

public class GregTechWorkspaceTest {
    private static final String PROVIDER = "qz:workspace-test";
    private static int nextIdentity;
    private static final SemanticValue EMPTY = SemanticValue.properties();

    @Test public void fixedFastPathAndUnreachableUnquotedExtensionKeepLocalWorkspace() throws ReflectiveOperationException {
        try (Registrations registrations = new Registrations()) {
            // 快路前提是普通能力全部已报价；固定目录枚举后，仍经正式注册替换并对称恢复。
            // Core 目录为包内视图，反射仅限此夹具，避免给生产增加测试专用入口或维护内建名单。
            ContentRegistry<GregTechMetaProfiles.Profile> profiles = GregTechMetaProfiles.snapshot();
            java.lang.reflect.Method identities = ContentRegistry.class.getDeclaredMethod("identities");
            identities.setAccessible(true);
            for (Object identity : (Iterable<?>) identities.invoke(profiles)) {
                String id = (String) identity;
                GregTechMetaProfiles.Profile profile = profiles.find(id);
                if (!(profile instanceof ResourceOnlyProfile) && profile.maximumInterpretationBytes() == -1)
                    registrations.replace(id, 0);
            }
            Quote circuit = registrations.replace(GregTechMetaProfiles.CIRCUIT, 0);
            Quote cover = registrations.cover(0);
            ContentSemantics fast = registrations.snapshot();
            SemanticValue reached = fields("profiles", fields(circuit.id, EMPTY), "covers", fields("up", attachment(cover)));
            assertWorkspace(registrations, fast, reached, false);
            // 固定预算全报价时先走快路，连坏记录也不进入逐项扫描。
            assertWorkspace(registrations, fast, SemanticValue.text("坏记录"), false);

            registrations.extension(-1, false);
            ContentSemantics scanning = registrations.snapshot();
            assertWorkspace(registrations, scanning, fields("profiles", fields("qz:absent-profile", EMPTY)), false);
            assertWorkspace(registrations, scanning, reached, false, circuit.id, cover.id);
            assertWorkspace(registrations, scanning, fields("profiles", SemanticValue.text("坏容器")), true);
            // 错型主体只产生单项问题，不再执行扩展回调，保留本能力固定工作区。
            assertWorkspace(registrations, scanning, SemanticValue.text("坏记录"), false);
            // 后续注册不改变早先快照的整体报价事实。
            assertWorkspace(registrations, fast, reached, false);
        }
    }

    @Test public void configuredAndLegacyReachabilityKeepsDuplicatesOrderAndLaterFailures() {
        try (Registrations registrations = new Registrations()) {
            Quote circuit = registrations.replace(GregTechMetaProfiles.CIRCUIT, -1);
            Quote pipe = registrations.replace(GregTechFluidPipeProfile.ID, 0);
            Quote alignment = registrations.replace(GregTechAlignmentProfile.ID, 0);
            Quote appearance = registrations.replace(GregTechHatchProfiles.APPEARANCE_ID, 0);
            ContentSemantics context = registrations.snapshot();
            SemanticValue state = fields("profiles", fields(circuit.id, EMPTY, "qz:absent-profile", EMPTY),
                "ghost_circuit", SemanticValue.intValue(1), "family", SemanticValue.text("fluid_pipe"),
                "properties", fields("eRotation", SemanticValue.byteValue((byte) 0),
                    "qz:observations", fields(appearance.id, GregTechHatchAppearance.tierDefault())));
            assertWorkspace(registrations, context, state, true, circuit.id, circuit.id, pipe.id, alignment.id, appearance.id);

            // 姿态和背景还可分别由旧别名、控制器配置与输入仓旧内嵌值触达。
            assertWorkspace(registrations, context, fields("properties", fields("eFlip", SemanticValue.byteValue((byte) 0))),
                false, alignment.id);
            assertWorkspace(registrations, context, fields("profiles", fields(GregTechMultiblockProfile.ID, EMPTY)),
                false, alignment.id);
            assertWorkspace(registrations, context, fields("profiles", fields(GregTechMetaProfiles.INPUT_BUS,
                fields("hatch_appearance", GregTechHatchAppearance.tierDefault()))), false, appearance.id);

            RuntimeException failure = new IllegalStateException("后续报价失败");
            appearance.failure = failure;
            registrations.calls.clear();
            assertSame(failure, assertThrows(RuntimeException.class, () ->
                meta(context).interpretationWorkspaceBytes(context, record(GregTechContracts.META_TILE, state))));
            assertEquals(Arrays.asList(circuit.id, circuit.id, pipe.id, alignment.id, appearance.id), registrations.calls);
        }
    }

    @Test public void emptyResourcesStillReachOwnerAndEveryCoverOccurrence() {
        try (Registrations registrations = new Registrations()) {
            Quote owner = registrations.extension(-1, true);
            Quote cover = registrations.cover(0);
            ContentSemantics context = registrations.snapshot();
            SemanticValue state = fields("resources", EMPTY, "covers", fields("up", attachment(cover),
                "down", attachment(cover), "west", fields("profile", SemanticValue.text("qz:absent-cover"))));
            assertWorkspace(registrations, context, fields("resources", EMPTY), true, owner.id);
            assertWorkspace(registrations, context, state, true, owner.id, cover.id, cover.id);
        }
    }

    @Test public void frameKeepsWholeSnapshotFallbackAndInvalidDeclarationsFailAtPublication() {
        try (Registrations registrations = new Registrations()) {
            ContentSemantics quoted = registrations.snapshot();
            ContentSemantics.Capability oldFrame = quoted.capability(GregTechFrameSemantics.CONTRACT);
            assertEquals(oldFrame.maximumInterpretationBytes(), oldFrame.interpretationWorkspaceBytes(quoted,
                record(GregTechFrameSemantics.CONTRACT, EMPTY)));

            Quote cover = registrations.cover(-1);
            ContentSemantics unquoted = registrations.snapshot();
            ContentSemantics.Capability frame = unquoted.capability(GregTechFrameSemantics.CONTRACT);
            assertTrue(unquoted.maximumInterpretationBytes() > frame.maximumInterpretationBytes());
            assertEquals(unquoted.maximumInterpretationBytes(), frame.interpretationWorkspaceBytes(unquoted,
                record(GregTechFrameSemantics.CONTRACT, EMPTY)));
            assertEquals(Collections.emptyList(), registrations.calls);
            assertWorkspace(registrations, unquoted, EMPTY, false);
            assertWorkspace(registrations, unquoted, fields("covers", fields("up", attachment(cover), "down", attachment(cover))),
                true, cover.id, cover.id);
            assertWorkspace(registrations, quoted, EMPTY, false);

            Quote invalid = new Quote(identity(), -2, Collections.emptySet(), registrations.calls);
            assertThrows(IllegalArgumentException.class, () ->
                GregTechMetaProfiles.register(invalid.id, PROVIDER, null, invalid));
            assertThrows(IllegalArgumentException.class, () ->
                GregTechCoverProfiles.register(invalid.id, PROVIDER, null, invalid));
            assertSame(meta(unquoted), meta(ContentSemantics.snapshot()));
        }
    }

    private static void assertWorkspace(Registrations registrations, ContentSemantics context, SemanticValue state,
        boolean global, String... expectedCalls) {
        registrations.calls.clear();
        GregTechMetaSemantics capability = meta(context);
        long expected = global ? context.maximumInterpretationBytes() : capability.maximumInterpretationBytes();
        assertEquals(expected, capability.interpretationWorkspaceBytes(context, record(GregTechContracts.META_TILE, state)));
        assertEquals(Arrays.asList(expectedCalls), registrations.calls);
    }

    private static GregTechMetaSemantics meta(ContentSemantics context) {
        return (GregTechMetaSemantics) context.capability(GregTechContracts.META_TILE);
    }

    private static ContentRecord record(String contract, SemanticValue state) {
        return new ContentRecord(new RecordRef(ContentRecord.ENTRY, 1), contract, state);
    }

    private static SemanticValue attachment(Quote profile) {
        return fields("profile", SemanticValue.text(profile.id));
    }

    private static SemanticValue fields(Object... values) {
        List<SemanticValue.Property> properties = new ArrayList<>();
        for (int index = 0; index < values.length; index += 2)
            properties.add(SemanticValue.property((String) values[index], (SemanticValue) values[index + 1]));
        return SemanticValue.properties(properties.toArray(new SemanticValue.Property[0]));
    }

    private static String identity() { return "qz:workspace-test-" + nextIdentity++; }

    private static ContentSemantics.Capability sentinel(long bytes) {
        return new ContentSemantics.Capability() {
            @Override public long maximumInterpretationBytes() { return bytes; }
            @Override public club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation interpret(ContentRecord record) {
                throw new AssertionError("独立额度能力只参与正式快照报价");
            }
        };
    }

    /** 只用公开注册装配普通扩展；新身份结束时恢复为报价0、无资源owner的空能力。 */
    private static final class Registrations implements AutoCloseable {
        final List<String> calls = new ArrayList<>();
        final List<Runnable> restore = new ArrayList<>();
        final List<Quote> probes = new ArrayList<>();

        Registrations() {
            ContentSemantics initial = ContentSemantics.snapshot();
            String id = identity();
            ContentSemantics.register(id, PROVIDER, null, sentinel(Math.addExact(initial.maximumInterpretationBytes(), 1)));
            restore.add(() -> ContentSemantics.register(id, PROVIDER, PROVIDER, sentinel(0)));
        }

        Quote replace(String id, long bytes) {
            GregTechMetaProfiles.Profile original = GregTechMetaProfiles.snapshot().find(id);
            Quote quote = new Quote(id, bytes, Collections.emptySet(), calls);
            GregTechMetaProfiles.register(id, PROVIDER, "qz:gregtech", quote);
            restore.add(() -> GregTechMetaProfiles.register(id, "qz:gregtech", PROVIDER, original));
            probes.add(quote);
            return quote;
        }

        Quote extension(long bytes, boolean owner) {
            String id = identity();
            Quote quote = new Quote(id, bytes, owner ? Collections.singleton(id + "/resource") : Collections.emptySet(), calls);
            GregTechMetaProfiles.register(id, PROVIDER, null, quote);
            restore.add(() -> GregTechMetaProfiles.register(id, PROVIDER, PROVIDER, quiet(id)));
            probes.add(quote);
            return quote;
        }

        Quote cover(long bytes) {
            String id = identity();
            Quote quote = new Quote(id, bytes, Collections.emptySet(), calls);
            GregTechCoverProfiles.register(id, PROVIDER, null, quote);
            restore.add(() -> GregTechCoverProfiles.register(id, PROVIDER, PROVIDER, quiet(id)));
            probes.add(quote);
            return quote;
        }

        ContentSemantics snapshot() {
            ContentSemantics context = ContentSemantics.snapshot();
            assertTrue(context.maximumInterpretationBytes() > meta(context).maximumInterpretationBytes());
            calls.clear();
            return context;
        }

        @Override public void close() {
            for (Quote quote : probes) quote.failure = null;
            for (int index = restore.size() - 1; index >= 0; index--) restore.get(index).run();
        }
    }

    private static Quote quiet(String id) { return new Quote(id, 0, Collections.emptySet(), null); }

    /** 报价值恒定；记录调用及故障传播，不在生产对象上增加测试入口。 */
    private static final class Quote implements GregTechMetaProfiles.Profile, GregTechCoverProfiles.Profile {
        final String id;
        final long bytes;
        final Set<String> resources;
        final List<String> calls;
        RuntimeException failure;

        Quote(String id, long bytes, Set<String> resources, List<String> calls) {
            this.id = id; this.bytes = bytes; this.resources = resources; this.calls = calls;
        }
        @Override public long maximumInterpretationBytes() {
            if (calls != null) calls.add(id);
            if (failure != null) throw failure;
            return bytes;
        }
        @Override public String validate(SemanticValue value) { return ""; }
        @Override public String problem(SemanticValue value) { return ""; }
        @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return value; }
        @Override public Set<String> sourceFields() { return Collections.emptySet(); }
        @Override public Set<String> resourceKeys() { return resources; }
    }
}
