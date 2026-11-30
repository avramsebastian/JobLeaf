package com.seby.jobleaf.domain.port.in.user;

import java.util.UUID;

/**
 * Inbound port for a job seeker deleting their own account with all their data (right to be forgotten).
 */
public interface DeleteMyAccountUseCase {

    /**
     * Deletes the account, profile (with files), saved jobs and applications, including their audit history.
     * Applications that were still open are no longer counted on their jobs.
     *
     * @param userId the logged-in user
     * @throws com.seby.jobleaf.domain.exceptions.user.UserNotFoundException    if the account no longer exists
     * @throws com.seby.jobleaf.domain.exceptions.user.JobSeekerAccessException if the user is not a job seeker
     */
    void deleteMyAccount(UUID userId);
}
