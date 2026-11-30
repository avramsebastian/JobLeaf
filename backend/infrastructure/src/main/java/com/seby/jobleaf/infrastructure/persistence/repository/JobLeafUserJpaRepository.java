package com.seby.jobleaf.infrastructure.persistence.repository;

import com.seby.jobleaf.infrastructure.persistence.entity.JobLeafUserEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface JobLeafUserJpaRepository extends JpaRepository<JobLeafUserEntity, UUID> {

    /**
     * Loads the user with role and company in one query, so they can be read outside a transaction
     * (e.g. by the authentication provider).
     */
    @Query("select u from JobLeafUserEntity u join fetch u.role left join fetch u.company where u.email = :email")
    Optional<JobLeafUserEntity> findWithRoleByEmail(@Param("email") String email);

    /**
     * Same as {@link #findWithRoleByEmail}, by id.
     */
    @Query("select u from JobLeafUserEntity u join fetch u.role left join fetch u.company where u.id = :id")
    Optional<JobLeafUserEntity> findWithRoleById(@Param("id") UUID id);

    boolean existsByEmail(String email);

    boolean existsByMobileNumber(String mobileNumber);

    /*
     * Deleting a user's data. Native SQL, because the Envers audit tables (*_aud) have no entities.
     * clearAutomatically: entities loaded earlier in the transaction are dropped from the persistence context, so
     * Hibernate does not try to write a deleted row later.
     */

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "delete from job_applications_aud where user_id = :userId", nativeQuery = true)
    int deleteApplicationsHistory(@Param("userId") UUID userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "delete from profiles_aud where user_id = :userId", nativeQuery = true)
    int deleteProfileHistory(@Param("userId") UUID userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "delete from users_aud where id = :userId", nativeQuery = true)
    int deleteUserHistory(@Param("userId") UUID userId);

    /**
     * The database cascade ({@code ON DELETE CASCADE}) deletes the profile, saved jobs and applications with it.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "delete from users where id = :userId", nativeQuery = true)
    int deleteUser(@Param("userId") UUID userId);
}
