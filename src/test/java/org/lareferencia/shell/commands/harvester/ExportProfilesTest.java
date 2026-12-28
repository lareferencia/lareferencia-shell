package org.lareferencia.shell.commands.harvester;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.lareferencia.core.export.XoaiExportMapping;
import static org.junit.jupiter.api.Assertions.*;

/** Shell-owned example profiles are read directly from their installation directory. */
class ExportProfilesTest {
    private final ObjectMapper json = new ObjectMapper();

    @Test void bibliographicProfilesKeepDirectAndQualifiedValues() throws Exception {
        String xml = """
            <metadata><element name="dc">
              <element name="title"><field>Hola</field><field name="language">es</field>
                <element name="alternative"><field>Hello</field><field name="language">en</field></element></element>
              <element name="description"><field>Nota</field><element name="abstract">
                <element name="none"><field>Resumen</field></element></element></element>
              <element name="subject"><field>Historia</field><element name="other"><field>Arte</field></element></element>
              <element name="identifier"><field>Local</field><element name="dark"><element name="none">
                <field>ark:/123</field></element></element></element>
            </element></metadata>
            """;
        for (String name : java.util.List.of("publications", "classification-embeddings", "bibliographic-roles")) {
            var file = java.nio.file.Path.of("config/exports", name + "-v1.json");
            var data = new XoaiExportMapping(json.readTree(file.toFile())).project(xml);
            assertEquals(2, data.path("titles").size(), name);
            assertEquals("Hola", data.at("/titles/0/value").asText(), name);
            assertEquals("es", data.at("/titles/0/language").asText(), name);
            assertEquals("Hello", data.at("/titles/1/value").asText(), name);
            assertEquals("en", data.at("/titles/1/language").asText(), name);
            if (name.equals("publications")) {
                assertEquals(json.readTree("[\"Local\",\"ark:/123\"]"), data.get("identifiers"));
                assertEquals("ark:/123", data.get("dark").textValue());
                assertEquals(json.readTree("[\"Resumen\"]"), data.get("abstracts"));
            } else {
                assertEquals("alternative", data.at("/titles/1/qualifier").textValue());
                assertEquals("Nota", data.at("/descriptions/0/value").asText(), name);
                assertEquals("Resumen", data.at("/descriptions/1/value").asText(), name);
                assertEquals("Historia", data.at("/keywords/0/value").asText(), name);
                assertEquals("Arte", data.at("/keywords/1/value").asText(), name);
            }
        }
    }

    @Test void commonProfileProjectsDirectAndNestedValuesAndFileLinks() throws Exception {
        var file = java.nio.file.Path.of("config/exports/common-full-metadata-v1.json");
        var projection = new XoaiExportMapping(json.readTree(file.toFile()));
        var result = projection.project("""
            <metadata xmlns="http://www.lyncode.com/xoai">
              <element name="dc">
                <element name="identifier">
                  <field name="value">Local ID</field>
                  <element name="uri">
                    <element name="none">
                      <field name="value">https://hdl.handle.net/20.500.12585/9745</field>
                    </element>
                    <element name="es">
                      <field name="value">https://example.org/es/9745</field>
                    </element>
                  </element>
                </element>
                <element name="date"><element name="issued"><element name="none">
                  <field name="value">2017</field>
                </element></element></element>
                <element name="contributor">
                  <element name="author"><element name="none"><field name="value">Nested author</field></element></element>
                  <element name="unknownRole"><element name="none"><field name="value">Contributor</field></element></element>
                </element>
              </element>
              <element name="dcterms"><element name="bibliographicCitation"><element name="none">
                <field name="value">Economía &amp; Región</field>
              </element></element></element>
              <element name="repository"><field name="url">https://repositorio.utb.edu.co</field></element>
              <element name="bundles"><element name="bundle">
                <field name="name">ORIGINAL</field>
                <element name="bitstreams">
                  <element name="bitstream">
                    <field name="name">0172.pdf</field>
                    <field name="url">https://repositorio.utb.edu.co/files/0172</field>
                  </element>
                  <element name="bitstream">
                    <field name="name">0172.txt</field>
                    <field name="url">https://repositorio.utb.edu.co/files/0172-text</field>
                  </element>
                </element>
              </element></element>
            </metadata>
            """);

        assertEquals(3, result.path("identifiers").size());
        assertEquals("Local ID", result.at("/identifiers/0/value").asText());
        assertEquals("https://hdl.handle.net/20.500.12585/9745", result.at("/identifiers/1/value").asText());
        assertEquals("uri", result.at("/identifiers/1/qualifier").asText());
        assertTrue(result.at("/identifiers/1/language").isMissingNode());
        assertEquals("https://example.org/es/9745", result.at("/identifiers/2/value").asText());
        assertEquals("uri", result.at("/identifiers/2/qualifier").asText());
        assertEquals("es", result.at("/identifiers/2/language").asText());
        assertEquals("2017", result.at("/dates/0/value").asText());
        assertEquals("Nested author", result.at("/creators/0/value").asText());
        assertEquals(1, result.path("contributors").size());
        assertEquals("Contributor", result.at("/contributors/0/value").asText());
        assertEquals("dcterms.bibliographicCitation.none", result.at("/additionalMetadata/0/path").asText());
        assertEquals("https://repositorio.utb.edu.co", result.at("/repository/0/url/0").asText());
        assertEquals("ORIGINAL", result.at("/bundles/0/name/0").asText());
        assertEquals("0172.pdf", result.at("/bundles/0/bitstreams/0/name/0").asText());
        assertEquals("https://repositorio.utb.edu.co/files/0172", result.at("/bundles/0/bitstreams/0/url/0").asText());
        assertEquals("0172.txt", result.at("/bundles/0/bitstreams/1/name/0").asText());
        assertEquals("https://repositorio.utb.edu.co/files/0172-text", result.at("/bundles/0/bitstreams/1/url/0").asText());
    }

    @Test void commonProfileHasIdenticalFamiliesAndPreservesAuthorRoles() throws Exception {
        for (String name : java.util.List.of("publications-v1.json", "common-full-metadata-v1.json", "classification-embeddings-v1.json")) {
            var file = java.nio.file.Path.of("config/exports", name);
            new XoaiExportMapping(json.readTree(file.toFile()));
        }
        try (var input = java.nio.file.Files.newInputStream(java.nio.file.Path.of("config/exports/common-full-metadata-v1.json"))) {
            var projection = new XoaiExportMapping(json.readTree(input));
            var uy = projection.project("""
                <metadata><element name="dc"><element name="creator"><element name="none">
                <field name="value">Creator</field></element></element></element></metadata>
                """);
            var ar = projection.project("""
                <metadata><element name="dc"><element name="contributor"><element name="author">
                <field name="value">Author</field></element><element name="advisor"><field name="value">Advisor</field>
                </element></element></element><element name="lom"><element name="language"><element name="none">
                <field name="value">spa</field></element></element></element></metadata>
                """);
            assertEquals(json.convertValue(uy, java.util.Map.class).keySet(),
                         json.convertValue(ar, java.util.Map.class).keySet());
            assertEquals("Creator", uy.at("/creators/0/value").asText());
            assertFalse(uy.at("/creators/0").has("qualifier"));
            assertEquals("author", ar.at("/creators/0/qualifier").asText());
            assertEquals("advisor", ar.at("/contributors/0/qualifier").asText());
            assertEquals("lom.language.none", ar.at("/additionalMetadata/0/path").asText());
            for (var record : java.util.List.of(uy, ar)) {
                record.fields().forEachRemaining(family -> family.getValue().forEach(occurrence -> {
                    assertFalse(occurrence.has("schema"));
                    if (family.getKey().equals("additionalMetadata")) assertFalse(occurrence.has("qualifier"));
                }));
            }
        }
    }
}
