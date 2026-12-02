package com.collegeconnect.repository;

import com.collegeconnect.entity.WhatsAppConversationState;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WhatsAppConversationStateRepository
        extends JpaRepository<WhatsAppConversationState, Long> {

    Optional<WhatsAppConversationState> findByParent_Id(Long parentId);
}
