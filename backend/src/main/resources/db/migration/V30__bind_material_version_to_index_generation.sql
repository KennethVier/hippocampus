ALTER TABLE material_versions
    ADD COLUMN indexed_generation_id UUID REFERENCES index_generations(id),
    ADD COLUMN indexed_processing_version VARCHAR,
    ADD CONSTRAINT chk_material_version_index_binding
        CHECK ((indexed_generation_id IS NULL) = (indexed_processing_version IS NULL));
