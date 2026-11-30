package com.seby.jobleaf.infrastructure.persistence.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;

import java.util.ArrayList;
import java.util.List;

/**
 * JPA entity for the {@code companies} table.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "companies")
@Audited
public class CompanyEntity extends BaseEntity {

    @Column(name = "name", nullable = false, unique = true)
    private String name;

    @Column(name = "logo", length = 500)
    private String logo;

    @Column(name = "industry", nullable = false, length = 100)
    private String industry;

    @Column(name = "size", nullable = false, length = 50)
    private String size;

    @Column(name = "rating", nullable = false)
    private Double rating;

    /**
     * One row per location in {@code company_locations} (a column never holds a list: normal form).
     * {@code position} keeps the order as entered. Not audited: Envers would need its own audit table for it.
     * {@code @BatchSize}: loading many companies reads their locations in a few queries, not one per company.
     */
    @NotAudited
    @ElementCollection
    @CollectionTable(name = "company_locations", joinColumns = @JoinColumn(name = "company_id"))
    @OrderColumn(name = "position")
    @Column(name = "location", nullable = false, length = 100)
    @BatchSize(size = 50)
    private List<String> locations = new ArrayList<>();

    @Column(name = "founded", nullable = false)
    private int founded;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "employees")
    private Integer employees;

    @Column(name = "website", length = 500)
    private String website;

    @OneToMany(mappedBy = "company", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 10)
    private List<JobEntity> jobs = new ArrayList<>();
}
