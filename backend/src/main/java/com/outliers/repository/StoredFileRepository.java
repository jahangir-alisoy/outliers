package com.outliers.repository;

import com.outliers.model.StoredFile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface StoredFileRepository extends JpaRepository<StoredFile, String> {
    @Query(value = """
            select f.id from stored_files f where f.created_at < :before
            and not exists (select 1 from users u
                where u.avatar_url = concat(:prefix, f.id) or u.cover_url = concat(:prefix, f.id))
            and not exists (select 1 from post_files p where p.url = concat(:prefix, f.id))
            and not exists (select 1 from submission_files s where s.url = concat(:prefix, f.id))
            and not exists (select 1 from event_update_files e where e.url = concat(:prefix, f.id))
            """, nativeQuery = true)
    List<String> findUnusedIds(@Param("before") Instant before, @Param("prefix") String prefix);
}
