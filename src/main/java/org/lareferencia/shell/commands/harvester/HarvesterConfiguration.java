
/*
 *   Copyright (c) 2013-2022. LA Referencia / Red CLARA and others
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
package org.lareferencia.shell.commands.harvester;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.lareferencia.core.transfer.NetworkAttributeProfiles;
import org.lareferencia.core.transfer.NetworkXlsxTransfer;
import org.lareferencia.core.task.TransactionManagerConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.io.ResourceLoader;
import org.lareferencia.core.service.management.SnapshotLogService;
import org.lareferencia.core.task.NetworkActionExecutorConfig;
import org.lareferencia.core.task.TaskManagerConfig;
import org.lareferencia.core.task.TaskManagerRuntimeConfigurationService;
import org.springframework.boot.ExitCodeExceptionMapper;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
// REMOVED: SolrTemplate no longer exists in Spring Boot 3.x (Spring Data Solr eliminated)

@Configuration
@EntityScan("org.lareferencia.core.domain")
@EnableJpaRepositories(value = "org.lareferencia.core.repository.jpa")
// Shell commands do not run background actions. In particular, migrations must
// start before the persisted TaskManager configuration table exists.
@ComponentScan(basePackages = "org.lareferencia.core", excludeFilters = {
        @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE,
                classes = { TaskManagerConfig.class, TaskManagerRuntimeConfigurationService.class,
                        NetworkActionExecutorConfig.class, TransactionManagerConfig.class }),
        // workflow.engine selects the stored action catalogue, never a running BPMN engine.
        @ComponentScan.Filter(type = FilterType.REGEX, pattern = "org[.]lareferencia[.]core[.]flowable[.].*")
})
@Import(NetworkXlsxTransfer.class)
public class HarvesterConfiguration {

    @Bean
    @Lazy
    public NetworkAttributeProfiles networkAttributeProfiles(ResourceLoader loader, ObjectMapper json,
            @Value("${api-v5.attribute-profiles-location:file:../lareferencia-lrharvester-app/config/attribute-profiles}") String location) {
        return new NetworkAttributeProfiles(loader, json, location);
    }

    // snapshotLogService bean
    @Bean
    public SnapshotLogService snapshotLogService() {
        return new SnapshotLogService();
    }

    /** Exit codes for export-metadata scripting: COMPLETE = 0, PARTIAL = 2, FAILED = 1 (unmapped exceptions). */
    @Bean
    public ExitCodeExceptionMapper metadataExportExitCodeMapper() {
        return exception -> exception instanceof MetadataExportCommands.PartialExportException ? 2 : 0;
    }

}
