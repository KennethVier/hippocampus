CREATE TABLE review_records (
    id UUID NOT NULL,
    user_id UUID NOT NULL,
    topic_id UUID NOT NULL,
    subtopic_id UUID NULL,
    concept_key VARCHAR NULL,
    status VARCHAR NOT NULL,
    priority VARCHAR NOT NULL,
    reason_code VARCHAR NOT NULL,
    eligible_at TIMESTAMPTZ NOT NULL,
    scheduled_at TIMESTAMPTZ NULL,
    completed_at TIMESTAMPTZ NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_review_records PRIMARY KEY (id),
    CONSTRAINT uq_review_records_id_user_topic UNIQUE (id, user_id, topic_id),
    CONSTRAINT fk_review_records_user FOREIGN KEY (user_id)
        REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_review_records_topic FOREIGN KEY (topic_id)
        REFERENCES topics (id) ON DELETE RESTRICT,
    CONSTRAINT fk_review_records_subtopic_same_topic FOREIGN KEY (subtopic_id, topic_id)
        REFERENCES subtopics (id, topic_id) ON DELETE RESTRICT,
    CONSTRAINT chk_review_records_status CHECK (
        status IN ('PENDING', 'AVAILABLE', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED')
    ),
    CONSTRAINT chk_review_records_priority CHECK (priority IN ('HIGH', 'MEDIUM', 'LOW')),
    CONSTRAINT chk_review_records_reason_code CHECK (reason_code ~ '[^[:space:]]')
);

CREATE INDEX idx_review_records_user_status_eligible_at
    ON review_records (user_id, status, eligible_at);

CREATE TABLE review_evidence_links (
    review_record_id UUID NOT NULL,
    evidence_event_id UUID NOT NULL,
    user_id UUID NOT NULL,
    topic_id UUID NOT NULL,
    CONSTRAINT pk_review_evidence_links PRIMARY KEY (review_record_id, evidence_event_id),
    CONSTRAINT fk_review_evidence_links_review FOREIGN KEY (review_record_id, user_id, topic_id)
        REFERENCES review_records (id, user_id, topic_id) ON DELETE RESTRICT,
    CONSTRAINT fk_review_evidence_links_event FOREIGN KEY (evidence_event_id, user_id, topic_id)
        REFERENCES evidence_events (id, user_id, topic_id) ON DELETE RESTRICT
);

CREATE INDEX idx_review_evidence_links_evidence_event_id
    ON review_evidence_links (evidence_event_id);

ALTER TABLE study_missions
    ADD COLUMN review_record_id UUID NULL,
    ADD CONSTRAINT uq_study_missions_review_record UNIQUE (review_record_id),
    ADD CONSTRAINT fk_study_missions_review_record FOREIGN KEY (review_record_id, user_id, topic_id)
        REFERENCES review_records (id, user_id, topic_id) ON DELETE RESTRICT;
