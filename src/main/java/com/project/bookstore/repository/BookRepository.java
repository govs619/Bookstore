package com.project.bookstore.repository;

import com.project.bookstore.entity.BookEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface BookRepository extends JpaRepository<BookEntity, Long> {
    Page<BookEntity> findByTitleContainingIgnoreCase(String title, Pageable pageable);

    Page<BookEntity> findByAuthorContainingIgnoreCase(String author, Pageable pageable);

    boolean existsByTitleIgnoreCaseAndAuthorIgnoreCase(String title, String author);

    boolean existsByTitleIgnoreCaseAndAuthorIgnoreCaseAndIdNot(String title, String author, Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM BookEntity b WHERE b.id IN :ids ORDER BY b.id ASC")
    List<BookEntity> findAllByIdForUpdate(@Param("ids") List<Long> ids);
}
