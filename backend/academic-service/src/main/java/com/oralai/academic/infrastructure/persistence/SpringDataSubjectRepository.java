package com.oralai.academic.infrastructure.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface SpringDataSubjectRepository extends JpaRepository<SubjectJpaEntity, UUID> {
    boolean existsByCodeIgnoreCase(String code);

    @Query(value = """
            select subject_id
            from subject_lecturers
            where lecturer_id = :lecturerId
            """, nativeQuery = true)
    List<UUID> findAssignedSubjectIds(@Param("lecturerId") UUID lecturerId);

    @Query(value = """
            select exists (
                select 1
                from subject_lecturers
                where subject_id = :subjectId and lecturer_id = :lecturerId
            )
            """, nativeQuery = true)
    boolean isLecturerAssigned(
            @Param("subjectId") UUID subjectId, @Param("lecturerId") UUID lecturerId);

    @Modifying
    @Query(value = """
            insert into subject_lecturers (subject_id, lecturer_id, assigned_by)
            values (:subjectId, :lecturerId, :assignedBy)
            on conflict (subject_id, lecturer_id) do nothing
            """, nativeQuery = true)
    int assignLecturer(
            @Param("subjectId") UUID subjectId,
            @Param("lecturerId") UUID lecturerId,
            @Param("assignedBy") UUID assignedBy);

    @Query(
            value = """
                    select subject.*
                    from subjects subject
                    where exists (
                        select 1 from subject_lecturers assignment
                        where assignment.subject_id = subject.id
                          and assignment.lecturer_id = :lecturerId
                    )
                    """,
            countQuery = """
                    select count(*)
                    from subjects subject
                    where exists (
                        select 1 from subject_lecturers assignment
                        where assignment.subject_id = subject.id
                          and assignment.lecturer_id = :lecturerId
                    )
                    """,
            nativeQuery = true)
    Page<SubjectJpaEntity> findAllAssignedToLecturer(
            @Param("lecturerId") UUID lecturerId, Pageable pageable);
}
