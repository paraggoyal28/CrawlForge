package com.paragcode.webscrapper.service;

import com.paragcode.webscrapper.model.Book;
import com.paragcode.webscrapper.repository.BookRepository;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
public class BookCrawlerServiceImpl implements BookCrawlerService {

	private static final Pattern STOCK_PATTERN = Pattern.compile("(\\d+)\\s+available");
	private static final Map<String, Integer> RATING_MAP = Map.of(
			"One", 1,
			"Two", 2,
			"Three", 3,
			"Four", 4,
			"Five", 5
	);
	private final BookRepository bookRepository;
	private final String seedUrl;
	private final int threads;
	private final int maxConcurrentRequests;
	private final int maxDepth;
	private final int maxPages;

	private final AtomicBoolean running = new AtomicBoolean(false);
	private final AtomicInteger visitedCount = new AtomicInteger(0);
	private final AtomicInteger savedBooksCount = new AtomicInteger(0);

	public BookCrawlerServiceImpl(BookRepository bookRepository,
										@Value("${crawlforge.seed-url}") String seedUrl,
										@Value("${crawlforge.threads}") int threads,
										@Value("${crawlforge.max-concurrent-requests}") int maxConcurrentRequests,
										@Value("${crawlforge.max-depth}") int maxDepth,
										@Value("${crawlforge.max-pages}") int maxPages) {
		this.bookRepository = bookRepository;
		this.seedUrl = seedUrl;
		this.threads = threads;
		this.maxConcurrentRequests = maxConcurrentRequests;
		this.maxDepth = maxDepth;
		this.maxPages = maxPages;
	}

	@Override
	public boolean startCrawlAsync() {
		if (!running.compareAndSet(false, true)) {
			return false; // Already running
		}
		CompletableFuture.runAsync(() -> {
			try {
				runCrawl();
		    } finally{
				running.set(false);
			}
		});
		return true;
	}

	@Override
	public boolean isRunning() {
		return running.get();
	}

	@Override
	public int getVisitedCount() {
		return visitedCount.get();
	}

	@Override
	public int getSavedBooksCount() {
		return savedBooksCount.get();
	}

	@Override
	public void runCrawl() {
		visitedCount.set(0);
		savedBooksCount.set(0);

		String allowedHost = URI.create(seedUrl).getHost();
		ExecutorService executor = Executors.newFixedThreadPool(threads);
		Semaphore rateLimiter = new Semaphore(maxConcurrentRequests);
		Set<String> seenHashes = ConcurrentHashMap.newKeySet();
		AtomicInteger activeTasks = new AtomicInteger(0);
		CountDownLatch doneLatch = new CountDownLatch(1);

		enqueue(seedUrl,
				0,
				allowedHost,
				executor,
				rateLimiter,
				seenHashes,
				activeTasks,
				doneLatch);
		try {
			doneLatch.await();
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} finally {
			executor.shutdownNow();
			log.info("Crawl finished. Pages visited: {}, Books saved: {}", visitedCount.get(), savedBooksCount.get());
		}

	}

	@Override
	public void enqueue(String rawUrl,
						int depth,
						String allowedHost,
						ExecutorService executor,
						Semaphore rateLimiter,
						Set<String> seenHashes,
						AtomicInteger activeTasks,
						CountDownLatch doneLatch) {
		if (depth > maxDepth || visitedCount.get() >= maxPages) return;

		String canonicalUrl = canonicalize(rawUrl);
		if (canonicalUrl == null || !allowedHost.equalsIgnoreCase(URI.create(canonicalUrl).getHost())) return;

		String urlHash = sha256(canonicalUrl);
		if (!seenHashes.add(urlHash)) return;

		activeTasks.incrementAndGet();
		executor.submit(() -> {
			try {
				processPage(canonicalUrl,
						urlHash,
						depth,
						allowedHost,
						executor,
						rateLimiter,
						seenHashes,
						activeTasks,
						doneLatch);
			} finally {
				if (activeTasks.decrementAndGet() == 0) {
					doneLatch.countDown();
				}
			}
		});
	}

	@Override
	public void processPage(String url,
							String urlHash,
							int depth,
							String allowedHost,
							ExecutorService executor,
							Semaphore rateLimiter,
							Set<String> seenHashes,
							AtomicInteger activeTasks,
							CountDownLatch doneLatch) {
		if (visitedCount.incrementAndGet() > maxPages) return;

		Document doc;

		try {
			rateLimiter.acquire();
			try {
				doc = Jsoup.connect(url)
						.userAgent("CrawlForgeBot/1.0")
						.timeout(10_000)
						.get();
			} finally {
				rateLimiter.release();
			}
		} catch (Exception e) {
			log.warn("Failed to fetch {}: {}", url, e.getMessage());
			return;
		}

		// If this is a book detail page, parse and upsert into MySQL
		if (doc.selectFirst("article.product_page") != null) {
			saveBook(url, urlHash, doc);
		}

		// Recursively enqueue all internal links (handles ../../../ relative URLS)
		Elements links = doc.select("a[href]");
		for (Element link: links) {
			String absUrl = link.absUrl("href");
			if (!absUrl.isBlank()) {
				enqueue(absUrl,
						depth + 1,
						allowedHost,
						executor,
						rateLimiter,
						seenHashes,
						activeTasks,
						doneLatch);
			}
		}
	}

	@Override
	public void saveBook(String url, String urlHash, Document doc) {
		try {
			Book book = bookRepository.findBySourceUrlHash(urlHash).orElseGet(Book::new);
			book.setSourceUrlHash(urlHash);
			book.setSourceUrl(url);
			book.setTitle(textOrNull(doc.selectFirst("div.product_main h1")));
			book.setPrice(parsePrice(textOrNull(doc.selectFirst("p.price_color"))));
			book.setDescription(textOrNull(doc.selectFirst("#product_description + p")));

			// Category from breadcrumb (Home -> Books -> Category -> Title)
			Elements breadcrumbs = doc.select("ul.breadcrumb li a");
			if (breadcrumbs.size() >= 3) {
				book.setCategory(breadcrumbs.get(2).text().trim());
			}

			// Availability & stock count
			String availability = textOrNull(doc.selectFirst("p.instock.availability"));
			book.setAvailability(availability);
			if (availability != null) {
				Matcher m = STOCK_PATTERN.matcher(availability);
				if (m.find()) {
					book.setStockCount(Integer.parseInt(m.group(1)));
				}
			}

			// Star rating from CSS classes (e.g. "star-rating Three"
			Element ratingEl = doc.selectFirst("p.star-rating");
			if (ratingEl != null) {
				for (String cls: ratingEl.classNames()) {
					if (RATING_MAP.containsKey(cls)) {
						book.setRating(RATING_MAP.get(cls));
						break;
					}
				}
			}

			// Cover image (absolute URL)
			Element imgEl = doc.selectFirst("div.item.active img");
			if (imgEl != null) {
				book.setImageUrl(imgEl.absUrl("src"));
			}

			// Product information table (UPC, Product Type, Prices, Tax, Reviews)
			for (Element row: doc.select("table.table-striped tr")) {
				String key = textOrNull(row.selectFirst("th"));
				String val = textOrNull(row.selectFirst("td"));
				if (key == null || val == null) {
					continue;
				}

				switch (key) {
					case "UPC" -> book.setUpc(val);
					case "Product Type" -> book.setProductType(val);
					case "Price (excl. tax)" -> book.setPriceExclTax(parsePrice(val));
					case "Tax" -> book.setTax(parsePrice(val));
					case "Number of reviews" -> book.setNumReviews(Integer.parseInt(val));
					default -> {}
				}
			}

			book.setCrawledAt(LocalDateTime.now());
			bookRepository.save(book);
			savedBooksCount.incrementAndGet();
		} catch (Exception e) {
			log.error("Failed to save book {}: {}", url, e.getMessage());
		}
	}

	@Override
	public String canonicalize(String url) {
		try {
			URI uri = URI.create(url.trim());
			if (!"http".equalsIgnoreCase(uri.getScheme()) && !"https".equalsIgnoreCase(uri.getScheme())) {
				return null;
			}
			return new URI(uri.getScheme().toLowerCase(), uri.getAuthority().toLowerCase(),
					uri.getPath(), uri.getQuery(), null).toString();
		} catch (Exception e) {
			return null;
		}
	}

	@Override
	public String sha256(String input) {
		try {
			MessageDigest md = MessageDigest.getInstance("SHA-256");
			return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	@Override
	public String textOrNull(Element el) {
		return el != null ? el.text().trim() : null;
	}

	@Override
	public BigDecimal parsePrice(String raw) {
		if (raw == null) return null;
		String num = raw.replaceAll("[^0-9.]", "");
		return num.isEmpty() ? null : new BigDecimal(num);
	}
}
