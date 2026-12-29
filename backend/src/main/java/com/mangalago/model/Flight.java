package com.mangalago.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSetter;
import jakarta.validation.constraints.DecimalMin;
import org.hibernate.annotations.ColumnDefault;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "flights")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Flight {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "trip_id", nullable = false)
    @JsonIgnore
    private Trip trip;
    
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @Enumerated(EnumType.STRING)
    @Column(name = "reservation_status", nullable = false)
    @ColumnDefault("'PENDING'")
    private ReservationStatus reservationStatus = ReservationStatus.PENDING;

    @Column(nullable = false)
    private String airline;
    
    @Column(nullable = false)
    private String flightNumber;
    
    @Column(nullable = false)
    private String departureAirport;
    
    @Column(nullable = false)
    private String arrivalAirport;
    
    @Column(nullable = false)
    private LocalDateTime departureTime;
    
    @Column(nullable = false)
    private LocalDateTime arrivalTime;
    
    private String confirmationNumber;
    
    private Double price;

    @Column(name = "cabin_allowance_kg")
    @DecimalMin(value = "0.0", message = "Cabin allowance must be zero or greater.")
    private BigDecimal cabinAllowanceKg;

    @Transient
    private transient boolean cabinAllowanceProvided;

    @JsonIgnore
    public boolean isCabinAllowanceProvided() {
        return cabinAllowanceProvided;
    }

    @JsonSetter("cabinAllowanceKg")
    public void setCabinAllowanceKg(BigDecimal cabinAllowanceKg) {
        this.cabinAllowanceKg = cabinAllowanceKg;
        this.cabinAllowanceProvided = true;
    }

    private String seatNumber;
    
    @Column(length = 500)
    private String notes;
}
