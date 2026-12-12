-- Review history survives replacement/removal of an original. No legacy status is imported.
CREATE TABLE figure_interpretation_approvals (
    id uuid PRIMARY KEY,
    owner_id uuid NOT NULL,
    material_id uuid NOT NULL,
    version_id uuid NOT NULL,
    visual_id uuid NOT NULL,
    chunk_id uuid NOT NULL,
    page_number integer NOT NULL CHECK (page_number > 0),
    figure_node_id uuid,
    content_hash text NOT NULL CHECK (content_hash ~ '^[0-9a-f]{64}$'),
    context_hash text NOT NULL CHECK (context_hash ~ '^[0-9a-f]{64}$'),
    target text NOT NULL CHECK (target = btrim(target) AND length(target) BETWEEN 1 AND 160),
    review_note text NOT NULL CHECK (length(btrim(review_note)) BETWEEN 1 AND 600),
    approved_by text NOT NULL,
    approved_at timestamptz NOT NULL DEFAULT current_timestamp,
    revoked_by text,
    revoked_at timestamptz,
    CHECK ((revoked_at IS NULL) = (revoked_by IS NULL))
);
CREATE UNIQUE INDEX uq_open_figure_interpretation
    ON figure_interpretation_approvals (visual_id, target) WHERE revoked_at IS NULL;

-- A review covers one linked chunk on the figure's page. A change to any reviewed
-- source field invalidates the attestation, even when the asset ID is reused.
CREATE VIEW figure_review_sources AS
SELECT m.user_id AS owner_id, m.id AS material_id, mv.id AS version_id,
       v.id AS visual_id, c.id AS chunk_id, v.page_number, v.document_node_id AS figure_node_id,
       v.storage_key, v.content_hash, v.caption, v.nearby_text, c.document_node_id AS chunk_node,
       c.page_start, c.page_end, c.content, l.relationship_type,
       encode(sha256(convert_to(jsonb_build_array(v.storage_key, v.document_node_id, v.page_number,
           v.caption, v.nearby_text, v.visual_type, c.document_node_id, c.page_start,
           c.page_end, c.content, c.heading_path, l.relationship_type)::text, 'UTF8')), 'hex') AS context_hash
FROM materials m
JOIN material_versions mv ON mv.id = m.active_version_id AND mv.material_id = m.id
JOIN visual_assets v ON v.material_version_id = mv.id
JOIN chunk_visual_links l ON l.visual_asset_id = v.id AND l.material_version_id = mv.id
JOIN chunks c ON c.id = l.chunk_id AND c.material_version_id = mv.id
WHERE m.status IN ('READY','PARTIALLY_READY') AND mv.processing_status IN ('READY','PARTIALLY_READY')
  AND v.interpretation_status IN ('UNASSESSED','SUPPORTED')
  AND c.is_active AND btrim(c.content) <> '' AND v.page_number BETWEEN c.page_start AND c.page_end;

CREATE VIEW current_figure_approvals AS
SELECT a.*
FROM figure_interpretation_approvals a
JOIN figure_review_sources s USING (owner_id, material_id, version_id, visual_id, chunk_id, content_hash, context_hash)
WHERE a.revoked_at IS NULL;

-- Owner-executed statements expose only the two reviewed transitions.
CREATE FUNCTION record_figure_approval(p_owner uuid, p_material uuid, p_version uuid,
    p_visual uuid, p_chunk uuid, p_hash text, p_context text, p_target text, p_note text)
RETURNS uuid LANGUAGE sql SECURITY DEFINER SET search_path = pg_catalog, pg_temp AS $$
    INSERT INTO public.figure_interpretation_approvals
        (id,owner_id,material_id,version_id,visual_id,chunk_id,page_number,figure_node_id,
         content_hash,context_hash,target,review_note,approved_by)
    SELECT gen_random_uuid(),owner_id,material_id,version_id,visual_id,chunk_id,page_number,figure_node_id,
           content_hash,context_hash,p_target,p_note,session_user
    FROM public.figure_review_sources
    WHERE owner_id=p_owner AND material_id=p_material AND version_id=p_version AND visual_id=p_visual
      AND chunk_id=p_chunk AND content_hash=p_hash AND context_hash=p_context
      AND pg_has_role(session_user,to_regrole('hippocampus_figure_operator'),'MEMBER')
    RETURNING id
$$;
CREATE FUNCTION revoke_figure_approval(p_owner uuid, p_id uuid)
RETURNS uuid LANGUAGE sql SECURITY DEFINER SET search_path = pg_catalog, pg_temp AS $$
    UPDATE public.figure_interpretation_approvals SET revoked_by=session_user,revoked_at=clock_timestamp()
    WHERE id=p_id AND owner_id=p_owner AND revoked_at IS NULL
      AND pg_has_role(session_user,to_regrole('hippocampus_figure_operator'),'MEMBER')
    RETURNING id
$$;
REVOKE ALL ON FUNCTION record_figure_approval(uuid,uuid,uuid,uuid,uuid,text,text,text,text),
    revoke_figure_approval(uuid,uuid) FROM PUBLIC;
