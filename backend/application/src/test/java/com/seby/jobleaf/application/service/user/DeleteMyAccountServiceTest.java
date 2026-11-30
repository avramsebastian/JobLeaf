package com.seby.jobleaf.application.service.user;

import com.seby.jobleaf.domain.exceptions.user.JobSeekerAccessException;
import com.seby.jobleaf.domain.exceptions.user.UserNotFoundException;
import com.seby.jobleaf.domain.model.job.Job;
import com.seby.jobleaf.domain.model.job.JobDetails;
import com.seby.jobleaf.domain.model.job.JobStatus;
import com.seby.jobleaf.domain.model.jobapplication.ApplicationStatus;
import com.seby.jobleaf.domain.model.jobapplication.JobApplication;
import com.seby.jobleaf.domain.model.user.JobLeafUser;
import com.seby.jobleaf.domain.model.user.RoleName;
import com.seby.jobleaf.domain.port.out.auth.UserRepositoryPort;
import com.seby.jobleaf.domain.port.out.job.JobRepositoryPort;
import com.seby.jobleaf.domain.port.out.jobapplication.JobApplicationRepositoryPort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeleteMyAccountServiceTest {

    static final UUID USER_ID = UUID.randomUUID();

    @Mock
    UserRepositoryPort userRepositoryPort;
    @Mock
    JobApplicationRepositoryPort jobApplicationRepositoryPort;
    @Mock
    JobRepositoryPort jobRepositoryPort;
    @InjectMocks
    DeleteMyAccountService service;

    static JobLeafUser user(RoleName role) {
        return new JobLeafUser(USER_ID, "Jane", "jane@example.com", null, role, null, null, null);
    }

    static JobApplication application(ApplicationStatus status) {
        var details = new JobDetails("Frontend Developer", "Bucharest", "Hybrid", "Full-time", "Technology",
                "Mid Level", BigDecimal.ONE, BigDecimal.TEN, "EUR", "year", "We are looking for a developer.",
                List.of("React"), List.of("Remote Work"), Instant.now().plus(Duration.ofDays(30)), false, false, false);
        Job job = Job.create(UUID.randomUUID(), UUID.randomUUID(), details, Instant.now(), UUID.randomUUID())
                .withStatus(JobStatus.ACTIVE, Instant.now());
        var created = JobApplication.create(UUID.randomUUID(), USER_ID, job, null, Instant.now());
        return new JobApplication(created.id(), USER_ID, job, created.appliedAt(), status, null, null, null, USER_ID,
                null, USER_ID);
    }

    @Test
    @DisplayName("Should stop counting the open applications on their jobs, then delete everything")
    void deletes() {
        var open = application(ApplicationStatus.REVIEWED);
        var withdrawn = application(ApplicationStatus.WITHDRAWN);
        when(userRepositoryPort.findById(USER_ID)).thenReturn(Optional.of(user(RoleName.ROLE_JOB_SEEKER)));
        when(jobApplicationRepositoryPort.findAllByUser(USER_ID)).thenReturn(List.of(open, withdrawn));

        service.deleteMyAccount(USER_ID);

        var order = inOrder(jobRepositoryPort, userRepositoryPort);
        order.verify(jobRepositoryPort).changeApplicationsCount(open.job().id(), -1);
        order.verify(userRepositoryPort).deleteWithAllData(USER_ID);
        verify(jobRepositoryPort, never()).changeApplicationsCount(withdrawn.job().id(), -1);
    }

    @Test
    @DisplayName("Should refuse employers and admins, without deleting anything")
    void notJobSeeker() {
        when(userRepositoryPort.findById(USER_ID)).thenReturn(Optional.of(user(RoleName.ROLE_EMPLOYER)));

        assertThatThrownBy(() -> service.deleteMyAccount(USER_ID)).isInstanceOf(JobSeekerAccessException.class);
        verify(userRepositoryPort, never()).deleteWithAllData(any());
        verifyNoInteractions(jobApplicationRepositoryPort, jobRepositoryPort);
    }

    @Test
    @DisplayName("Should answer not found when the account is already gone")
    void alreadyDeleted() {
        when(userRepositoryPort.findById(USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteMyAccount(USER_ID)).isInstanceOf(UserNotFoundException.class);
        verify(jobRepositoryPort, never()).changeApplicationsCount(any(), anyInt());
    }
}
