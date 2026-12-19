package com.paragcode.webscrapper.controller;

import com.paragcode.webscrapper.model.Book;
import com.paragcode.webscrapper.repository.BookRepository;
import com.paragcode.webscrapper.service.BookCrawlerService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/api/v1/books")
public class BookController {
	private final BookRepository bookRepository;
	private final BookCrawlerService bookCrawlerService;

	public BookController(BookRepository bookRepository,
						  BookCrawlerService bookCrawlerService) {
		this.bookCrawlerService = bookCrawlerService;
		this.bookRepository = bookRepository;
	}

	@GetMapping
	public String listBooks(
			@RequestParam(required = false) String category,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size,
			Model model) {
		PageRequest pageRequest = PageRequest.of(page, size, Sort.by("title").ascending());
		Page<Book> booksPage = (category != null && !category.isBlank()) ?
					bookRepository.findByCategoryIgnoreCase(category, pageRequest)
				: bookRepository.findAll(pageRequest);
		model.addAttribute("booksPage", booksPage);
		model.addAttribute("categories", bookRepository.countBooksByCategory());
		model.addAttribute("selectedCategory", category);
		model.addAttribute("totalBooks", bookRepository.count());
		model.addAttribute("crawlerRunning", bookCrawlerService.isRunning());
		model.addAttribute("visitedCount", bookCrawlerService.getVisitedCount());
		model.addAttribute("savedBooksCount", bookCrawlerService.getSavedBooksCount());
		return "books";
	}

	@GetMapping("/{id}")
	public String bookDetail(@PathVariable Long id, Model model) {
		Book book = bookRepository.findById(id)
				.orElseThrow(() -> new IllegalArgumentException("Book not found: " + id));
		model.addAttribute("book", book);
		return "book-detail";
	}

	@PostMapping("/crawl")
	public String triggerCrawl(RedirectAttributes redirectAttributes) {
		boolean started = bookCrawlerService.startCrawlAsync();
		redirectAttributes.addFlashAttribute("message",
				started ? "Crawl started in background! Refresh to see newly scrapped books."
				: "A crawl is already running");
		return "redirect:/api/v1/books";
	}
}
