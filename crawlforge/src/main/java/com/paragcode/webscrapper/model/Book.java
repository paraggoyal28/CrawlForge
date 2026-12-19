package com.paragcode.webscrapper.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name="books", indexes = {
		@Index(name="idx_books_category", columnList = "category"),
		@Index(name="idx_books_price", columnList = "price"),
		@Index(name="idx_books_rating", columnList = "rating")
})
public class Book {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private long id;

	@Column(name="source_url_hash", nullable = false, unique = true, length = 64)
	private String sourceUrlHash;

	@Column(name="source_url", nullable = false, length = 1024)
	private String sourceUrl;

	@Column(nullable = false, length = 512)
	private String title;

	@Column(length = 128)
	private String category;

	@Column(precision = 10, scale = 2)
	private BigDecimal price;

	@Column(name="price_excl_tax", precision = 10, scale = 2)
	private BigDecimal priceExclTax;

	@Column(precision = 10, scale = 2)
	private BigDecimal tax;

	@Column(length = 128)
	private String availability;

	@Column(name = "stock_count")
	private Integer stockCount;

	@Column
	private Integer rating;

	@Column(length = 64)
	private String upc;

	@Column(name="product_type", length = 64)
	private String productType;

	@Column(name="num_reviews")
	private Integer numReviews;

	@Column(name="image_url", length=1024)
	private String imageUrl;

	@Column(columnDefinition = "TEXT")
	private String description;

	@Column(name = "crawled_at", nullable = false)
	private LocalDateTime crawledAt;

	public Book() {}

	public long getId() {
		return id;
	}

	public void setId(long id) {
		this.id = id;
	}

	public String getSourceUrlHash() {
		return sourceUrlHash;
	}

	public void setSourceUrlHash(String sourceUrlHash) {
		this.sourceUrlHash = sourceUrlHash;
	}

	public String getSourceUrl() {
		return sourceUrl;
	}

	public void setSourceUrl(String sourceUrl) {
		this.sourceUrl = sourceUrl;
	}

	public String getTitle() {
		return title;
	}

	public void setTitle(String title) {
		this.title = title;
	}

	public String getCategory() {
		return category;
	}

	public void setCategory(String category) {
		this.category = category;
	}

	public BigDecimal getPrice() {
		return price;
	}

	public void setPrice(BigDecimal price) {
		this.price = price;
	}

	public BigDecimal getPriceExclTax() {
		return priceExclTax;
	}

	public void setPriceExclTax(BigDecimal priceExclTax) {
		this.priceExclTax = priceExclTax;
	}

	public BigDecimal getTax() {
		return tax;
	}

	public void setTax(BigDecimal tax) {
		this.tax = tax;
	}

	public String getAvailability() {
		return availability;
	}

	public void setAvailability(String availability) {
		this.availability = availability;
	}

	public Integer getStockCount() {
		return stockCount;
	}

	public void setStockCount(Integer stockCount) {
		this.stockCount = stockCount;
	}

	public Integer getRating() {
		return rating;
	}

	public void setRating(Integer rating) {
		this.rating = rating;
	}

	public String getUpc() {
		return upc;
	}

	public void setUpc(String upc) {
		this.upc = upc;
	}

	public String getProductType() {
		return productType;
	}

	public void setProductType(String productType) {
		this.productType = productType;
	}

	public Integer getNumReviews() {
		return numReviews;
	}

	public void setNumReviews(Integer numReviews) {
		this.numReviews = numReviews;
	}

	public String getImageUrl() {
		return imageUrl;
	}

	public void setImageUrl(String imageUrl) {
		this.imageUrl = imageUrl;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public LocalDateTime getCrawledAt() {
		return crawledAt;
	}

	public void setCrawledAt(LocalDateTime crawledAt) {
		this.crawledAt = crawledAt;
	}
}

