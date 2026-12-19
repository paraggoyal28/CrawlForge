package com.paragcode.webscrapper.repository;

import com.paragcode.webscrapper.model.Book;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface BookRepository extends JpaRepository<Book, Long> {
	Optional<Book> findBySourceUrlHash(String sourceUrlHash);
	Page<Book> findByCategoryIgnoreCase(String category, Pageable pageable);

	@Query("SELECT b.category, COUNT(b) FROM Book b where b.category IS NOT NULL GROUP BY b.category ORDER BY b.category")
	List<Object[]> countBooksByCategory();

	List<Book> findAllByCategoryIgnoreCase(String category, Sort id);
}
