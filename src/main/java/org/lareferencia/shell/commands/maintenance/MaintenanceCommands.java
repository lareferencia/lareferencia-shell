/*
 *   Copyright (c) 2013-2025. LA Referencia / Red CLARA and others
 *
 *   This program is free software: you can redistribute it and/or modify
 *   it under the terms of the GNU Affero General Public License as published by
 *   the Free Software Foundation, either version 3 of the License, or
 *   (at your option) any later version.
 *
 *   This program is distributed in the hope that it will be useful,
 *   but WITHOUT ANY WARRANTY; without even the implied warranty of
 *   MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *   GNU Affero General Public License for more details.
 *
 *   You should have received a copy of the GNU Affero General Public License
 *   along with this program.  If not, see <http://www.gnu.org/licenses/>.
 *
 *   This file is part of LA Referencia software platform LRHarvester v4.x
 *   For any further information please contact Lautaro Matas <lmatas@gmail.com>
 */
package org.lareferencia.shell.commands.maintenance;

import java.io.IOException;

import org.lareferencia.core.metadata.ISnapshotStore;
import org.lareferencia.core.metadata.MetadataOrphanAnalysisService;
import org.lareferencia.core.metadata.MetadataRecordStoreException;
import org.lareferencia.core.metadata.SnapshotRetention;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.shell.command.CommandRegistration;

@Configuration
public class MaintenanceCommands {

    /** Named options prevent old positional snapshot IDs from selecting a network for deletion. */
    @Bean
    public CommandRegistration cleanOrphanMetadata(ISnapshotStore snapshots, MetadataOrphanAnalysisService orphans) {
        return CommandRegistration.builder()
                .command("clean-orphan-metadata")
                .description("Preview unreferenced XML for a network. Use --dryRun false to delete one bounded batch.")
                .withOption().longNames("networkId").type(Long.class).required().arity(1, 1).and()
                .withOption().longNames("dryRun").type(String.class).defaultValue("true").arity(1, 1).and()
                .withTarget().function(context -> {
                    if (!context.getParserResults().positional().isEmpty())
                        throw new IllegalArgumentException("Use --networkId ID and optionally --dryRun false");
                    Long networkId = context.getOptionValue("networkId");
                    String dryRun = context.getOptionValue("dryRun");
                    if (!"true".equals(dryRun) && !"false".equals(dryRun))
                        throw new IllegalArgumentException("--dryRun must be true or false");
                    return run(snapshots, orphans, networkId, "true".equals(dryRun));
                }).and().build();
    }

    private String run(ISnapshotStore snapshots, MetadataOrphanAnalysisService orphans, Long networkId, boolean dryRun) {
        var retention = SnapshotRetention.select(snapshots, networkId);
        var protectedSnapshots = retention.protectedSnapshots(snapshots);
        String scope = "Network " + networkId + ", protected snapshots " + retention.protectedIds();
        try {
            if (dryRun) {
                var preview = orphans.analyze(protectedSnapshots);
                return "[DRY RUN] " + scope + ", scanned=" + preview.metadataEntriesScanned()
                        + ", candidates=" + preview.orphanCandidates() + ", deleted=0";
            }
            var result = orphans.cleanup(protectedSnapshots, MetadataOrphanAnalysisService.DEFAULT_MAX_ENTRIES,
                    MetadataOrphanAnalysisService.DEFAULT_MAX_DELETES);
            return scope + ", scanned=" + result.metadataEntriesScanned()
                    + ", candidates=" + result.orphanCandidates() + ", deleted=" + result.deleted()
                    + ", scanLimitReached=" + result.scanLimitReached()
                    + ", deleteLimitReached=" + result.deleteLimitReached();
        } catch (IOException | MetadataRecordStoreException e) {
            throw new IllegalStateException("Metadata cleanup failed for " + scope + ": " + e.getMessage(), e);
        }
    }
}
