ALTER TABLE evidence_events
    ADD CONSTRAINT uq_evidence_events_id_user_topic UNIQUE (id, user_id, topic_id);

ALTER TABLE study_missions
    ADD CONSTRAINT uq_study_missions_id_user UNIQUE (id, user_id);

CREATE TABLE misconception_evidence (
    id UUID NOT NULL,
    user_id UUID NOT NULL,
    topic_id UUID NOT NULL,
    concept_key VARCHAR,
    description TEXT NOT NULL,
    status VARCHAR NOT NULL DEFAULT 'POSSIBLE',
    first_observed_event_id UUID NOT NULL,
    last_observed_event_id UUID NOT NULL,
    first_observed_at TIMESTAMPTZ NOT NULL,
    last_observed_at TIMESTAMPTZ NOT NULL,
    resolved_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_misconception_evidence PRIMARY KEY (id),
    CONSTRAINT fk_misconception_evidence_user FOREIGN KEY (user_id)
        REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_misconception_evidence_topic FOREIGN KEY (topic_id)
        REFERENCES topics (id) ON DELETE RESTRICT,
    CONSTRAINT fk_misconception_evidence_first_event FOREIGN KEY (first_observed_event_id, user_id, topic_id)
        REFERENCES evidence_events (id, user_id, topic_id) ON DELETE RESTRICT,
    CONSTRAINT fk_misconception_evidence_last_event FOREIGN KEY (last_observed_event_id, user_id, topic_id)
        REFERENCES evidence_events (id, user_id, topic_id) ON DELETE RESTRICT,
    CONSTRAINT chk_misconception_evidence_status CHECK (status IN ('POSSIBLE', 'ACTIVE', 'RESOLVED')),
    CONSTRAINT chk_misconception_evidence_observation_order CHECK (first_observed_at <= last_observed_at)
);

CREATE INDEX idx_misconception_evidence_user_topic_status
    ON misconception_evidence (user_id, topic_id, status);

CREATE TABLE reflection_evidence (
    id UUID NOT NULL,
    user_id UUID NOT NULL,
    study_mission_id UUID NOT NULL,
    learning_activity_id UUID,
    confidence VARCHAR,
    remaining_confusion TEXT,
    interpreted_concepts JSONB,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_reflection_evidence PRIMARY KEY (id),
    CONSTRAINT fk_reflection_evidence_user FOREIGN KEY (user_id)
        REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_reflection_evidence_mission FOREIGN KEY (study_mission_id, user_id)
        REFERENCES study_missions (id, user_id) ON DELETE RESTRICT,
    CONSTRAINT fk_reflection_evidence_activity FOREIGN KEY (learning_activity_id, study_mission_id)
        REFERENCES learning_activities (id, study_mission_id) ON DELETE RESTRICT
);

CREATE INDEX idx_reflection_evidence_user_mission
    ON reflection_evidence (user_id, study_mission_id);
