package com.collegeconnect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.collegeconnect.entity.ParentProfile;
import com.collegeconnect.entity.ParentStudentLink;
import com.collegeconnect.entity.StudentProfile;
import com.collegeconnect.entity.UserAccount;
import com.collegeconnect.entity.WhatsAppConversationState;
import com.collegeconnect.notification.WhatsAppInboundWorkflowService;
import com.collegeconnect.notification.WhatsAppProvider;
import com.collegeconnect.repository.CieMarkRepository;
import com.collegeconnect.repository.ParentStudentLinkRepository;
import com.collegeconnect.repository.SeeMarkRepository;
import com.collegeconnect.repository.WhatsAppConversationStateRepository;
import com.collegeconnect.service.AttendanceReportService;
import com.collegeconnect.service.ParentSettingsService;
import com.collegeconnect.service.ParentWorkflowService;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class WhatsAppInboundWorkflowServiceTest {

    @Test
    void expiredConversationStateIsReset() {
        WhatsAppProvider provider = mock(WhatsAppProvider.class);
        WhatsAppConversationStateRepository conversationRepository =
                mock(WhatsAppConversationStateRepository.class);
        ParentProfile parent = mock(ParentProfile.class);
        when(parent.getId()).thenReturn(24L);
        WhatsAppConversationState state = mock(WhatsAppConversationState.class);
        when(state.isExpired(any())).thenReturn(true);
        when(conversationRepository.findByParent_Id(24L)).thenReturn(Optional.of(state));

        WhatsAppInboundWorkflowService service = new WhatsAppInboundWorkflowService(
                provider,
                conversationRepository,
                mock(ParentStudentLinkRepository.class),
                mock(AttendanceReportService.class),
                mock(ParentWorkflowService.class),
                mock(ParentSettingsService.class),
                mock(CieMarkRepository.class),
                mock(SeeMarkRepository.class));

        service.process(parent, "HELP");

        verify(state).reset(any());
        verify(conversationRepository).save(state);
    }

    @Test
    void multipleChildrenPromptPersistsSelectionFlow() {
        WhatsAppProvider provider = mock(WhatsAppProvider.class);
        WhatsAppConversationStateRepository conversationRepository =
                mock(WhatsAppConversationStateRepository.class);
        ParentStudentLinkRepository parentLinkRepository = mock(ParentStudentLinkRepository.class);

        UserAccount account = mock(UserAccount.class);
        ParentProfile parent = mock(ParentProfile.class);
        when(parent.getId()).thenReturn(21L);
        when(parent.getAccount()).thenReturn(account);
        when(parent.getVerifiedMobile()).thenReturn("919876543210");

        WhatsAppConversationState state = new WhatsAppConversationState(parent, Instant.now());
        when(conversationRepository.findByParent_Id(21L)).thenReturn(Optional.of(state));

        StudentProfile first = mock(StudentProfile.class);
        StudentProfile second = mock(StudentProfile.class);
        when(first.getDisplayName()).thenReturn("Ananya");
        when(second.getDisplayName()).thenReturn("Arjun");
        ParentStudentLink firstLink = mock(ParentStudentLink.class);
        ParentStudentLink secondLink = mock(ParentStudentLink.class);
        when(firstLink.isActiveVerified()).thenReturn(true);
        when(secondLink.isActiveVerified()).thenReturn(true);
        when(firstLink.getStudent()).thenReturn(first);
        when(secondLink.getStudent()).thenReturn(second);
        when(parentLinkRepository.findByParent_Id(21L)).thenReturn(List.of(firstLink, secondLink));

        WhatsAppInboundWorkflowService service = new WhatsAppInboundWorkflowService(
                provider,
                conversationRepository,
                parentLinkRepository,
                mock(AttendanceReportService.class),
                mock(ParentWorkflowService.class),
                mock(ParentSettingsService.class),
                mock(CieMarkRepository.class),
                mock(SeeMarkRepository.class));

        service.process(parent, "CHILDREN");

        assertThat(state.getFlowState()).isEqualTo("SELECT_CHILD");
        verify(conversationRepository).save(state);
        verify(provider).sendText(argThat(request ->
                request.text().contains("1. Ananya")
                        && request.text().contains("2. Arjun")));
    }

    @Test
    void selectedChildNumberUpdatesConversationState() {
        WhatsAppProvider provider = mock(WhatsAppProvider.class);
        WhatsAppConversationStateRepository conversationRepository =
                mock(WhatsAppConversationStateRepository.class);
        ParentStudentLinkRepository parentLinkRepository = mock(ParentStudentLinkRepository.class);

        UserAccount account = mock(UserAccount.class);
        ParentProfile parent = mock(ParentProfile.class);
        when(parent.getId()).thenReturn(22L);
        when(parent.getAccount()).thenReturn(account);
        when(parent.getVerifiedMobile()).thenReturn("919876543210");

        WhatsAppConversationState state = new WhatsAppConversationState(parent, Instant.now());
        state.setFlow("SELECT_CHILD", null, Instant.now());
        when(conversationRepository.findByParent_Id(22L)).thenReturn(Optional.of(state));

        StudentProfile selected = mock(StudentProfile.class);
        when(selected.getId()).thenReturn(103L);
        ParentStudentLink link = mock(ParentStudentLink.class);
        when(link.isActiveVerified()).thenReturn(true);
        when(link.getStudent()).thenReturn(selected);
        when(parentLinkRepository.findByParent_Id(22L)).thenReturn(List.of(link));

        WhatsAppInboundWorkflowService service = new WhatsAppInboundWorkflowService(
                provider,
                conversationRepository,
                parentLinkRepository,
                mock(AttendanceReportService.class),
                mock(ParentWorkflowService.class),
                mock(ParentSettingsService.class),
                mock(CieMarkRepository.class),
                mock(SeeMarkRepository.class));

        service.process(parent, "1");

        assertThat(state.getSelectedStudentId()).isEqualTo(103L);
        assertThat(state.getFlowState()).isEqualTo("IDLE");
        verify(conversationRepository).save(state);
        verify(provider).sendText(any(WhatsAppProvider.TextRequest.class));
    }
}
