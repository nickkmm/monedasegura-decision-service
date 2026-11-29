package com.monedasegura.decision.customer;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "customer")
public class Customer {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@Column(name = "full_name", length = 120, nullable = false)
	private String fullName;

	@Column(name = "document_number", length = 20, nullable = false)
	private String documentNumber;

	@JdbcTypeCode(SqlTypes.CHAR)
	@Column(name = "country", length = 2, nullable = false)
	private String country;

	@Column(name = "home_city", length = 80, nullable = false)
	private String homeCity;

	@Column(name = "home_latitude", nullable = false)
	private double homeLatitude;

	@Column(name = "home_longitude", nullable = false)
	private double homeLongitude;

	@CreationTimestamp
	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	public UUID getId() {
		return id;
	}

	public String getFullName() {
		return fullName;
	}

	public void setFullName(String fullName) {
		this.fullName = fullName;
	}

	public String getDocumentNumber() {
		return documentNumber;
	}

	public void setDocumentNumber(String documentNumber) {
		this.documentNumber = documentNumber;
	}

	public String getCountry() {
		return country;
	}

	public void setCountry(String country) {
		this.country = country;
	}

	public String getHomeCity() {
		return homeCity;
	}

	public void setHomeCity(String homeCity) {
		this.homeCity = homeCity;
	}

	public double getHomeLatitude() {
		return homeLatitude;
	}

	public void setHomeLatitude(double homeLatitude) {
		this.homeLatitude = homeLatitude;
	}

	public double getHomeLongitude() {
		return homeLongitude;
	}

	public void setHomeLongitude(double homeLongitude) {
		this.homeLongitude = homeLongitude;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

}
