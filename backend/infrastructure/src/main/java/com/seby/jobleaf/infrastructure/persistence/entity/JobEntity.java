package com.seby.jobleaf.infrastructure.persistence.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * JPA entity for the {@code jobs} table.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "jobs")
@Audited
public class JobEntity extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private CompanyEntity company;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "location", nullable = false)
    private String location;

    @Column(name = "work_type", nullable = false, length = 50)
    private String workType;

    @Column(name = "job_type", nullable = false, length = 50)
    private String jobType;

    @Column(name = "category", nullable = false, length = 100)
    private String category;

    @Column(name = "experience_level", nullable = false, length = 50)
    private String experienceLevel;

    @Column(name = "salary_min", nullable = false, precision = 12, scale = 2)
    private BigDecimal salaryMin;

    @Column(name = "salary_max", nullable = false, precision = 12, scale = 2)
    private BigDecimal salaryMax;

    @Column(name = "salary_currency", nullable = false, length = 10)
    private String salaryCurrency;

    @Column(name = "salary_period", nullable = false, length = 20)
    private String salaryPeriod;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    /**
     * One row per requirement in {@code job_requirements}, one per benefit in {@code job_benefits} (normal form:
     * no lists inside a column). {@code position} keeps the order. Not audited (see CompanyEntity.locations).
     * {@code @BatchSize}: the public company list loads all jobs, so their lists are read 100 jobs per query.
     */
    @NotAudited
    @ElementCollection
    @CollectionTable(name = "job_requirements", joinColumns = @JoinColumn(name = "job_id"))
    @OrderColumn(name = "position")
    @Column(name = "requirement", nullable = false)
    @BatchSize(size = 100)
    private List<String> requirements = new ArrayList<>();

    @NotAudited
    @ElementCollection
    @CollectionTable(name = "job_benefits", joinColumns = @JoinColumn(name = "job_id"))
    @OrderColumn(name = "position")
    @Column(name = "benefit", nullable = false)
    @BatchSize(size = 100)
    private List<String> benefits = new ArrayList<>();

    @Column(name = "posted_date", nullable = false)
    private Instant postedDate;

    @Column(name = "application_deadline")
    private Instant applicationDeadline;

    @Column(name = "applications_count")
    private Integer applicationsCount;

    @Column(name = "featured")
    private boolean featured;

    @Column(name = "urgent")
    private boolean urgent;

    @Column(name = "remote")
    private boolean remote;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    /**
     * The job seekers who saved this job: the other side of {@link JobLeafUserEntity#getSavedJobs()}. mappedBy means
     * this side only reads the join table, it never writes it.
     */
    @NotAudited
    @ManyToMany(mappedBy = "savedJobs")
    private Set<JobLeafUserEntity> savedByUsers = new LinkedHashSet<>();

    /**
     * Applications to this job. The inverse side (mappedBy): the foreign key lives in
     * {@link JobApplicationEntity#getJob()}, this set only reads it. Lazy.
     */
    @NotAudited
    @OneToMany(mappedBy = "job")
    private Set<JobApplicationEntity> jobApplications = new LinkedHashSet<>();
}
