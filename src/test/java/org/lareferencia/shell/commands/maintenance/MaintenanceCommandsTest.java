package org.lareferencia.shell.commands.maintenance;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.lareferencia.core.domain.Network;
import org.lareferencia.core.metadata.ISnapshotStore;
import org.lareferencia.core.metadata.MetadataOrphanAnalysisService;
import org.lareferencia.core.metadata.SnapshotMetadata;
import org.springframework.core.convert.support.DefaultConversionService;
import org.springframework.shell.command.CommandCatalog;
import org.springframework.shell.command.CommandExecution;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MaintenanceCommandsTest {
    private final ISnapshotStore snapshots = mock(ISnapshotStore.class);
    private final MetadataOrphanAnalysisService orphans = mock(MetadataOrphanAnalysisService.class);
    private final List<SnapshotMetadata> protectedSnapshots = List.of(new SnapshotMetadata(10L), new SnapshotMetadata(11L));
    private CommandExecution shell;

    @BeforeEach
    void setup() {
        var network = mock(Network.class);
        when(network.getId()).thenReturn(7L);
        when(network.getAcronym()).thenReturn("TEST");
        when(snapshots.findLastGoodKnownSnapshot(7L)).thenReturn(10L);
        when(snapshots.findLastHarvestingSnapshot(7L)).thenReturn(11L);
        for (var snapshot : protectedSnapshots) {
            snapshot.setNetwork(network);
            when(snapshots.getSnapshotMetadata(snapshot.getSnapshotId())).thenReturn(snapshot);
        }
        var catalog = CommandCatalog.of();
        catalog.register(new MaintenanceCommands().cleanOrphanMetadata(snapshots, orphans));
        shell = CommandExecution.of(List.of(), null, null, null, new DefaultConversionService(), catalog);
    }

    private Object execute(String arguments) {
        return shell.evaluate(("clean-orphan-metadata " + arguments).split(" "));
    }

    @Test
    void previewIsTheDefaultAndNeverDeletes() throws Exception {
        when(orphans.analyze(protectedSnapshots)).thenReturn(
                new MetadataOrphanAnalysisService.MetadataOrphanAnalysis(List.of(10L, 11L), 1, 1, 3, 1, 0.01));
        assertTrue(execute("--networkId 7").toString().contains("[DRY RUN]"));
        assertTrue(execute("--networkId 7 --dryRun true").toString().contains("deleted=0"));
        verify(orphans, times(2)).analyze(protectedSnapshots);
        verifyNoMoreInteractions(orphans);
    }

    @Test
    void explicitFalseUsesTheBoundedCoreCleanup() throws Exception {
        when(orphans.cleanup(protectedSnapshots, 5_000_000L, 1_000_000L)).thenReturn(
                new MetadataOrphanAnalysisService.MetadataOrphanCleanup(List.of(10L, 11L), 1, 1, 3, 1, 1,
                        false, false, 5_000_000L, 1_000_000L, 0.01));
        assertTrue(execute("--networkId 7 --dryRun false").toString().contains("deleted=1"));
        verify(orphans).cleanup(protectedSnapshots, 5_000_000L, 1_000_000L);
    }

    @Test
    void rejectsLegacyAndAmbiguousArguments() {
        for (String arguments : List.of("--snapshotId 10", "--networkId 7 --snapshotId 10 --dryRun false",
                "7 false", "--networkId 7 false", "--networkId 7 --dryRun no", "--networkId 7 --dryRun")) {
            assertThrows(RuntimeException.class, () -> execute(arguments), arguments);
        }
        verifyNoInteractions(orphans);
    }

    @Test
    void missingBaselineCannotTriggerDeletion() {
        when(snapshots.findLastGoodKnownSnapshot(7L)).thenReturn(null);
        assertThrows(RuntimeException.class, () -> execute("--networkId 7 --dryRun false"));
        verifyNoInteractions(orphans);
    }
}
