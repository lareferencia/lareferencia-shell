-- Only source-specific overrides are stored. Missing keys inherit the installation defaults.
ALTER TABLE network ADD COLUMN resource_link_xpaths JSONB NOT NULL DEFAULT '{}'::jsonb;

-- Earlier RC6 builds stored the two overrides alongside the repository profile attributes.
UPDATE network
SET resource_link_xpaths = jsonb_strip_nulls(jsonb_build_object(
        'xoai', NULLIF(btrim(attributes::jsonb ->> 'resource_link_xpath_xoai'), ''),
        'xoai_openaire', NULLIF(btrim(attributes::jsonb ->> 'resource_link_xpath_xoai_openaire'), '')
    )),
    attributes = (attributes::jsonb - 'resource_link_xpath_xoai' - 'resource_link_xpath_xoai_openaire')::text
WHERE attributes::jsonb ?| ARRAY['resource_link_xpath_xoai', 'resource_link_xpath_xoai_openaire'];
