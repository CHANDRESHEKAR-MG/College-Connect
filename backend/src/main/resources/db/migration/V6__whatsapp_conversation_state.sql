CREATE TABLE whatsapp_conversation_state (
    id BIGINT NOT NULL AUTO_INCREMENT,
    parent_id BIGINT NOT NULL,
    selected_student_id BIGINT,
    flow_state VARCHAR(40) NOT NULL DEFAULT 'IDLE',
    flow_context VARCHAR(2000),
    updated_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_whatsapp_conversation_parent FOREIGN KEY (parent_id)
        REFERENCES parent_profile (id),
    CONSTRAINT fk_whatsapp_conversation_student FOREIGN KEY (selected_student_id)
        REFERENCES student_profile (id),
    CONSTRAINT uk_whatsapp_conversation_parent UNIQUE (parent_id)
);
