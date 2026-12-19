package com.paragcode.webscrapper.service;

import com.paragcode.webscrapper.model.Book;
import com.paragcode.webscrapper.repository.BookRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.Writer;
import java.util.List;

@Service
public class BookCsvExportService {
	private final BookRepository bookRepository;

	public BookCsvExportService(BookRepository bookRepository) {
		this.bookRepository = bookRepository;
	}

	@Transactional(readOnly = true)
	public void writeBooksCsv(Writer writer, String category) throws IOException {
		// UTF-8 BOM helps Excel open £ symbols and non-ASCII titles properly
		writer.write('\uFEFF');

		writer.write(String.join(",",
				"id", "title", "category", "price", "price_excl_tax", "tax",
				"availability", "stock_count", "rating", "upc", "product_type",
				"num_reviews", "image_url", "source_url", "crawled_at", "description") + "\n");
		List<Book> books = (category != null && !category.isBlank()) ?
				bookRepository.findAllByCategoryIgnoreCase(category, Sort.by("id").ascending())
				: bookRepository.findAll(Sort.by("id").ascending());
    	for (Book b: books) {
			writer.write(String.join(",",
					csv(b.getId()),
					csv(b.getTitle()),
					csv(b.getCategory()),
					csv(b.getPrice()),
					csv(b.getPriceExclTax()),
					csv(b.getTax()),
					csv(b.getAvailability()),
					csv(b.getStockCount()),
					csv(b.getRating()),
					csv(b.getUpc()),
					csv(b.getProductType()),
					csv(b.getNumReviews()),
					csv(b.getImageUrl()),
					csv(b.getSourceUrl()),
					csv(b.getCrawledAt()),
					csv(b.getDescription())
					) + "\n");
		}
		writer.flush();
	}

	private static String csv(Object val) {
		if (val == null) return "";
		String s = val.toString();
		// Mitigate CSV formula injection if opened in spreadsheets
		if (!s.isEmpty() && "=+@-".indexOf(s.charAt(0)) >= 0) {
			s = "'" + s;
		}

		boolean needQuotes = s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r");
		if (needQuotes) {
			return "\"" + s.replace("\"", "\"\"") + "\"";
		}

		return s;
	}
}
