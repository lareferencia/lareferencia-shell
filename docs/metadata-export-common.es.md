# Perfil común de metadata completa

El perfil [`common-full-metadata-v1.json`](../config/exports/common-full-metadata-v1.json)
se instala en `config/exports/` del shell. La versión 1.2 cubre valores
directos y anidados en cada familia bibliográfica.
El esquema de salida es `common-full-metadata-v1.schema.json`, en los recursos
`export/` de core-lib. El envoltorio conserva el contrato compacto v2.

## Familias comunes

Todos los registros contienen las mismas familias, siempre como arrays:
`titles`, `creators`, `contributors`, `keywords`, `descriptions`, `publishers`,
`dates`, `types`, `formats`, `identifiers`, `sources`, `languages`, `relations`,
`coverage`, `rights`, `others`, `repository`, `bundles` y `additionalMetadata`.
Si no hay ocurrencias, la familia es `[]`.

Cada ocurrencia bibliográfica contiene `value` y, cuando existen,
`language` y `qualifier`. Las familias y el perfil guardado en el paquete
definen la procedencia. Se omite el calificador cuando su ruta es únicamente
`none`. En una ruta compuesta se conserva completa, como `uri.none`.

```json
{
  "titles": [
    {"value": "Título principal", "language": "spa"},
    {"value": "Otro título", "qualifier": "alternative"}
  ],
  "creators": [
    {"value": "Persona autora", "qualifier": "author"}
  ],
  "contributors": [
    {"value": "Persona asesora", "qualifier": "advisor"}
  ]
}
```

`dc.creator` y `dc.contributor.author` se reúnen en `creators` junto con sus
descendientes. El resto de `dc.contributor` se exporta en `contributors`, preservando el rol en
`qualifier`. Las restantes familias bibliográficas reúnen las variantes del
campo DC correspondiente. `descriptions` conserva resúmenes, notas y cualquier
otra descripción; `qualifier` distingue `abstract`, `tableofcontents`, etc.
Las fechas se conservan como strings, distinguidas por su calificador.

Los campos de extensión (DCTERMS, DataCite, LOM, DSpace, OAIre, RENATI,
`relation`, `sc`, `thesis`, `dc.audience` y `dc.thesis`)
se conservan en `additionalMetadata` con `path` para identificar su ruta exacta.
Allí se omiten `schema` y `qualifier`, pues ambos están contenidos en `path`:

```json
{
  "additionalMetadata": [
    {"value": "Publication", "path": "dspace.entity.type"},
    {"value": "Texto adicional", "path": "dcterms.abstract.none"}
  ]
}
```

`others` conserva el handle. `repository` conserva sus campos técnicos como
arrays e incluye `url`, `baseURL`, `repositoryURL` e `institutionURL` cuando
están disponibles. Cada objeto de
`bundles` agrupa los archivos de un bundle en `bitstreams`, con su nombre, URL
y demás campos técnicos disponibles. Los valores vacíos, espacios y duplicados
se conservan.

## Extensiones del mapeador

`forEach` admite un selector o un array de selectores. El array selecciona su
unión en el orden del documento XML. Un elemento que coincide con más de un
selector solo se procesa una vez. Un array vacío o con selectores repetidos es
un error de configuración.

El selector `dc.identifier` incluye el elemento base y `dc.identifier.*` recorre
sus descendientes. En conjunto cubren también `dc.identifier.uri` y
`dc.identifier.uri.none`. El mismo patrón se aplica a fechas, derechos y las
demás familias bibliográficas. `excludeElements` excluye de una agrupación los
elementos que coincidan con un selector o una lista de selectores. Se usa para
reservar la rama `dc.contributor.author` para `creators`.

`includeContext` permite incluir `schema`, `qualifier` y `path` a partir del
elemento XOAI original, antes de separar sus ocurrencias. `schema` es el primer
componente del camino; `qualifier` es el resto a partir del tercer componente,
omitiendo `none`; `path` conserva el camino completo. El perfil común usa únicamente `qualifier` en familias bibliográficas y `path`
en extensiones; la capacidad genérica de incluir `schema` sigue disponible para
otros perfiles. Los campos de contexto no pueden colisionar con
los campos declarados en `fields`. Se mantiene `occurrenceStart: "value"` para
asociar a cada texto los campos que le siguen.

```text
export-mapping-validate --mapping /config/exports/common-full-metadata-v1.json
export-metadata --networks RED_A,RED_B --variant processed --format jsonl --mapping /config/exports/common-full-metadata-v1.json --output /exports
```

La salida preserva los valores bajo las familias y extensiones definidas en
el perfil. El esquema común mantiene la misma interpretación de calificadores,
vocabularios e idiomas entre repositorios.

## Verificación

Comprobá el estado y los conteos del manifiesto, los hashes de las partes y sus localizadores SQLite. Compará una muestra con el XML de origen para verificar el orden, los idiomas y los calificadores.
