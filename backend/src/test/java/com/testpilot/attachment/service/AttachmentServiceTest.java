package com.testpilot.attachment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.testpilot.attachment.dto.AttachmentResponse;
import com.testpilot.attachment.entity.Attachment;
import com.testpilot.attachment.entity.AttachmentEntityType;
import com.testpilot.attachment.repository.AttachmentRepository;
import com.testpilot.audit.service.AuditService;
import com.testpilot.common.exception.BusinessRuleException;
import com.testpilot.project.entity.Project;
import com.testpilot.project.service.ProjectService;
import com.testpilot.security.UserPrincipal;
import com.testpilot.user.entity.User;
import com.testpilot.user.repository.UserRepository;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

@ExtendWith(MockitoExtension.class)
class AttachmentServiceTest {

    @Mock
    private AttachmentRepository attachmentRepository;
    @Mock
    private ProjectService projectService;
    @Mock
    private UserRepository userRepository;
    @Mock
    private StorageService storageService;
    @Mock
    private AuditService auditService;

    @InjectMocks
    private AttachmentService service;

    @Test
    void upload_rejectsUnsupportedExtension() {
        MockMultipartFile exe = new MockMultipartFile(
                "file", "malware.exe", "application/octet-stream", new byte[]{1, 2, 3}
        );
        UserPrincipal actor = new UserPrincipal(
                UUID.randomUUID(), "qa@test.local", "qa", "hash", true, Set.of()
        );

        assertThatThrownBy(() -> service.upload(UUID.randomUUID(), AttachmentEntityType.DEFECT, UUID.randomUUID(), exe, actor))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Unsupported file type");
    }

    @Test
    void upload_sanitizesPathAndStoresValidPng() {
        UUID projectId = UUID.randomUUID();
        UUID entityId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        User uploader = withId(new User("qa@test.local", "qa", "hash", "QA User"), userId);
        Project project = withId(new Project("TP", "TestPilot", "desc", uploader, userId), projectId);
        UserPrincipal actor = new UserPrincipal(
                userId, "qa@test.local", "qa", "hash", true, Set.of()
        );

        when(projectService.getActiveProjectOrThrow(projectId)).thenReturn(project);
        when(userRepository.findById(userId)).thenReturn(Optional.of(uploader));
        when(attachmentRepository.save(any(Attachment.class))).thenAnswer(inv -> {
            Attachment a = inv.getArgument(0);
            Field f = Attachment.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(a, UUID.randomUUID());
            return a;
        });

        MockMultipartFile png = new MockMultipartFile(
                "file", "../../evil shot.png", "image/png", new byte[]{1, 2, 3, 4}
        );

        AttachmentResponse res = service.upload(projectId, AttachmentEntityType.DEFECT, entityId, png, actor);

        assertThat(res.fileName()).isEqualTo("evil_shot.png");
        assertThat(res.sizeBytes()).isEqualTo(4);
        assertThat(res.uploadedByName()).isEqualTo("QA User");
        verify(storageService).store(anyString(), any(InputStream.class));
    }

    private <T> T withId(T obj, UUID id) {
        try {
            Field f = obj.getClass().getDeclaredField("id");
            f.setAccessible(true);
            f.set(obj, id);
            return obj;
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
