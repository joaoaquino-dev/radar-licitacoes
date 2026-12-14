CREATE TABLE procurement (
    id                      bigserial PRIMARY KEY,
    pncp_control_number     varchar(64)  NOT NULL,
    modality_id             int          NOT NULL,
    object_description      text         NOT NULL,
    agency_cnpj             varchar(14),
    agency_name             text,
    state_code              varchar(2),
    municipality            text,
    status_id               int,
    estimated_total_value   numeric(18, 2),
    published_at            timestamp,
    proposal_opening_at     timestamp,
    proposal_closing_at     timestamp,
    updated_at              timestamp    NOT NULL,
    raw_payload             jsonb        NOT NULL,
    ingested_at             timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT uq_procurement_pncp_control_number UNIQUE (pncp_control_number)
);

CREATE INDEX ix_procurement_modality_published
    ON procurement (modality_id, published_at);

CREATE TABLE ingestion_checkpoint (
    modality_id         int PRIMARY KEY,
    window_start        date        NOT NULL,
    window_end          date        NOT NULL,
    last_page           int         NOT NULL DEFAULT 0,
    completed_until     date,
    updated_at          timestamptz NOT NULL DEFAULT now()
);
