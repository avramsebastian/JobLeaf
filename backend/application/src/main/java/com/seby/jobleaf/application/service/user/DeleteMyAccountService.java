package com.seby.jobleaf.application.service.user;

import com.seby.jobleaf.domain.exceptions.user.UserNotFoundException;
import com.seby.jobleaf.domain.model.jobapplication.JobApplication;
import com.seby.jobleaf.domain.port.in.user.DeleteMyAccountUseCase;
import com.seby.jobleaf.domain.port.out.auth.UserRepositoryPort;
import com.seby.jobleaf.domain.port.out.job.JobRepositoryPort;
import com.seby.jobleaf.domain.port.out.jobapplication.JobApplicationRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Application service implementing {@link DeleteMyAccountUseCase}.
 * <p>
 * Everything runs in one transaction: either the account and all its data are gone, or nothing changed.
 */
@Service
@RequiredArgsConstructor
public class DeleteMyAccountService implements DeleteMyAccountUseCase {

    private static final Logger log = LoggerFactory.getLogger(DeleteMyAccountService.class);

    private final UserRepositoryPort userRepositoryPort;
    private final JobApplicationRepositoryPort jobApplicationRepositoryPort;
    private final JobRepositoryPort jobRepositoryPort;

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public void deleteMyAccount(UUID userId) {
        Objects.requireNonNull(userId, "userId");
        userRepositoryPort.findById(userId)
                .orElseThrow(() -> UserNotFoundException.byId(userId))
                .checkIsJobSeeker();

        // The applications disappear with the user, so the jobs must stop counting the open ones
        // (withdrawn ones were already taken off the count when they were withdrawn)
        List<JobApplication> openApplications = jobApplicationRepositoryPort.findAllByUser(userId).stream()
                .filter(application -> !application.isWithdrawn())
                .toList();
        openApplications.forEach(application -> jobRepositoryPort.changeApplicationsCount(application.job().id(), -1));

        userRepositoryPort.deleteWithAllData(userId);
        // Only the id in the log: the personal data is exactly what was just deleted
        log.info("User {} deleted their account ({} open applications removed)", userId, openApplications.size());
    }
}
