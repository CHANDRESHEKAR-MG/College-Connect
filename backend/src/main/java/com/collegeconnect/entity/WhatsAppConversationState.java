package com.collegeconnect.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "whatsapp_conversation_state")
public class WhatsAppConversationState extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "parent_id", nullable = false, unique = true)
    private ParentProfile parent;

    @Column(name = "selected_student_id")
    private Long selectedStudentId;

    @Column(name = "flow_state", nullable = false, length = 40)
    private String flowState;

    @Column(name = "flow_context", length = 2000)
    private String flowContext;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    protected WhatsAppConversationState() {
    }

    public WhatsAppConversationState(ParentProfile parent, Instant updatedAt) {
        this.parent = parent;
        this.flowState = "IDLE";
        this.updatedAt = updatedAt;
        this.expiresAt = updatedAt.plusSeconds(30 * 60);
    }

    public ParentProfile getParent() {
        return parent;
    }

    public Long getSelectedStudentId() {
        return selectedStudentId;
    }

    public String getFlowState() {
        return flowState;
    }

    public String getFlowContext() {
        return flowContext;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public boolean isExpired(Instant now) {
        return !expiresAt.isAfter(now);
    }

    public void selectStudent(Long studentId, Instant updatedAt) {
        this.selectedStudentId = studentId;
        this.flowState = "IDLE";
        this.flowContext = null;
        this.updatedAt = updatedAt;
        this.expiresAt = updatedAt.plusSeconds(30 * 60);
    }

    public void setFlow(String flowState, String flowContext, Instant updatedAt) {
        this.flowState = flowState;
        this.flowContext = flowContext;
        this.updatedAt = updatedAt;
        this.expiresAt = updatedAt.plusSeconds(30 * 60);
    }

    public void reset(Instant updatedAt) {
        this.flowState = "IDLE";
        this.flowContext = null;
        this.updatedAt = updatedAt;
        this.expiresAt = updatedAt.plusSeconds(30 * 60);
    }
}
