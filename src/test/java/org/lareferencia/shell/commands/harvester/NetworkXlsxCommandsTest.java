package org.lareferencia.shell.commands.harvester;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.lareferencia.core.domain.ApplicationAction;
import org.lareferencia.core.domain.Network;
import org.lareferencia.core.domain.NetworkActionConfiguration;
import org.lareferencia.core.repository.jpa.NetworkRepository;
import org.lareferencia.core.task.ApplicationActionCatalogService;
import org.lareferencia.core.task.NetworkActionConfigurationService;
import org.lareferencia.core.transfer.NetworkAttributeProfiles;
import org.lareferencia.core.transfer.NetworkXlsxTransfer;

import com.fasterxml.jackson.databind.ObjectMapper;

class NetworkXlsxCommandsTest {
    @ParameterizedTest
    @ValueSource(strings = {"legacy", "flowable"})
    void backupContainsThePreviousSourceAndItsSelectedPolicies(String engine, @TempDir Path dir) throws Exception {
        var json = new ObjectMapper();
        var networks = mock(NetworkRepository.class);
        var policies = mock(NetworkActionConfigurationService.class);
        var catalog = mock(ApplicationActionCatalogService.class);
        var source = new Network();
        source.setAcronym("ZZ");
        source.setName("Source");
        source.setOriginURL("https://example.org/oai");
        source.setInstitutionName("Institution");
        source.setTags(Set.of("original"));
        var app = new ApplicationAction();
        app.setEngineType(engine);
        app.setActionKey("EXAMPLE");
        app.setDefinition(json.createObjectNode());
        var policy = new NetworkActionConfiguration();
        policy.setApplicationAction(app);
        policy.setConfiguration(json.createObjectNode());
        policy.setEnabled(false);
        when(networks.findAll()).thenReturn(List.of(source));
        when(networks.findByAcronym("ZZ")).thenReturn(source);
        when(networks.save(source)).thenReturn(source);
        when(catalog.require(engine, "EXAMPLE")).thenReturn(app);
        when(policies.list(source)).thenReturn(List.of(policy));

        var commands = new HarvesterCommands();
        commands.workflowEngine = engine;
        commands.networkTransfer = new NetworkXlsxTransfer(networks, null, null,
                mock(NetworkAttributeProfiles.class), policies, catalog, json);
        String input = dir.resolve("sources.xlsx").toString();
        commands.networksTableDump(input);
        source.setTags(Set.of("later"));
        policy.setEnabled(true);
        commands.networksTableUpdate(input);

        assertEquals(Set.of("original"), source.getTags());
        verify(policies).replace(source, engine, "EXAMPLE", false, false, json.createObjectNode(), "shell");
        try (var stream = Files.newInputStream(Path.of(input + ".backup.xlsx"));
                var book = new XSSFWorkbook(stream)) {
            var sheet = book.getSheet("Fuentes");
            assertEquals(21, sheet.getRow(0).getLastCellNum());
            assertEquals("actionsJson", sheet.getRow(0).getCell(18).getStringCellValue());
            assertTrue(json.readTree(sheet.getRow(1).getCell(18).getStringCellValue()).get(0).get("enabled").asBoolean());
            assertEquals(json.valueToTree(List.of("later")), json.readTree(sheet.getRow(1).getCell(19).getStringCellValue()));
        }
    }
}
