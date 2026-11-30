package com.seby.jobleaf.infrastructure.persistence.mapper;

import com.seby.jobleaf.domain.model.company.Company;
import com.seby.jobleaf.infrastructure.persistence.entity.CompanyEntity;
import com.seby.jobleaf.infrastructure.persistence.entity.JobEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CompanyPersistenceMapperTest {

    private CompanyPersistenceMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new CompanyPersistenceMapper(new JobPersistenceMapper());
    }

    @Test
    @DisplayName("Should map CompanyEntity to domain Company with all properties")
    void toDomain_mapsAllFieldsCorrectly() {
        // Given
        UUID id = UUID.randomUUID();
        UUID createdBy = UUID.randomUUID();
        UUID updatedBy = UUID.randomUUID();
        Instant createdAt = Instant.parse("2026-01-01T10:00:00Z");
        Instant updatedAt = Instant.parse("2026-01-02T12:00:00Z");

        CompanyEntity entity = new CompanyEntity();
        entity.setId(id);
        entity.setName("Alpha Solutions");
        entity.setLogo("/logos/alpha.png");
        entity.setIndustry("Consulting");
        entity.setSize("Medium");
        entity.setRating(4.6);
        // Stored one per row; the domain and the API see them as one comma separated text
        entity.setLocations(new ArrayList<>(List.of("Paris", "London")));
        entity.setFounded(2012);
        entity.setDescription("Expert IT consulting firm.");
        entity.setEmployees(350);
        entity.setWebsite("https://alpha.example");
        entity.restoreAuditFields(createdAt, createdBy, updatedAt, updatedBy);

        // When
        Company domain = mapper.toDomain(entity);

        // Then
        assertThat(domain).isNotNull();
        assertThat(domain.id()).isEqualTo(id);
        assertThat(domain.name()).isEqualTo("Alpha Solutions");
        assertThat(domain.logo()).isEqualTo("/logos/alpha.png");
        assertThat(domain.industry()).isEqualTo("Consulting");
        assertThat(domain.size()).isEqualTo("Medium");
        assertThat(domain.rating()).isEqualTo(4.6);
        assertThat(domain.locations()).isEqualTo("Paris,London");
        assertThat(domain.founded()).isEqualTo(2012);
        assertThat(domain.description()).isEqualTo("Expert IT consulting firm.");
        assertThat(domain.employees()).isEqualTo(350);
        assertThat(domain.website()).isEqualTo("https://alpha.example");
        assertThat(domain.createdAt()).isEqualTo(createdAt);
        assertThat(domain.createdBy()).isEqualTo(createdBy);
        assertThat(domain.updatedAt()).isEqualTo(updatedAt);
        assertThat(domain.updatedBy()).isEqualTo(updatedBy);
    }

    @Test
    @DisplayName("Should return null when mapping null Company to CompanyEntity")
    void toEntity_whenCompanyIsNull_returnsNull() {
        // Given
        Company company = null;

        // When
        CompanyEntity entity = mapper.toEntity(company);

        // Then
        assertThat(entity).isNull();
    }

    @Test
    @DisplayName("Should map domain Company to CompanyEntity with all properties")
    void toEntity_mapsAllFieldsCorrectly() {
        // Given
        UUID id = UUID.randomUUID();
        UUID createdBy = UUID.randomUUID();
        UUID updatedBy = UUID.randomUUID();
        Instant createdAt = Instant.parse("2026-01-01T10:00:00Z");
        Instant updatedAt = Instant.parse("2026-01-02T12:00:00Z");

        Company domain = new Company(
                id,
                "Beta Innovations",
                "/logos/beta.png",
                "Biotech",
                "Small",
                4.9,
                "Boston",
                2020,
                "Next-gen biology products.",
                50,
                "https://beta.example",
                createdAt,
                createdBy,
                updatedAt,
                updatedBy,
                List.of()
        );

        // When
        CompanyEntity entity = mapper.toEntity(domain);

        // Then
        assertThat(entity).isNotNull();
        assertThat(entity.getId()).isEqualTo(id);
        assertThat(entity.getName()).isEqualTo("Beta Innovations");
        assertThat(entity.getLogo()).isEqualTo("/logos/beta.png");
        assertThat(entity.getIndustry()).isEqualTo("Biotech");
        assertThat(entity.getSize()).isEqualTo("Small");
        assertThat(entity.getRating()).isEqualTo(4.9);
        assertThat(entity.getLocations()).containsExactly("Boston");
        assertThat(entity.getFounded()).isEqualTo(2020);
        assertThat(entity.getDescription()).isEqualTo("Next-gen biology products.");
        assertThat(entity.getEmployees()).isEqualTo(50);
        assertThat(entity.getWebsite()).isEqualTo("https://beta.example");
        assertThat(entity.getCreatedAt()).isEqualTo(createdAt);
        assertThat(entity.getCreatedBy()).isEqualTo(createdBy);
        assertThat(entity.getUpdatedAt()).isEqualTo(updatedAt);
        assertThat(entity.getUpdatedBy()).isEqualTo(updatedBy);
    }

    @Test
    @DisplayName("Should map the company's jobs to domain jobs referencing the company")
    void toDomain_mapsJobs() {
        // Given
        CompanyEntity entity = new CompanyEntity();
        entity.setId(UUID.randomUUID());
        JobEntity job = new JobEntity();
        job.setId(UUID.randomUUID());
        job.setCompany(entity);
        job.setTitle("Backend Engineer");
        entity.getJobs().add(job);

        // When
        Company domain = mapper.toDomain(entity);

        // Then
        assertThat(domain.employees()).isNull();
        assertThat(domain.jobs()).hasSize(1);
        assertThat(domain.jobs().getFirst().id()).isEqualTo(job.getId());
        assertThat(domain.jobs().getFirst().companyId()).isEqualTo(entity.getId());
        assertThat(domain.jobs().getFirst().title()).isEqualTo("Backend Engineer");
    }
}
