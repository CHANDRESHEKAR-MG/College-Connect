package com.collegeconnect.notification;

import com.collegeconnect.dto.AbsenceExplanationRequest;
import com.collegeconnect.dto.AttendanceSummaryResponse;
import com.collegeconnect.dto.LeaveRequestCreateRequest;
import com.collegeconnect.dto.NotificationPreferenceRequest;
import com.collegeconnect.entity.CieMark;
import com.collegeconnect.entity.ParentProfile;
import com.collegeconnect.entity.ParentStudentLink;
import com.collegeconnect.entity.SeeMark;
import com.collegeconnect.entity.WhatsAppConversationState;
import com.collegeconnect.repository.CieMarkRepository;
import com.collegeconnect.repository.ParentStudentLinkRepository;
import com.collegeconnect.repository.SeeMarkRepository;
import com.collegeconnect.repository.WhatsAppConversationStateRepository;
import com.collegeconnect.security.Role;
import com.collegeconnect.service.AttendanceReportService;
import com.collegeconnect.service.ParentSettingsService;
import com.collegeconnect.service.ParentWorkflowService;
import com.collegeconnect.service.SupportingDocumentService;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import org.springframework.beans.factory.annotation.Autowired;

@Service
public class WhatsAppInboundWorkflowService {

    private final WhatsAppProvider provider;
    private final WhatsAppConversationStateRepository conversationRepository;
    private final ParentStudentLinkRepository parentStudentLinkRepository;
    private final AttendanceReportService attendanceReportService;
    private final ParentWorkflowService parentWorkflowService;
    private final ParentSettingsService parentSettingsService;
    private final CieMarkRepository cieMarkRepository;
    private final SeeMarkRepository seeMarkRepository;
    private final SupportingDocumentService supportingDocumentService;

    public WhatsAppInboundWorkflowService(
            WhatsAppProvider provider,
            WhatsAppConversationStateRepository conversationRepository,
            ParentStudentLinkRepository parentStudentLinkRepository,
            AttendanceReportService attendanceReportService,
            ParentWorkflowService parentWorkflowService,
            ParentSettingsService parentSettingsService,
            CieMarkRepository cieMarkRepository,
            SeeMarkRepository seeMarkRepository) {
        this(provider, conversationRepository, parentStudentLinkRepository,
                attendanceReportService, parentWorkflowService, parentSettingsService,
                cieMarkRepository, seeMarkRepository, null);
    }

    @Autowired
    public WhatsAppInboundWorkflowService(
            WhatsAppProvider provider,
            WhatsAppConversationStateRepository conversationRepository,
            ParentStudentLinkRepository parentStudentLinkRepository,
            AttendanceReportService attendanceReportService,
            ParentWorkflowService parentWorkflowService,
            ParentSettingsService parentSettingsService,
            CieMarkRepository cieMarkRepository,
            SeeMarkRepository seeMarkRepository,
            SupportingDocumentService supportingDocumentService) {
        this.provider = provider;
        this.conversationRepository = conversationRepository;
        this.parentStudentLinkRepository = parentStudentLinkRepository;
        this.attendanceReportService = attendanceReportService;
        this.parentWorkflowService = parentWorkflowService;
        this.parentSettingsService = parentSettingsService;
        this.cieMarkRepository = cieMarkRepository;
        this.seeMarkRepository = seeMarkRepository;
        this.supportingDocumentService = supportingDocumentService;
    }

    @Transactional
    public void process(ParentProfile parent, String text) {
        if (text == null || text.isBlank()) {
            return;
        }
        Instant now = Instant.now();
        WhatsAppConversationState state = conversationRepository.findByParent_Id(parent.getId())
                .orElseGet(() -> conversationRepository.save(
                        new WhatsAppConversationState(parent, now)));
        if (state.isExpired(now)) {
            state.reset(now);
            conversationRepository.save(state);
        }
        String command = text.trim();

        if ("SELECT CHILD".equalsIgnoreCase(command)
                || "CHILDREN".equalsIgnoreCase(command)
                || "CHILD".equalsIgnoreCase(command)) {
            reply(parent, showChildren(parent, state, true), now);
            return;
        }
        if ("SELECT_CHILD".equalsIgnoreCase(state.getFlowState())) {
            if (selectChild(parent, state, command, now)) {
                reply(parent, "Student selected. Send ATTENDANCE, ABSENCES, MARKS, LEAVE, or PREFERENCES.", now);
            } else {
                reply(parent, "Please reply with one of the displayed student numbers.", now);
            }
            return;
        }
        if ("LEAVE_APPLICATION".equalsIgnoreCase(state.getFlowState())) {
            processLeaveApplication(parent, state, command, now);
            return;
        }

        Long studentId = requireSelectedStudent(parent, state, now);
        if (studentId == null) {
            return;
        }
        switch (command.toUpperCase(Locale.ROOT)) {
            case "HELP", "MENU" -> reply(parent,
                    "Commands: ATTENDANCE, ABSENCES, MARKS, LEAVE, LEAVE STATUS, EXPLAIN <case-id> <text>, "
                            + "PREFERENCES, ENABLE <category>, DISABLE <category>, SELECT CHILD.",
                    now);
            case "ATTENDANCE", "STATUS" -> {
                AttendanceSummaryResponse summary =
                        attendanceReportService.getSummary(Role.PARENT, parent.getAccount().getId(), studentId);
                reply(parent, "Attendance: " + summary.presentSessions() + " present, "
                        + summary.absentSessions() + " absent, " + summary.attendancePercentage() + "%.", now);
            }
            case "ABSENCES" -> reply(parent,
                    absenceStatus(parent, studentId), now);
            case "MARKS" -> reply(parent, markStatus(studentId), now);
            case "LEAVE" -> {
                state.setFlow("LEAVE_APPLICATION", null, now);
                conversationRepository.save(state);
                reply(parent, "Reply: START_DATE END_DATE REASON (for example 2026-12-10 2026-12-12 Medical leave)", now);
            }
            case "LEAVE STATUS", "LEAVES" -> reply(parent,
                    leaveStatus(parent, studentId), now);
            case "PREFERENCES" -> reply(parent,
                    preferenceStatus(parent), now);
            default -> {
                if (command.toUpperCase(Locale.ROOT).startsWith("EXPLAIN ")) {
                    explainAbsence(parent, studentId, command, now);
                } else if (command.toUpperCase(Locale.ROOT).startsWith("ENABLE ")
                        || command.toUpperCase(Locale.ROOT).startsWith("DISABLE ")) {
                    updatePreference(parent, command, now);
                } else {
                    reply(parent, "Unknown command. Send HELP for supported commands.", now);
                }
            }
        }
    }

    private Long requireSelectedStudent(ParentProfile parent, WhatsAppConversationState state, Instant now) {
        if (state.getSelectedStudentId() != null) {
            return state.getSelectedStudentId();
        }
        List<ParentStudentLink> links = parentStudentLinkRepository.findByParent_Id(parent.getId()).stream()
                .filter(ParentStudentLink::isActiveVerified)
                .toList();
        if (links.isEmpty()) {
            reply(parent, "No active verified student link is available.", now);
            return null;
        }
        if (links.size() == 1) {
            Long studentId = links.get(0).getStudent().getId();
            state.selectStudent(studentId, now);
            conversationRepository.save(state);
            return studentId;
        }
        return nullAfterShowChildren(parent, state, now, links);
    }

    private Long nullAfterShowChildren(
            ParentProfile parent, WhatsAppConversationState state, Instant now, List<ParentStudentLink> links) {
        reply(parent, showChildren(parent, state, true), now);
        return null;
    }

    private String showChildren(
            ParentProfile parent, WhatsAppConversationState state, boolean forceSelection) {
        List<ParentStudentLink> links = parentStudentLinkRepository.findByParent_Id(parent.getId()).stream()
                .filter(ParentStudentLink::isActiveVerified)
                .toList();
        if (links.isEmpty()) {
            return "No active verified student link is available.";
        }
        if (links.size() == 1) {
            Long studentId = links.get(0).getStudent().getId();
            state.selectStudent(studentId, Instant.now());
            conversationRepository.save(state);
            return "Selected " + links.get(0).getStudent().getDisplayName() + ".";
        }
        StringBuilder message = new StringBuilder("Select a student by replying with its number:");
        for (int index = 0; index < links.size(); index++) {
            message.append("\n").append(index + 1).append(". ")
                    .append(links.get(index).getStudent().getDisplayName());
        }
        if (forceSelection) {
            state.setFlow("SELECT_CHILD", null, Instant.now());
            conversationRepository.save(state);
        }
        return message.toString();
    }

    private boolean selectChild(
            ParentProfile parent, WhatsAppConversationState state, String command, Instant now) {
        try {
            int number = Integer.parseInt(command.trim());
            List<ParentStudentLink> links = parentStudentLinkRepository.findByParent_Id(parent.getId()).stream()
                    .filter(ParentStudentLink::isActiveVerified)
                    .toList();
            if (number < 1 || number > links.size()) {
                return false;
            }
            state.selectStudent(links.get(number - 1).getStudent().getId(), now);
            conversationRepository.save(state);
            return true;
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    private void processLeaveApplication(
            ParentProfile parent, WhatsAppConversationState state, String command, Instant now) {
        String[] parts = command.trim().split("\\s+", 4);
        if (parts.length < 4) {
            reply(parent, "Format: START_DATE END_DATE REASON", now);
            return;
        }
        try {
            LocalDate start = LocalDate.parse(parts[0]);
            LocalDate end = LocalDate.parse(parts[1]);
            LeaveRequestCreateRequest request = new LeaveRequestCreateRequest(
                    state.getSelectedStudentId(), start, end, null, parts[3].trim());
            var response = parentWorkflowService.createLeave(parent.getAccount().getId(), request);
            state.setFlow("IDLE", "LEAVE:" + response.requestId(), now);
            conversationRepository.save(state);
            reply(parent, "Leave request " + response.requestId() + " submitted with status " + response.status() + ".", now);
        } catch (DateTimeParseException exception) {
            reply(parent, "Dates must use YYYY-MM-DD format.", now);
        } catch (RuntimeException exception) {
            reply(parent, "Leave was not submitted: " + exception.getMessage(), now);
        }
    }

    private void explainAbsence(
            ParentProfile parent, Long studentId, String command, Instant now) {
        try {
            String[] parts = command.trim().split("\\s+", 3);
            if (parts.length != 3) {
                reply(parent, "Format: EXPLAIN <case-id> <explanation>", now);
                return;
            }
            Long caseId = Long.parseLong(parts[1]);
            var response = parentWorkflowService.explainAbsence(
                    parent.getAccount().getId(),
                    caseId,
                    new AbsenceExplanationRequest(parts[2].trim()));
            WhatsAppConversationState state = conversationRepository.findByParent_Id(parent.getId()).orElse(null);
            if (state != null) {
                state.setFlow("IDLE", "ABSENCE:" + caseId, now);
                conversationRepository.save(state);
            }
            reply(parent, "Absence " + caseId + " updated to " + response.status() + ".", now);
        } catch (RuntimeException exception) {
            reply(parent, "Explanation was not submitted: " + exception.getMessage(), now);
        }
    }

    private void updatePreference(ParentProfile parent, String command, Instant now) {
        try {
            String[] parts = command.trim().split("\\s+", 2);
            if (parts.length != 2) {
                reply(parent, "Format: ENABLE <category> or DISABLE <category>", now);
                return;
            }
            boolean enabled = "ENABLE".equalsIgnoreCase(parts[0]);
            var response = parentSettingsService.updatePreference(
                    parent.getAccount().getId(),
                    new NotificationPreferenceRequest(parts[1].trim(), enabled));
            reply(parent, response.category() + " is " + (response.enabled() ? "enabled" : "disabled") + ".", now);
        } catch (RuntimeException exception) {
            reply(parent, "Preference was not updated: " + exception.getMessage(), now);
        }
    }

    private String absenceStatus(ParentProfile parent, Long studentId) {
        var cases = parentWorkflowService.listParentAbsences(parent.getAccount().getId(), studentId);
        if (cases.isEmpty()) {
            return "No absence cases found.";
        }
        var newest = cases.get(0);
        return "Newest absence case " + newest.caseId() + ": " + newest.status()
                + " created " + newest.createdAt() + ".";
    }

    private String leaveStatus(ParentProfile parent, Long studentId) {
        var leaves = parentWorkflowService.listParentLeave(parent.getAccount().getId()).stream()
                .filter(leave -> leave.studentId().equals(studentId))
                .toList();
        if (leaves.isEmpty()) {
            return "No leave requests found.";
        }
        var newest = leaves.get(0);
        return "Newest leave " + newest.requestId() + ": " + newest.status()
                + " from " + newest.startDate() + " to " + newest.endDate() + ".";
    }

    private String markStatus(Long studentId) {
        StringBuilder message = new StringBuilder("Published marks:");
        List<CieMark> cieMarks = cieMarkRepository.findByStudent_Id(studentId).stream()
                .filter(mark -> mark.getPublishedRevisionNumber() != null)
                .toList();
        List<SeeMark> seeMarks = seeMarkRepository.findByStudent_Id(studentId).stream()
                .filter(mark -> mark.getPublishedRevisionNumber() != null)
                .toList();
        if (cieMarks.isEmpty() && seeMarks.isEmpty()) {
            return "No published marks found.";
        }
        for (CieMark mark : cieMarks) {
            message.append("\nCIE ").append(mark.getAssessment().getName())
                    .append(": ").append(mark.getMarks());
        }
        for (SeeMark mark : seeMarks) {
            message.append("\nSEE ").append(mark.getAssessment().getName())
                    .append(": ").append(mark.getResultValue());
        }
        return message.toString();
    }

    private String preferenceStatus(ParentProfile parent) {
        var preferences = parentSettingsService.getPreferences(parent.getAccount().getId());
        StringBuilder message = new StringBuilder("Notification preferences:");
        for (var preference : preferences) {
            message.append("\n").append(preference.category()).append(": ")
                    .append(preference.enabled() ? "enabled" : "disabled");
        }
        return message.toString();
    }

    @Transactional
    public void processMedia(
            ParentProfile parent, String mediaId, String declaredMediaType, String declaredFileName) {
        if (mediaId == null || mediaId.isBlank()) {
            return;
        }
        WhatsAppConversationState state = conversationRepository.findByParent_Id(parent.getId()).orElse(null);
        if (state == null || state.getFlowContext() == null) {
            reply(parent,
                    "Send the explanation or leave request first, then attach the document.", Instant.now());
            return;
        }
        if (supportingDocumentService == null) {
            reply(parent, "Supporting document upload is not available.", Instant.now());
            return;
        }
        try {
            WhatsAppProvider.DownloadedMedia media = provider.downloadMedia(mediaId);
            String mediaType = media.mediaType() == null || media.mediaType().isBlank()
                    ? declaredMediaType
                    : media.mediaType();
            String fileName = declaredFileName == null || declaredFileName.isBlank()
                    ? media.fileName()
                    : declaredFileName;
            MultipartFile file = new InMemoryMultipartFile(
                    "file", fileName == null ? "whatsapp-document" : fileName, mediaType, media.content());
            String[] context = state.getFlowContext().split(":", 2);
            Long ownerId = Long.parseLong(context[1]);
            if ("LEAVE".equals(context[0])) {
                supportingDocumentService.uploadForLeave(parent.getAccount().getId(), ownerId, file);
            } else if ("ABSENCE".equals(context[0])) {
                supportingDocumentService.uploadForAbsence(parent.getAccount().getId(), ownerId, file);
            } else {
                reply(parent, "No active document owner is available.", Instant.now());
                return;
            }
            state.reset(Instant.now());
            conversationRepository.save(state);
            reply(parent, "Supporting document uploaded and awaiting scan.", Instant.now());
        } catch (RuntimeException exception) {
            reply(parent, "Supporting document was not uploaded: " + exception.getMessage(), Instant.now());
        }
    }

    private void reply(ParentProfile parent, String text, Instant now) {
        try {
            provider.sendText(new WhatsAppProvider.TextRequest(
                    parent.getVerifiedMobile(), text, UUID.randomUUID().toString()));
        } catch (WhatsAppDeliveryException exception) {
            org.slf4j.LoggerFactory.getLogger(WhatsAppInboundWorkflowService.class)
                    .warn("WhatsApp text reply failed: {}", exception.getMessage());
        }
    }

    private static final class InMemoryMultipartFile implements MultipartFile {
        private final String name;
        private final String originalFilename;
        private final String contentType;
        private final byte[] content;

        private InMemoryMultipartFile(
                String name, String originalFilename, String contentType, byte[] content) {
            this.name = name;
            this.originalFilename = originalFilename;
            this.contentType = contentType;
            this.content = content;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public String getOriginalFilename() {
            return originalFilename;
        }

        @Override
        public String getContentType() {
            return contentType;
        }

        @Override
        public boolean isEmpty() {
            return content == null || content.length == 0;
        }

        @Override
        public long getSize() {
            return content == null ? 0 : content.length;
        }

        @Override
        public byte[] getBytes() {
            return content;
        }

        @Override
        public InputStream getInputStream() {
            return new ByteArrayInputStream(content);
        }

        @Override
        public void transferTo(java.io.File destination) throws IOException {
            java.nio.file.Files.write(destination.toPath(), content);
        }
    }
}
