package com.netlab.backend.project.persistence;

import com.netlab.backend.project.domain.Project;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProjectRepository extends JpaRepository<Project, Long> {

    List<Project> findAllByOwnerIdOrderByUpdatedAtDesc(Long ownerId);

    Optional<Project> findByIdAndOwnerId(Long id, Long ownerId);

    boolean existsByIdAndOwnerId(Long id, Long ownerId);

    boolean existsByOwnerIdAndNameIgnoreCase(Long ownerId, String name);

    boolean existsByOwnerIdAndNameIgnoreCaseAndIdNot(Long ownerId, String name, Long id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Project p
               set p.name = :name,
                   p.description = :description,
                   p.version = p.version + 1,
                   p.updatedAt = :now
             where p.id = :id
               and p.owner.id = :ownerId
               and p.version = :expectedVersion
            """)
    int updateDetails(
            @Param("id") Long id,
            @Param("ownerId") Long ownerId,
            @Param("expectedVersion") long expectedVersion,
            @Param("name") String name,
            @Param("description") String description,
            @Param("now") LocalDateTime now
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            delete from Project p
             where p.id = :id
               and p.owner.id = :ownerId
               and p.version = :expectedVersion
            """)
    int deleteOwned(
            @Param("id") Long id,
            @Param("ownerId") Long ownerId,
            @Param("expectedVersion") long expectedVersion
    );
}
