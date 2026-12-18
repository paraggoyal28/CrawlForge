# 📚 CrawlForge

**CrawlForge** is a multithreaded, recursive web crawler and catalog ingestion engine built with **Java 21**, **Spring Boot 3**, **jsoup**, and **MySQL**. Designed to recursively traverse `https://books.toscrape.com/` (categories, pagination, and individual book detail pages), it extracts structured book metadata, persists records idempotently into MySQL, streams live progress to a web dashboard, and supports one-click CSV exports.

---

## ✨ Feature Highlights

- **Multithreaded BFS Frontier:** Uses a thread-safe `LinkedBlockingQueue` and `ConcurrentHashMap.newKeySet()` deduplication set across a configurable pool of worker threads—preventing call-stack overflows (`StackOverflowError`) and duplicate page visits.
- **Lock-Free Per-Host Rate Limiting:** Coordinates outbound HTTP requests across all worker threads using an atomic `compareAndSet` scheduler (`nextAllowedFetchMs`) so crawl delays are respected globally without thread contention.
- **Deep Book Metadata Extraction:** Parses individual book detail pages to capture **UPC**, **Title**, **Category** (via breadcrumb hierarchy), **Price (GBP)**, **Star Rating (1–5)**, **Exact Stock Count**, **Cover Image URL**, and **Full Description**.
- **Idempotent MySQL Persistence:** Uses native MySQL `INSERT ... ON DUPLICATE KEY UPDATE` upserts keyed on normalized `book_url` so repeated crawls refresh prices and stock counts without creating duplicate rows.
- **Live-Updating Web Dashboard:** Built with Thymeleaf and Bootstrap 5, polling `/api/status` and `/api/books` to render newly extracted books in real time alongside search filtering and pagination.
- **One-Click CSV Export:** Streams either the entire catalog or filtered search results to a properly escaped UTF-8 `.csv` file (`/export/csv`).

---

## 🏗️ Architecture Overview

```text
┌───────────────────────────────────────────────────────────────────────┐
│                        Browser UI (Thymeleaf + JS)                    │
│  [Crawl Controls]   [Live Status Banner]   [Searchable Table & CSV]   │
└─────────┬────────────────────┬─────────────────────────┬──────────────┘
          │ POST /start, /stop │ GET /api/status, /books │ GET /export/csv
          ▼                    ▼                         ▼
┌───────────────────────────────────────────────────────────────────────┐
│                    Spring Boot Web & REST Layer                       │
│                        (BooksWebController)                           │
└─────────┬──────────────────────────────────────────────┬──────────────┘
          │                                              │
          ▼                                              ▼
┌──────────────────────────────────────────┐   ┌────────────────────────┐
│          BooksToScrapeService            │   │     BookRepository     │
│  ┌────────────────────────────────────┐  │   │   (Spring Data JPA +   │
│  │  BlockingQueue<CrawlTask> (BFS)    │  │   │  Native MySQL Upsert)  │
│  │  ConcurrentHashMap KeySet (Visited)│  │   └───────────┬────────────┘
│  └─────────────────┬──────────────────┘  │               │
│                    ▼                     │               ▼
│  ┌────────────────────────────────────┐  │   ┌────────────────────────┐
│  │     Fixed Worker Thread Pool       │  │   │     MySQL Database     │
│  │  (Atomic Rate Limiter + jsoup DOM) │──┼──►│   (tomeharvest.books)  │
│  └────────────────────────────────────┘  │   └────────────────────────┘
└──────────────────────────────────────────┘
```

### Crawl Lifecycle
1. **Seed Initialization:** Starting from a root or category URL on `https://toscrape.com`, the coordinator normalizes the URL and pushes it onto the frontier queue at depth `0`.
2. **Concurrent Worker Execution:** Worker threads atomically claim page budget slots (`AtomicInteger`), acquire a rate-limited fetch window, and download HTML via `jsoup`.
3. **Dual Extraction & Discovery:**
   - If the page contains `div.product_main`, full book metadata is extracted and upserted into MySQL.
   - All same-domain `<a href>` links (categories, `next` pagination links, and book links) are normalized, deduplicated, and enqueued up to `maxDepth`.
4. **Graceful Termination:** Workers exit automatically once `maxPages` is reached or when the queue is empty and `inFlight` active workers drop to `0`.

---

## 🛠️ Tech Stack

- **Language:** Java 21
- **Framework:** Spring Boot 3.4 (Spring Web, Spring Data JPA, Thymeleaf)
- **HTML Parser:** jsoup 1.18
- **Database:** MySQL 8+ with HikariCP connection pooling
- **Frontend:** Bootstrap 5 & Vanilla JavaScript (Fetch API polling)
- **Build Tool:** Maven

---

## 🚀 Getting Started

### Prerequisites
- **JDK 21** or higher
- **Maven 3.9+**
- **MySQL 8.0+** running locally on port `3306`

### 1. Clone the Repository
```bash
git clone https://github.com/<your-username>/CrawlForge.git
cd crawlforge
```

### 2. Configure Database Credentials
By default, the application connects to `jdbc:mysql://localhost:3306/ecommerce_scraper?createDatabaseIfNotExist=true` using environment variables `DB_USER` and `DB_PASSWORD` (defaulting to `root` with an empty password).

```bash
export DB_USER=root
export DB_PASSWORD=your_mysql_password
```

*(Alternatively, update `src/main/resources/application.properties` directly.)*

### 3. Build and Run
```bash
mvn spring-boot:run
```

### 4. Start Crawling
1. Open **`http://localhost:8080`** in your browser.
2. Enter a start URL (default: `https://toscrape.com`), configure **Max Depth**, **Max Pages**, **Threads**, and **Delay (ms)**, and click **Start Crawl**.
   - *Tip:* To crawl all **1,000 books** in a single run, set **Max Depth = `6`** and **Max Pages = `1200`**.
3. Watch books appear live in the table, filter by title/category/UPC, or click **Export CSV** to download the dataset.

---

## 🔌 API Endpoints

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/` | Renders the main Thymeleaf dashboard with paginated books |
| `POST` | `/start` | Starts a background multithreaded crawl job |
| `POST` | `/stop` | Signals active worker threads to stop gracefully |
| `GET` | `/api/status` | Returns JSON crawl metrics (`running`, `pagesCrawled`, `queueSize`, `productsSaved`) |
| `GET` | `/api/books` | Returns paginated JSON book records (`?page=0&q=keyword`) |
| `GET` | `/export/csv` | Downloads matching book records as a UTF-8 CSV file (`?q=keyword`) |

---

## 📁 Project Structure

```text
src/main/
├── java/com/example/scraper/
│   ├── ScraperApplication.java          # Spring Boot entry point
│   ├── model/
│   │   └── Book.java                    # JPA entity mapped to MySQL `books` table
│   ├── repository/
│   │   └── BookRepository.java          # Search queries & native MySQL upsert
│   ├── service/
│   │   ├── CrawlJobStatus.java          # Immutable status DTO record
│   │   └── BooksToScrapeService.java    # Multithreaded BFS crawler & DOM parser
│   └── controller/
│       └── BooksWebController.java      # Web views, JSON status/books APIs, CSV export
└── resources/
    ├── application.properties           # Datasource, HikariCP, and JPA configuration
    └── templates/
        └── index.html                   # Bootstrap 5 UI with live polling & CSV download
```

---

## 📄 Disclaimer

This project is built for educational and portfolio purposes using [Books to Scrape](https://toscrape.com), a public sandbox specifically created for testing web scrapers. Always review a website's `robots.txt` and Terms of Service before crawling external domains.
