package club.heiqi.qz_architect.gtnh.content.gregtech;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

public class GregTechCoverProfilesTest {
    private static final String[] BUILTINS = {
        GregTechCoverProfiles.DECORATIVE, GregTechCoverProfiles.CRAFTING,
        GregTechCoverControlProfiles.SHUTTER, GregTechCoverControlProfiles.ACTIVITY_DETECTOR,
        GregTechCoverTransportProfiles.CONVEYOR, GregTechCoverTransportProfiles.PUMP
    };
    private static final String ORIGINAL_PROVIDER = "qz:gregtech";
    private static final String TEST_PROVIDER = "qz:cover-profiles-test";
    private static final long BUILTIN_COVER_BYTES = GregTechChestCoverProfile.MAX_CONFIGURATION_BYTES;
    private static final long BUILTIN_BUDGET = 6 * BUILTIN_COVER_BYTES;
    private static final long REPLACEMENT_BYTES = BUILTIN_COVER_BYTES + 7;

    @Test public void defaultAndCurrentSnapshotsContainSixQuotedBuiltins() {
        for (GregTechCoverProfiles.Snapshot snapshot : new GregTechCoverProfiles.Snapshot[] {
            GregTechCoverProfiles.defaults(), GregTechCoverProfiles.snapshot()
        }) {
            for (String identity : BUILTINS) {
                GregTechCoverProfiles.Profile profile = snapshot.find(identity);
                assertNotNull(identity, profile);
                assertEquals(identity, 0, profile.maximumInterpretationBytes());
            }
            assertTrue(snapshot.budget().fullyQuoted());
            assertEquals(BUILTIN_BUDGET, snapshot.budget().maximumBytes());
        }
    }

    @Test public void replacementKeepsOldSnapshotsAndPropagatesQuotedAndUnquotedBudgets() {
        for (String identity : BUILTINS) {
            GregTechCoverProfiles.Snapshot old = GregTechCoverProfiles.snapshot();
            GregTechCoverProfiles.Profile original = old.find(identity);
            long oldRevision = old.revision();
            String provider = ORIGINAL_PROVIDER;
            try {
                GregTechCoverProfiles.Profile quoted = profile(REPLACEMENT_BYTES);
                GregTechCoverProfiles.register(identity, TEST_PROVIDER, provider, quoted);
                provider = TEST_PROVIDER;
                GregTechCoverProfiles.Snapshot next = GregTechCoverProfiles.snapshot();
                assertSame(quoted, next.find(identity));
                assertTrue(next.revision() > oldRevision);
                assertTrue(next.budget().fullyQuoted());
                assertEquals(6 * REPLACEMENT_BYTES, next.budget().maximumBytes());
                assertSame(original, old.find(identity));
                assertEquals(oldRevision, old.revision());
                assertTrue(old.budget().fullyQuoted());
                assertEquals(BUILTIN_BUDGET, old.budget().maximumBytes());

                GregTechCoverProfiles.Profile unquoted = profile(-1);
                GregTechCoverProfiles.register(identity, TEST_PROVIDER, provider, unquoted);
                GregTechCoverProfiles.Snapshot latest = GregTechCoverProfiles.snapshot();
                assertSame(unquoted, latest.find(identity));
                assertFalse(latest.budget().fullyQuoted());
                assertSame(quoted, next.find(identity));
                assertTrue(next.budget().fullyQuoted());
                assertEquals(6 * REPLACEMENT_BYTES, next.budget().maximumBytes());
                assertSame(original, GregTechCoverProfiles.defaults().find(identity));
                assertTrue(GregTechCoverProfiles.defaults().budget().fullyQuoted());
                assertEquals(BUILTIN_BUDGET, GregTechCoverProfiles.defaults().budget().maximumBytes());
            } finally {
                GregTechCoverProfiles.register(identity, ORIGINAL_PROVIDER, provider, original);
            }
            assertSame(original, GregTechCoverProfiles.snapshot().find(identity));
            assertTrue(GregTechCoverProfiles.snapshot().budget().fullyQuoted());
            assertEquals(BUILTIN_BUDGET, GregTechCoverProfiles.snapshot().budget().maximumBytes());
        }
    }

    private static GregTechCoverProfiles.Profile profile(long bytes) {
        return new GregTechCoverProfiles.Profile() {
            @Override public long maximumInterpretationBytes() { return bytes; }
            @Override public String problem(SemanticValue configuration) { return ""; }
            @Override public SemanticValue transform(SemanticValue configuration, SpatialTransform transform) {
                return configuration;
            }
        };
    }
}
