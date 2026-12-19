package com.paragcode.webscrapper.service;

import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.math.BigDecimal;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;

public interface BookCrawlerService {
	boolean startCrawlAsync();
	boolean isRunning();
	int getVisitedCount();
	int getSavedBooksCount();
	void runCrawl();
	void enqueue(String rawUrl, int depth, String allowedHost, ExecutorService executorService,
				 Semaphore rateLimiter, Set<String> seenHashes, AtomicInteger activeTasks,
				 CountDownLatch countDownLatch);
	void processPage(String url, String urlHash, int depth, String allowedHost, ExecutorService executor,
					 Semaphore rateLimiter, Set<String> seenHashes, AtomicInteger activeTasks,
					 CountDownLatch countDownLatch);
	void saveBook(String url, String urlHash, Document doc);
	String canonicalize(String url);
	String sha256(String input);
	String textOrNull(Element el);
	BigDecimal parsePrice(String raw);
}
